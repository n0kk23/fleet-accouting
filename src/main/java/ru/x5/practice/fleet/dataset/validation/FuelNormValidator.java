package ru.x5.practice.fleet.dataset.validation;

import static ru.x5.practice.fleet.dataset.validation.FieldValidation.require;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Component;
import ru.x5.practice.fleet.dataset.Dataset;
import ru.x5.practice.fleet.dataset.RecordLookup;

@Component
public final class FuelNormValidator implements Dataset {

    private static final List<String> COLUMNS = List.of("fuel_type", "season", "coefficient");

    private static final Set<String> SEASONS = Set.of("summer", "winter");
    private static final BigDecimal MIN_COEFFICIENT = new BigDecimal("0.5");
    private static final BigDecimal MAX_COEFFICIENT = new BigDecimal("2.0");

    @Override
    public String id() {
        return "fuel_norms";
    }

    @Override
    public List<String> columns() {
        return COLUMNS;
    }

    @Override
    public String recordKey(Map<String, String> fields) {
        return fields.getOrDefault("fuel_type", "") + ":" + fields.getOrDefault("season", "");
    }

    @Override
    public Map<String, String> validate(Map<String, String> fields, RecordLookup references) {
        require(VehicleValidator.FUEL_TYPES.contains(fields.getOrDefault("fuel_type", "")), "fuel_type", "INVALID_VALUE");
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
