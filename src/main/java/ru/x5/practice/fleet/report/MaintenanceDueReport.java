package ru.x5.practice.fleet.report;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.function.BinaryOperator;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import ru.x5.practice.fleet.catalog.Vehicle;
import ru.x5.practice.fleet.catalog.Waybill;
import ru.x5.practice.fleet.dataset.validation.MaintenanceValidator;
import ru.x5.practice.fleet.dataset.validation.VehicleValidator;
import ru.x5.practice.fleet.dataset.validation.WaybillValidator;
import ru.x5.practice.fleet.persistence.FleetRepository;

@Service
public final class MaintenanceDueReport {

    public record Row(
            @JsonProperty("vehicle_id") String vehicleId,
            String plate,
            @JsonProperty("current_odometer_km") int currentOdometerKm,
            @JsonProperty("service_odometer_km") int serviceOdometerKm,
            @JsonProperty("last_service_at") @Nullable String lastServiceAt,
            @JsonProperty("service_interval_km") int serviceIntervalKm,
            @JsonProperty("km_since_service") int kmSinceService,
            @JsonProperty("km_remaining") int kmRemaining,
            String status
    ) {}

    private static final int DUE_SOON_DIVISOR = 10;
    private static final Comparator<Waybill> BY_RETURN = Comparator.comparing(Waybill::returnAt)
            .thenComparing(Waybill::waybillId);

    private final FleetRepository repository;

    public MaintenanceDueReport(FleetRepository repository) {
        this.repository = repository;
    }

    public List<Row> find(LocalDate asOf) {
        var data = ReportData.from(repository.readDatasets(
                Set.of(VehicleValidator.ID, WaybillValidator.ID, MaintenanceValidator.ID)
        ));
        var cutoff = asOf + "T23:59:59";

        var lastTrips = data.waybills().stream()
                .filter(trip -> trip.returnAt().compareTo(cutoff) <= 0)
                .collect(Collectors.toMap(Waybill::vehicleId, trip -> trip, BinaryOperator.maxBy(BY_RETURN)));

        return data.vehicles().values().stream()
                .filter(vehicle -> vehicle.status().equals("active"))
                .map(vehicle -> {
                    var lastService = data.maintenanceByVehicle().getOrDefault(vehicle.vehicleId(), List.of()).stream()
                            .filter(entry -> entry.type().equals("scheduled") && entry.startedAt().compareTo(cutoff) <= 0)
                            .max(Maintenance.BY_START)
                            .orElse(null);

                    return row(vehicle, lastTrips.get(vehicle.vehicleId()), lastService);
                })
                .sorted(Comparator.comparingInt(Row::kmRemaining).thenComparing(Row::vehicleId))
                .toList();
    }

    private Row row(Vehicle vehicle, @Nullable Waybill lastTrip, @Nullable Maintenance lastService) {
        var serviceOdometer = vehicle.lastServiceOdometerKm();
        var serviceKm = serviceOdometer == null ? vehicle.odometerKm() : serviceOdometer;
        if (lastService != null) {
            serviceKm = lastService.odometerKm();
        }

        var tripKm = lastTrip == null ? vehicle.odometerKm() : lastTrip.odometerEnd();
        var currentKm = Math.max(tripKm, serviceKm);
        var sinceService = currentKm - serviceKm;
        var remaining = vehicle.serviceIntervalKm() - sinceService;
        var status = "ok";
        if (remaining < 0) {
            status = "overdue";
        } else if (remaining <= vehicle.serviceIntervalKm() / DUE_SOON_DIVISOR) {
            status = "due_soon";
        }

        return new Row(
                vehicle.vehicleId(),
                vehicle.plate(),
                currentKm,
                serviceKm,
                lastService == null ? null : lastService.startedAt(),
                vehicle.serviceIntervalKm(),
                sinceService,
                remaining,
                status
        );
    }
}
