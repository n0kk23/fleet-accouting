package ru.x5.practice.fleet.report.violation;

import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Component;
import ru.x5.practice.fleet.dataset.validation.VehicleValidator;
import ru.x5.practice.fleet.dataset.validation.WaybillValidator;
import ru.x5.practice.fleet.report.ReportData;
import ru.x5.practice.fleet.report.Violation;

@Component
public final class VehicleDecommissioned implements ViolationRule {

    @Override
    public String type() {
        return "VEHICLE_DECOMMISSIONED";
    }

    @Override
    public Set<String> datasets() {
        return Set.of(VehicleValidator.ID, WaybillValidator.ID);
    }

    @Override
    public List<Violation> find(ReportData data) {
        return data.waybills().stream()
                .filter(trip -> data.vehicles().get(trip.vehicleId()).status().equals("decommissioned"))
                .map(trip -> Violation.waybill(type(), trip, null, Map.of()))
                .toList();
    }
}
