package com.fertimata.backend.dashboard;

import com.fertimata.backend.actuator.ActuatorCommandService;
import com.fertimata.backend.actuator.ActuatorService;
import com.fertimata.backend.actuator.dto.ActuatorCommandResponse;
import com.fertimata.backend.ai.AiDetectionService;
import com.fertimata.backend.alert.AlertResponse;
import com.fertimata.backend.alert.AlertService;
import com.fertimata.backend.alert.AlertSeverity;
import com.fertimata.backend.common.util.JsonSupport;
import com.fertimata.backend.config.AppProperties;
import com.fertimata.backend.cultivation.CultivationService;
import com.fertimata.backend.device.DeviceRepository;
import com.fertimata.backend.device.DeviceService;
import com.fertimata.backend.device.DeviceStatus;
import com.fertimata.backend.device.DeviceStatusResponse;
import com.fertimata.backend.sensor.SensorService;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Menyusun dashboard lewat service domain, bukan repository, supaya angkanya sama dengan endpoint lain. */
@Service
public class DashboardService {

    private static final int ACTIVE_ALERT_LIMIT = 10;
    private static final int ACTIVITY_LIMIT = 15;

    private final DeviceService deviceService;
    private final DeviceRepository deviceRepository;
    private final SensorService sensorService;
    private final ActuatorService actuatorService;
    private final ActuatorCommandService commandService;
    private final AlertService alertService;
    private final AiDetectionService aiDetectionService;
    private final CultivationService cultivationService;
    private final AppProperties appProperties;
    private final JsonSupport jsonSupport;

    public DashboardService(
            DeviceService deviceService,
            DeviceRepository deviceRepository,
            SensorService sensorService,
            ActuatorService actuatorService,
            ActuatorCommandService commandService,
            AlertService alertService,
            AiDetectionService aiDetectionService,
            CultivationService cultivationService,
            AppProperties appProperties,
            JsonSupport jsonSupport) {
        this.deviceService = deviceService;
        this.deviceRepository = deviceRepository;
        this.sensorService = sensorService;
        this.actuatorService = actuatorService;
        this.commandService = commandService;
        this.alertService = alertService;
        this.aiDetectionService = aiDetectionService;
        this.cultivationService = cultivationService;
        this.appProperties = appProperties;
        this.jsonSupport = jsonSupport;
    }

    @Transactional(readOnly = true)
    public DashboardOverviewResponse overview() {
        List<DeviceStatusResponse> deviceStatuses = deviceRepository.findAllByOrderByDeviceCodeAsc().stream()
                .map(deviceService::toStatus)
                .toList();

        DashboardOverviewResponse.DeviceSection devices = new DashboardOverviewResponse.DeviceSection(
                deviceStatuses.size(),
                count(deviceStatuses, DeviceStatus.ONLINE),
                count(deviceStatuses, DeviceStatus.OFFLINE),
                count(deviceStatuses, DeviceStatus.UNKNOWN),
                deviceStatuses);

        DashboardOverviewResponse.SensorSection sensors = new DashboardOverviewResponse.SensorSection(
                sensorService.countAll(), sensorService.countEnabled(), sensorService.latestPerSensor());

        List<AlertResponse> activeAlerts = alertService.active(ACTIVE_ALERT_LIMIT);
        DashboardOverviewResponse.AlertSection alerts = new DashboardOverviewResponse.AlertSection(
                alertService.unacknowledgedCount(),
                alertService.unacknowledgedCount(AlertSeverity.CRITICAL),
                alertService.unacknowledgedCount(AlertSeverity.WARNING),
                activeAlerts);

        DashboardOverviewResponse.SystemSection system = new DashboardOverviewResponse.SystemSection(
                appProperties.mode().name(),
                commandService.transportDescription(),
                commandService.transportAvailable(),
                Instant.now());

        return new DashboardOverviewResponse(
                system,
                devices,
                sensors,
                actuatorService.allStatuses(),
                alerts,
                aiDetectionService.latest().orElse(null),
                recentActivity(activeAlerts),
                cultivation());
    }

    private DashboardOverviewResponse.CultivationSection cultivation() {
        return cultivationService
                .activeStatus()
                .map(s -> new DashboardOverviewResponse.CultivationSection(
                        s.cycle().id(),
                        s.cycle().code(),
                        s.cycle().name(),
                        s.cycle().sowingDate(),
                        s.cycle().sowingDate(),
                        s.hst(),
                        s.currentPhase(),
                        s.nextPhase(),
                        s.daysUntilNextPhase(),
                        s.plantCount()))
                .orElse(null);
    }

    /** Alasan dari metadata.failureCode atau reasonCode, supaya klien tidak mencocokkan teks. */
    private String failureCode(AlertResponse alert) {
        Map<String, Object> metadata = jsonSupport.toMap(alert.metadata());
        Object code = metadata.containsKey("failureCode") ? metadata.get("failureCode") : metadata.get("reasonCode");
        return code == null ? null : code.toString();
    }

    /** Gabungan perintah dan alert terbaru; riwayat lengkap ada di endpoint masing-masing. */
    private List<DashboardOverviewResponse.ActivityEntry> recentActivity(List<AlertResponse> activeAlerts) {
        List<DashboardOverviewResponse.ActivityEntry> entries = new ArrayList<>();

        for (ActuatorCommandResponse command :
                commandService.recent(PageRequest.of(0, ACTIVITY_LIMIT)).content()) {
            String actor = command.requestedBy() == null ? command.source().name() : command.requestedBy();
            entries.add(new DashboardOverviewResponse.ActivityEntry(
                    "ACTUATOR_COMMAND",
                    command.requestedAt(),
                    "%s %s on %s".formatted(command.commandType(), command.actuatorCode(), command.deviceCode()),
                    "%s, requested by %s".formatted(command.status(), actor),
                    command.status().name(),
                    command.commandType(),
                    command.actuatorCode(),
                    command.deviceCode(),
                    actor,
                    command.id(),
                    command.failureCode(),
                    null));
        }

        for (AlertResponse alert : activeAlerts) {
            entries.add(new DashboardOverviewResponse.ActivityEntry(
                    "ALERT",
                    alert.createdAt(),
                    alert.title(),
                    alert.severity() + ": " + alert.message(),
                    alert.severity().name(),
                    null,
                    alert.relatedActuatorCode(),
                    alert.relatedDeviceCode(),
                    alert.source().name(),
                    alert.id(),
                    failureCode(alert),
                    alert.type()));
        }

        return entries.stream()
                .sorted(Comparator.comparing(
                                DashboardOverviewResponse.ActivityEntry::at,
                                Comparator.nullsLast(Comparator.naturalOrder()))
                        .reversed())
                .limit(ACTIVITY_LIMIT)
                .toList();
    }

    private long count(List<DeviceStatusResponse> statuses, DeviceStatus status) {
        return statuses.stream().filter(item -> item.status() == status).count();
    }
}
