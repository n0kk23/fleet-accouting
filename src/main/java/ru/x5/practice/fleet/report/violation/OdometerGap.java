package ru.x5.practice.fleet.report.violation;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Component;
import ru.x5.practice.fleet.catalog.Waybill;
import ru.x5.practice.fleet.dataset.validation.VehicleValidator;
import ru.x5.practice.fleet.dataset.validation.WaybillValidator;
import ru.x5.practice.fleet.report.ReportData;
import ru.x5.practice.fleet.report.Violation;

@Component
public final class OdometerGap implements ViolationRule {

    private static final int ALLOWED_FORWARD_GAP_KM = 5;

    @Override
    public String type() {
        return "ODOMETER_GAP";
    }

    @Override
    public Set<String> datasets() {
        return Set.of(VehicleValidator.ID, WaybillValidator.ID);
    }

    @Override
    public List<Violation> find(ReportData data) {
        var previousByVehicle = new HashMap<String, Waybill>();
        var rows = new ArrayList<Violation>();

        for (var trip : data.waybills()) {
            var previous = previousByVehicle.put(trip.vehicleId(), trip);
            var expected = previous == null
                    ? data.vehicles().get(trip.vehicleId()).odometerKm()
                    : previous.odometerEnd();
            var actual = trip.odometerStart();
            var delta = actual - expected;

            if (delta < 0 || delta > ALLOWED_FORWARD_GAP_KM) {
                var relatedId = previous == null ? null : previous.waybillId();
                var details = Map.<String, Object>of(
                        "expected", expected,
                        "actual", actual,
                        "delta", delta
                );

                rows.add(Violation.waybill(type(), trip, relatedId, details));
            }
        }

        return rows;
    }
}
