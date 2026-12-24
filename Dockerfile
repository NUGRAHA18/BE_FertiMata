FROM eclipse-temurin:17-jdk AS build
WORKDIR /workspace

# Dependensi dulu, supaya layer ini dipakai ulang bila hanya kode yang berubah.
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
RUN chmod +x mvnw && ./mvnw -B -q dependency:go-offline

COPY src/ src/
RUN ./mvnw -B -q -DskipTests package

# Runtime stage 
FROM eclipse-temurin:17-jre AS runtime
WORKDIR /app

# Jangan jalankan aplikasi sebagai root.
RUN groupadd --system fertimata && useradd --system --gid fertimata --home /app fertimata

COPY --from=build /workspace/target/*.jar /app/application.jar
RUN chown -R fertimata:fertimata /app
USER fertimata

EXPOSE 8080

# Pemakaian memori JVM mengikuti batas kontainer, bukan ukuran heap tetap.
ENV JAVA_OPTS="-XX:MaxRAMPercentage=75.0"

HEALTHCHECK --interval=30s --timeout=5s --start-period=60s --retries=3 \
    CMD ["sh", "-c", "curl -fsS http://localhost:8080/actuator/health || exit 1"]

ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/application.jar"]
