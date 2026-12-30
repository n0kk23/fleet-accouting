package ru.x5.practice.fleet.report.violation;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;
import ru.x5.practice.fleet.catalog.Vehicle;
import ru.x5.practice.fleet.catalog.Waybill;
import ru.x5.practice.fleet.dataset.validation.MaintenanceValidator;
import ru.x5.practice.fleet.dataset.validation.VehicleValidator;
import ru.x5.practice.fleet.dataset.validation.WaybillValidator;
import ru.x5.practice.fleet.report.Maintenance;
import ru.x5.practice.fleet.report.ReportData;
import ru.x5.practice.fleet.report.Violation;

@Component
public final class MaintenanceOverdue implements ViolationRule {

    @Override
    public String type() {
        return "MAINTENANCE_OVERDUE";
    }

    @Override
    public Set<String> datasets() {
        return Set.of(MaintenanceValidator.ID, VehicleValidator.ID, WaybillValidator.ID);
    }

    @Override
    public List<Violation> find(ReportData data) {
        var tripsByVehicle = data.waybills().stream()
                .collect(Collectors.groupingBy(Waybill::vehicleId));
        var rows = new ArrayList<Violation>();

        tripsByVehicle.forEach((vehicleId, trips) -> {
            var scheduled = data.maintenanceByVehicle().getOrDefault(vehicleId, List.of()).stream()
                    .filter(entry -> entry.type().equals("scheduled"))
                    .toList();

            checkOverdue(trips, data.vehicles().get(vehicleId), scheduled, rows);
        });

        return rows;
    }

    private void checkOverdue(
            List<Waybill> trips,
            Vehicle vehicle,
            List<Maintenance> scheduled,
            List<Violation> rows
    ) {
        var initialReading = vehicle.lastServiceOdometerKm();
        var serviceOdometer = initialReading == null ? vehicle.odometerKm() : initialReading;
        var nextService = 0;
        var reported = false;

        for (var trip : trips) {
            while (nextService < scheduled.size()
                    && scheduled.get(nextService).startedAt().compareTo(trip.departureAt()) <= 0) {
                var reading = scheduled.get(nextService++).odometerKm();

                if (reading != serviceOdometer) {
                    serviceOdometer = reading;
                    reported = false;
                }
            }

            var kmSinceService = trip.odometerEnd() - serviceOdometer;
            if (kmSinceService > vehicle.serviceIntervalKm() && !reported) {
                var details = Map.<String, Object>of(
                        "service_odometer", serviceOdometer,
                        "odometer_end", trip.odometerEnd(),
                        "km_since_service", kmSinceService,
                        "service_interval_km", vehicle.serviceIntervalKm()
                );

                rows.add(Violation.waybill(type(), trip, null, details));
                reported = true;
            }
        }
    }
}
