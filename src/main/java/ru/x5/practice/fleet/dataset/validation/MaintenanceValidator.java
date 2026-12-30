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
public final class MaintenanceValidator implements Dataset {

    public static final String ID = "maintenance";

    private record ServiceValues(int odometerKm, BigDecimal cost) {
        private Map<String, String> normalize(Map<String, String> fields) {
            var normalized = new HashMap<>(fields);
            normalized.put("odometer_km", Integer.toString(odometerKm));
            normalized.put("cost", cost.stripTrailingZeros().toPlainString());
            return normalized;
        }
    }

    private static final String MAINTENANCE_ID_FIELD = "maintenance_id";

    private static final List<String> COLUMNS = List.of(
            MAINTENANCE_ID_FIELD, "vehicle_id", "type", "started_at", "finished_at",
            "odometer_km", "cost", "description"
    );

    private static final Pattern MAINTENANCE_ID = Pattern.compile("M-[0-9]{5}");
    private static final Set<String> TYPES = Set.of("scheduled", "repair");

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
        return MAINTENANCE_ID_FIELD;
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
        return Set.of("finished_at", "description");
    }

    @Override
    public Map<String, String> validate(Map<String, String> fields, RecordLookup references) {
        FieldValidation.format(fields, MAINTENANCE_ID_FIELD, MAINTENANCE_ID);
        var vehicleId = FieldValidation.format(fields, "vehicle_id", VehicleValidator.VEHICLE_ID_PATTERN);
        require(TYPES.contains(fields.getOrDefault("type", "")), "type", "INVALID_VALUE");

        var start = FieldValidation.timestamp(fields, "started_at");
        if (!fields.getOrDefault("finished_at", "").isEmpty()) {
            var finish = FieldValidation.timestamp(fields, "finished_at");
            require(!finish.isBefore(start), "finished_at", "CROSS_FIELD_VIOLATION");
        }

        var odometer = FieldValidation.odometer(fields, "odometer_km");
        var cost = FieldValidation.decimal(fields, "cost");
        var service = new ServiceValues(odometer, cost);
        require(references.exists(VehicleValidator.ID, vehicleId), "vehicle_id", "REFERENCE_NOT_FOUND");

        return service.normalize(fields);
    }
}
