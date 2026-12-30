package ru.x5.practice.fleet.report.violation;

import java.math.RoundingMode;
import java.util.HashMap;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Component;
import ru.x5.practice.fleet.report.FuelConsumption;
import ru.x5.practice.fleet.report.ReportData;
import ru.x5.practice.fleet.report.VehicleMonth;
import ru.x5.practice.fleet.report.Violation;

@Component
public final class FuelOverrun implements ViolationRule {

    @Override
    public String type() {
        return "FUEL_OVERRUN";
    }

    @Override
    public Set<String> datasets() {
        return FuelConsumption.DATASETS;
    }

    @Override
    public List<Violation> find(ReportData data) {
        return FuelConsumption.summarize(data, null).entrySet().stream()
                .filter(entry -> {
                    var fuel = entry.getValue();
                    return fuel.actualLiters().compareTo(fuel.normLiters().multiply(FuelConsumption.OVERRUN_FACTOR)) > 0;
                })
                .map(entry -> violation(entry.getKey(), entry.getValue()))
                .toList();
    }

    private Violation violation(VehicleMonth month, FuelConsumption fuel) {
        var norm = fuel.normLiters();
        var actual = fuel.actualLiters();
        var details = new HashMap<String, Object>();
        details.put("year", month.month().getYear());
        details.put("month", month.month().getMonthValue());
        details.put("mileage_km", fuel.mileageKm());
        details.put("norm_liters", norm.setScale(2, RoundingMode.HALF_UP));
        details.put("actual_liters", actual.setScale(2, RoundingMode.HALF_UP));
        details.put("deviation_pct", norm.signum() == 0
                ? null
                : actual.subtract(norm).movePointRight(2).divide(norm, 1, RoundingMode.HALF_UP));

        return new Violation(
                type(),
                month.month().atDay(1) + "T00:00:00",
                month.vehicleId(),
                null,
                "vehicle_month",
                month.vehicleId(),
                null,
                details
        );
    }
}
