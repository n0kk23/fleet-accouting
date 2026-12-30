package ru.x5.practice.fleet.report.violation;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Component;
import ru.x5.practice.fleet.dataset.validation.MaintenanceValidator;
import ru.x5.practice.fleet.dataset.validation.WaybillValidator;
import ru.x5.practice.fleet.report.ReportData;
import ru.x5.practice.fleet.report.Violation;

@Component
public final class VehicleInMaintenance implements ViolationRule {

    @Override
    public String type() {
        return "VEHICLE_IN_MAINTENANCE";
    }

    @Override
    public Set<String> datasets() {
        return Set.of(MaintenanceValidator.ID, WaybillValidator.ID);
    }

    @Override
    public List<Violation> find(ReportData data) {
        var rows = new ArrayList<Violation>();

        for (var trip : data.waybills()) {
            var history = data.maintenanceByVehicle().getOrDefault(trip.vehicleId(), List.of());

            for (var entry : history) {
                if (entry.startedAt().compareTo(trip.returnAt()) >= 0) {
                    break;
                }

                if (entry.intersects(trip)) {
                    var details = new HashMap<String, Object>();
                    details.put("maintenance_type", entry.type());
                    details.put("started_at", entry.startedAt());
                    details.put("finished_at", entry.finishedAt());

                    rows.add(Violation.waybill(type(), trip, entry.id(), details));
                    break;
                }
            }
        }

        return rows;
    }
}
