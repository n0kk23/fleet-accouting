package ru.x5.practice.fleet.dataset.validation;

import static ru.x5.practice.fleet.utils.FieldValidation.require;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;
import ru.x5.practice.fleet.dataset.Dataset;
import ru.x5.practice.fleet.dataset.RecordLookup;
import ru.x5.practice.fleet.utils.FieldValidation;

@Component
public final class DriverValidator implements Dataset {

    public static final String ID = "drivers";
    public static final Pattern DRIVER_ID_PATTERN = Pattern.compile("D-[0-9]{3}");
    public static final Set<String> LICENSE_CATEGORIES = Set.of("B", "C", "D");
    public static final Set<String> STATUSES = Set.of("active", "dismissed");

    private static final String DRIVER_ID_FIELD = "driver_id";

    private static final List<String> COLUMNS = List.of(
            DRIVER_ID_FIELD, "full_name", "license_number", "license_categories",
            "license_valid_until", "hired_at", "status"
    );

    private static final Pattern LICENSE_NUMBER = Pattern.compile("[0-9]{2} [0-9]{2} [0-9]{6}");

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
        return DRIVER_ID_FIELD;
    }

    @Override
    public String recordKey(Map<String, String> fields) {
        return fields.getOrDefault(keyField(), "");
    }

    @Override
    public String uniqueField() {
        return "license_number";
    }

    @Override
    public Set<String> optionalFields() {
        return Set.of();
    }

    @Override
    public Map<String, String> validate(Map<String, String> fields, RecordLookup references) {
        FieldValidation.format(fields, DRIVER_ID_FIELD, DRIVER_ID_PATTERN);
        FieldValidation.format(fields, "license_number", LICENSE_NUMBER);

        var categoryField = "license_categories";
        var categories = fields.getOrDefault(categoryField, "");
        for (var category : categories.split(";", -1)) {
            require(LICENSE_CATEGORIES.contains(category), categoryField, "INVALID_VALUE");
        }

        FieldValidation.date(fields, "license_valid_until");
        FieldValidation.date(fields, "hired_at");
        require(STATUSES.contains(fields.getOrDefault("status", "")), "status", "INVALID_VALUE");
        return fields;
    }
}
