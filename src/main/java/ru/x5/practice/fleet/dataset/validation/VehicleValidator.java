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
public final class VehicleValidator implements Dataset {
    private record VehicleValues(
            int year,
            BigDecimal baseConsumption,
            int odometerKm,
            @Nullable Integer lastServiceOdometerKm,
            int serviceIntervalKm
    ) {
        private Map<String, String> normalize(Map<String, String> fields) {
            var normalized = new HashMap<>(fields);
            normalized.put("year", Integer.toString(year));
            normalized.put("base_consumption_l_100km", baseConsumption.stripTrailingZeros().toPlainString());
            normalized.put("odometer_km", Integer.toString(odometerKm));
            if (lastServiceOdometerKm != null) {
                normalized.put("last_service_odometer_km", Integer.toString(lastServiceOdometerKm));
            }
            normalized.put("service_interval_km", Integer.toString(serviceIntervalKm));
            return normalized;
        }
    }

    public static final String ID = "vehicles";
    public static final Pattern VEHICLE_ID_PATTERN = Pattern.compile("V-[0-9]{3}");
    public static final Set<String> FUEL_TYPES = Set.of("diesel", "petrol", "gas");
    public static final Set<String> TYPES = Set.of("truck", "car", "bus");
    public static final Set<String> STATUSES = Set.of("active", "decommissioned");

    private static final String VEHICLE_ID_FIELD = "vehicle_id";

    private static final List<String> COLUMNS = List.of(
            VEHICLE_ID_FIELD, "plate", "brand", "model", "type", "year", "fuel_type",
            "base_consumption_l_100km", "odometer_km", "last_service_odometer_km",
            "service_interval_km", "license_category", "status"
    );

    private static final Pattern PLATE =
            Pattern.compile("[АВЕКМНОРСТУХ][0-9]{3}[АВЕКМНОРСТУХ]{2}[0-9]{2,3}");

    private static final int MIN_YEAR = 1990;
    private static final int MAX_YEAR = 2100;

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
        return VEHICLE_ID_FIELD;
    }

    @Override
    public String recordKey(Map<String, String> fields) {
        return fields.getOrDefault(keyField(), "");
    }

    @Override
    public String uniqueField() {
        return "plate";
    }

    @Override
    public Set<String> optionalFields() {
        return Set.of("last_service_odometer_km");
    }

    @Override
    public Map<String, String> validate(Map<String, String> fields, RecordLookup references) {
        FieldValidation.format(fields, VEHICLE_ID_FIELD, VEHICLE_ID_PATTERN);
        FieldValidation.format(fields, "plate", PLATE);
        require(TYPES.contains(fields.getOrDefault("type", "")), "type", "INVALID_VALUE");

        var year = FieldValidation.integer(fields, "year");
        require(year >= MIN_YEAR && year <= MAX_YEAR, "year", "INVALID_VALUE");
        require(FUEL_TYPES.contains(fields.getOrDefault("fuel_type", "")), "fuel_type", "INVALID_VALUE");

        var consumption = FieldValidation.positiveDecimal(fields, "base_consumption_l_100km");
        var odometer = FieldValidation.odometer(fields, "odometer_km");
        var lastService = lastServiceOdometer(fields, odometer);

        var interval = FieldValidation.integer(fields, "service_interval_km");
        require(interval > 0, "service_interval_km", "INVALID_VALUE");
        var category = fields.getOrDefault("license_category", "");
        require(DriverValidator.LICENSE_CATEGORIES.contains(category), "license_category", "INVALID_VALUE");
        require(STATUSES.contains(fields.getOrDefault("status", "")), "status", "INVALID_VALUE");

        return new VehicleValues(year, consumption, odometer, lastService, interval).normalize(fields);
    }

    private static @Nullable Integer lastServiceOdometer(Map<String, String> fields, int odometer) {
        var field = "last_service_odometer_km";
        if (fields.getOrDefault(field, "").isEmpty()) {
            return null;
        }

        var lastService = FieldValidation.odometer(fields, field);
        require(lastService <= odometer, field, "CROSS_FIELD_VIOLATION");
        return lastService;
    }
}
