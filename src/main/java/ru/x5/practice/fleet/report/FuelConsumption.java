package ru.x5.practice.fleet.report;

import java.math.BigDecimal;
import java.time.Month;
import java.time.YearMonth;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import ru.x5.practice.fleet.dataset.validation.FuelNormValidator;
import ru.x5.practice.fleet.dataset.validation.FuelRecordValidator;
import ru.x5.practice.fleet.dataset.validation.VehicleValidator;
import ru.x5.practice.fleet.dataset.validation.WaybillValidator;
import ru.x5.practice.fleet.persistence.FleetRecord;
import ru.x5.practice.fleet.report.exception.FuelNormMissingException;
import ru.x5.practice.fleet.utils.ValueParser;

public record FuelConsumption(long mileageKm, BigDecimal normLiters, BigDecimal actualLiters) {

    public static final Set<String> DATASETS = Set.of(
            FuelNormValidator.ID, FuelRecordValidator.ID, VehicleValidator.ID, WaybillValidator.ID
    );

    public static final BigDecimal OVERRUN_FACTOR = new BigDecimal("1.10");

    private static final FuelConsumption ZERO = new FuelConsumption(0, BigDecimal.ZERO, BigDecimal.ZERO);

    public static Map<VehicleMonth, FuelConsumption> summarize(ReportData data, @Nullable YearMonth period) {
        var coefficients = data.fuelNorms().stream()
                .collect(Collectors.toMap(
                        FleetRecord::key,
                        record -> ValueParser.decimal(record.fields().get("coefficient"))
                ));
        var totals = new HashMap<VehicleMonth, FuelConsumption>();

        for (var trip : data.waybills()) {
            var month = new VehicleMonth(trip.vehicleId(), trip.departureAt());
            if (period != null && !month.month().equals(period)) {
                continue;
            }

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

            var total = totals.getOrDefault(month, ZERO);
            totals.put(month, new FuelConsumption(
                    total.mileageKm() + trip.mileageKm(),
                    total.normLiters().add(norm),
                    total.actualLiters()
            ));
        }

        for (var purchase : data.fuelRecords()) {
            var fields = purchase.fields();
            var month = new VehicleMonth(fields.get("vehicle_id"), fields.get("filled_at"));
            if (period == null || month.month().equals(period)) {
                var liters = ValueParser.decimal(fields.get("liters"));
                var total = totals.getOrDefault(month, ZERO);
                totals.put(month, new FuelConsumption(
                        total.mileageKm(),
                        total.normLiters(),
                        total.actualLiters().add(liters)
                ));
            }
        }

        return totals;
    }
}
