package ru.x5.practice.fleet.dataset.validation;

import static ru.x5.practice.fleet.utils.FieldValidation.require;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;
import ru.x5.practice.fleet.dataset.Dataset;
import ru.x5.practice.fleet.dataset.RecordLookup;
import ru.x5.practice.fleet.utils.FieldValidation;

@Component
public final class FuelNormValidator implements Dataset {

    public static final String ID = "fuel_norms";

    private static final String FUEL_TYPE_FIELD = "fuel_type";

    private static final List<String> COLUMNS = List.of(FUEL_TYPE_FIELD, "season", "coefficient");

    private static final Set<String> SEASONS = Set.of("summer", "winter");
    private static final BigDecimal MIN_COEFFICIENT = new BigDecimal("0.5");
    private static final BigDecimal MAX_COEFFICIENT = new BigDecimal("2.0");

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
        return FUEL_TYPE_FIELD;
    }

    @Override
    public String recordKey(Map<String, String> fields) {
        return fields.getOrDefault(FUEL_TYPE_FIELD, "") + ":" + fields.getOrDefault("season", "");
    }

    @Override
    public @Nullable String uniqueField() {
        return null;
    }

    @Override
    public Set<String> optionalFields() {
        return Set.of();
    }

    @Override
    public Map<String, String> validate(Map<String, String> fields, RecordLookup references) {
        require(
                VehicleValidator.FUEL_TYPES.contains(fields.getOrDefault(FUEL_TYPE_FIELD, "")),
                FUEL_TYPE_FIELD,
                "INVALID_VALUE"
        );
        require(SEASONS.contains(fields.getOrDefault("season", "")), "season", "INVALID_VALUE");

        var coefficient = FieldValidation.positiveDecimal(fields, "coefficient");
        require(
                coefficient.compareTo(MIN_COEFFICIENT) >= 0 && coefficient.compareTo(MAX_COEFFICIENT) <= 0,
                "coefficient",
                "INVALID_VALUE"
        );

        var normalized = new HashMap<>(fields);
        normalized.put("coefficient", coefficient.stripTrailingZeros().toPlainString());
        return normalized;
    }
}
