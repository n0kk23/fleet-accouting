package ru.x5.practice.fleet.dataset.validation;

import static ru.x5.practice.fleet.utils.FieldValidation.require;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;
import ru.x5.practice.fleet.dataset.Dataset;
import ru.x5.practice.fleet.dataset.RecordLookup;
import ru.x5.practice.fleet.utils.FieldValidation;

@Component
public final class FuelRecordValidator implements Dataset {

    public static final String ID = "fuel_records";

    private record FuelPurchase(BigDecimal liters, BigDecimal pricePerLiter) {
        private Map<String, String> normalize(Map<String, String> fields) {
            var normalized = new HashMap<>(fields);
            normalized.put("liters", liters.stripTrailingZeros().toPlainString());
            normalized.put("price_per_liter", pricePerLiter.stripTrailingZeros().toPlainString());
            return normalized;
        }
    }

    private static final String RECORD_ID_FIELD = "record_id";

    private static final List<String> COLUMNS = List.of(
            RECORD_ID_FIELD, "vehicle_id", "driver_id", "filled_at",
            "liters", "price_per_liter", "station"
    );

    private static final Pattern RECORD_ID = Pattern.compile("F-[0-9]{6}");

    @Override
    public String id() {
        return ID;
    }

    @Override
    public List<String> columns() {
        return COLUMNS;
    }

    @Override
    public String keyField() {
        return RECORD_ID_FIELD;
    }

    @Override
    public String recordKey(Map<String, String> fields) {
        return fields.getOrDefault(keyField(), "");
    }

    @Override
    public @Nullable String uniqueField() {
        return null;
    }

    @Override
    public Set<String> optionalFields() {
        return Set.of("driver_id", "station");
    }

    @Override
    public Map<String, String> validate(Map<String, String> fields, RecordLookup references) {
        FieldValidation.format(fields, RECORD_ID_FIELD, RECORD_ID);
        var vehicleId = FieldValidation.format(fields, "vehicle_id", VehicleValidator.VEHICLE_ID_PATTERN);

        var driverId = fields.getOrDefault("driver_id", "");
        var hasDriver = !driverId.isEmpty();
        if (hasDriver) {
            FieldValidation.format(fields, "driver_id", DriverValidator.DRIVER_ID_PATTERN);
        }

        FieldValidation.timestamp(fields, "filled_at");
        var liters = FieldValidation.positiveDecimal(fields, "liters");
        var price = FieldValidation.decimal(fields, "price_per_liter");
        var purchase = new FuelPurchase(liters, price);

        require(references.exists(VehicleValidator.ID, vehicleId), "vehicle_id", "REFERENCE_NOT_FOUND");
        if (hasDriver) {
            require(references.exists(DriverValidator.ID, driverId), "driver_id", "REFERENCE_NOT_FOUND");
        }

        return purchase.normalize(fields);
    }
}
