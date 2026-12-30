package ru.x5.practice.fleet.report.violation;

import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Component;
import ru.x5.practice.fleet.catalog.Waybill;
import ru.x5.practice.fleet.dataset.validation.WaybillValidator;
import ru.x5.practice.fleet.report.ReportData;
import ru.x5.practice.fleet.report.Violation;

@Component
public final class VehicleOverlap implements ViolationRule {

    @Override
    public String type() {
        return "VEHICLE_OVERLAP";
    }

    @Override
    public Set<String> datasets() {
        return Set.of(WaybillValidator.ID);
    }

    @Override
    public List<Violation> find(ReportData data) {
        return WaybillOverlaps.find(data.waybills(), Waybill::vehicleId, type());
    }
}
