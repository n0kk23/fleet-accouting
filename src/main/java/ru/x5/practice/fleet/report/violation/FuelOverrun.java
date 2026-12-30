package ru.x5.practice.fleet.report.violation;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Month;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;
import ru.x5.practice.fleet.dataset.validation.FuelNormValidator;
import ru.x5.practice.fleet.dataset.validation.FuelRecordValidator;
import ru.x5.practice.fleet.dataset.validation.VehicleValidator;
import ru.x5.practice.fleet.dataset.validation.WaybillValidator;
import ru.x5.practice.fleet.persistence.FleetRecord;
import ru.x5.practice.fleet.report.ReportData;
import ru.x5.practice.fleet.report.Violation;
import ru.x5.practice.fleet.report.exception.FuelNormMissingException;
import ru.x5.practice.fleet.utils.ValueParser;

@Component
public final class FuelOverrun implements ViolationRule {

    private record VehicleMonth(String vehicleId, YearMonth month) {
        private VehicleMonth(String vehicleId, String timestamp) {
            this(vehicleId, ValueParser.yearMonth(timestamp.substring(0, 7)));
        }
    }

    private record FuelAllowance(long mileageKm, BigDecimal liters) {

        private static final FuelAllowance ZERO = new FuelAllowance(0, BigDecimal.ZERO);

        private FuelAllowance plus(FuelAllowance other) {
            return new FuelAllowance(mileageKm + other.mileageKm, liters.add(other.liters));
        }
    }

    private static final BigDecimal OVERRUN_FACTOR = new BigDecimal("1.10");

    @Override
    public String type() {
        return "FUEL_OVERRUN";
    }

    @Override
    public Set<String> datasets() {
        return Set.of(
                FuelNormValidator.ID,
                FuelRecordValidator.ID,
                VehicleValidator.ID,
                WaybillValidator.ID
        );
    }

    @Override
    public List<Violation> find(ReportData data) {
        var coefficients = data.fuelNorms().stream()
                .collect(Collectors.toMap(
                        FleetRecord::key,
                        record -> ValueParser.decimal(record.fields().get("coefficient"))
                ));

        var allowanceByMonth = new HashMap<VehicleMonth, FuelAllowance>();

        for (var trip : data.waybills()) {
            var month = new VehicleMonth(trip.vehicleId(), trip.departureAt());
            var vehicle = data.vehicles().get(trip.vehicleId());
            var departureMonth = month.month().getMonth();
            var season = departureMonth.compareTo(Month.APRIL) < 0 || departureMonth.compareTo(Month.NOVEMBER) >= 0
                    ? "winter"
                    : "summer";

            var coefficient = coefficients.get(vehicle.fuelType() + ":" + season);
            if (coefficient == null) {
                throw new FuelNormMissingException(
                        "Missing " + season + " fuel norm for " + vehicle.fuelType() + " (waybill " + trip.waybillId() + ")"
                );
            }

            var norm = vehicle.baseConsumptionL100km()
                    .multiply(BigDecimal.valueOf(trip.mileageKm()))
                    .multiply(coefficient)
                    .movePointLeft(2);

            allowanceByMonth.merge(month, new FuelAllowance(trip.mileageKm(), norm), FuelAllowance::plus);
        }

        var actualByMonth = new HashMap<VehicleMonth, BigDecimal>();

        for (var purchase : data.fuelRecords()) {
            var fields = purchase.fields();
            var month = new VehicleMonth(fields.get("vehicle_id"), fields.get("filled_at"));
            actualByMonth.merge(month, ValueParser.decimal(fields.get("liters")), BigDecimal::add);
        }

        var rows = new ArrayList<Violation>();

        actualByMonth.forEach((month, actual) -> {
            var allowance = allowanceByMonth.getOrDefault(month, FuelAllowance.ZERO);
            if (actual.compareTo(allowance.liters().multiply(OVERRUN_FACTOR)) > 0) {
                rows.add(overrun(month, allowance, actual));
            }
        });

        return rows;
    }

    private Violation overrun(VehicleMonth month, FuelAllowance allowance, BigDecimal actual) {
        var norm = allowance.liters();
        var details = new HashMap<String, Object>();
        details.put("year", month.month().getYear());
        details.put("month", month.month().getMonthValue());
        details.put("mileage_km", allowance.mileageKm());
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
