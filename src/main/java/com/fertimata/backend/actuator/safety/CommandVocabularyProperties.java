package com.fertimata.backend.actuator.safety;

import java.math.BigDecimal;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** Perintah dan parameter yang diterima tiap tipe aktuator; tipe yang tidak tercantum menerima apa saja.
 * Nama perintah tidak peka huruf besar; nama parameter dan nilai teks harus persis seperti yang dibaca edge. */
@ConfigurationProperties(prefix = "app.actuator.commands")
public record CommandVocabularyProperties(List<Vocabulary> vocabularies) {

    public CommandVocabularyProperties {
        vocabularies = vocabularies == null
                ? List.of()
                : vocabularies.stream().filter(Objects::nonNull).toList();
    }

    /** Tanpa kosakata: semua nama perintah diterima. */
    public static CommandVocabularyProperties open() {
        return new CommandVocabularyProperties(null);
    }

    /** Kosakata satu tipe aktuator, bila dibatasi katalog. */
    public Optional<Vocabulary> forType(String type) {
        if (type == null) {
            return Optional.empty();
        }
        return vocabularies.stream()
                .filter(vocabulary -> ActuatorSafetyProperties.contains(vocabulary.types(), type))
                .findFirst();
    }

    /** Nama perintah yang diterima satu tipe; null bila tidak dibatasi. */
    public List<String> commandsFor(String type) {
        return forType(type).map(Vocabulary::commands).orElse(null);
    }

    /** Perintah lain ditolak 400; parameter tanpa aturan diteruskan. */
    public record Vocabulary(List<String> types, List<String> commands, List<ParameterRule> parameters) {

        public Vocabulary {
            types = keys(types);
            commands = keys(commands);
            parameters = parameters == null
                    ? List.of()
                    : parameters.stream().filter(Objects::nonNull).toList();
        }

        public boolean accepts(String command) {
            return ActuatorSafetyProperties.contains(commands, command);
        }

        public List<ParameterRule> rulesFor(String command) {
            String key = ActuatorSafetyProperties.key(command);
            return parameters.stream().filter(rule -> key.equals(rule.command())).toList();
        }
    }

    /** {@code kind}: INTEGER, NUMBER, atau TEXT; {@code required} bawaan true; {@code min}/{@code max} inklusif.
     * {@code allowedValues} kosong = teks apa pun yang tidak kosong. {@code name} harus persis seperti di edge. */
    public record ParameterRule(
            String command,
            String name,
            Kind kind,
            Boolean required,
            BigDecimal min,
            BigDecimal max,
            List<String> allowedValues) {

        public ParameterRule {
            command = command == null ? "" : ActuatorSafetyProperties.key(command);
            kind = kind == null ? Kind.TEXT : kind;
            required = required == null || required;
            allowedValues = allowedValues == null
                    ? List.of()
                    : allowedValues.stream().filter(Objects::nonNull).toList();
        }
    }

    public enum Kind {
        INTEGER,
        NUMBER,
        TEXT
    }

    private static List<String> keys(List<String> values) {
        if (values == null) {
            return List.of();
        }
        return values.stream()
                .filter(value -> value != null && !value.isBlank())
                .map(value -> value.trim().toUpperCase(Locale.ROOT))
                .toList();
    }
}
