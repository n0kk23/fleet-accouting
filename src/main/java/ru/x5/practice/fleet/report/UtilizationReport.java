package ru.x5.practice.fleet.report;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.YearMonth;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import ru.x5.practice.fleet.catalog.Vehicle;
import ru.x5.practice.fleet.catalog.Waybill;
import ru.x5.practice.fleet.dataset.validation.MaintenanceValidator;
import ru.x5.practice.fleet.dataset.validation.VehicleValidator;
import ru.x5.practice.fleet.dataset.validation.WaybillValidator;
import ru.x5.practice.fleet.persistence.FleetRepository;
import ru.x5.practice.fleet.utils.Day;

@Service
public final class UtilizationReport {

    private final FleetRepository repository;

    public UtilizationReport(FleetRepository repository) {
        this.repository = repository;
    }

    public List<UtilizationRow> find(YearMonth month) {
        var data = ReportData.from(repository.readDatasets(
                Set.of(VehicleValidator.ID, WaybillValidator.ID, MaintenanceValidator.ID)
        ));
        var days = month.atDay(1).datesUntil(month.plusMonths(1).atDay(1))
                .map(Day::new)
                .toList();
        var tripsByVehicle = data.waybills().stream()
                .filter(trip -> trip.departureAt().compareTo(days.getLast().end()) < 0
                        && trip.returnAt().compareTo(days.getFirst().start()) > 0)
                .collect(Collectors.groupingBy(Waybill::vehicleId));

        return data.vehicles().values().stream()
                .filter(vehicle -> vehicle.status().equals("active"))
                .map(vehicle -> row(
                        vehicle,
                        days,
                        tripsByVehicle.getOrDefault(vehicle.vehicleId(), List.of()),
                        data.maintenanceByVehicle().getOrDefault(vehicle.vehicleId(), List.of())
                ))
                .sorted(Comparator.comparing(UtilizationRow::vehicleId))
                .toList();
    }

    private UtilizationRow row(
            Vehicle vehicle,
            List<Day> days,
            List<Waybill> trips,
            List<Maintenance> maintenance
    ) {
        var onLine = 0;
        var inMaintenance = 0;
        var idle = 0;

        for (var day : days) {
            var hasTrip = trips.stream().anyMatch(trip -> day.intersects(trip.departureAt(), trip.returnAt()));
            var hasMaintenance = maintenance.stream()
                    .anyMatch(entry -> day.intersects(entry.startedAt(), entry.finishedAt()));
            if (hasTrip) {
                onLine++;
            }
            if (hasMaintenance) {
                inMaintenance++;
            }
            if (!hasTrip && !hasMaintenance) {
                idle++;
            }
        }

        return new UtilizationRow(
                vehicle.vehicleId(),
                vehicle.plate(),
                vehicle.type(),
                days.size(),
                onLine,
                inMaintenance,
                idle,
                BigDecimal.valueOf(onLine).divide(BigDecimal.valueOf(days.size()), 3, RoundingMode.HALF_UP)
        );
    }
}
