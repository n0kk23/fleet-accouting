package ru.x5.practice.fleet.dataset.validation;

import static ru.x5.practice.fleet.utils.FieldValidation.require;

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
public final class WaybillValidator implements Dataset {

    public static final String ID = "waybills";

    private record TripMileage(int start, int end) {
        private TripMileage {
            require(end >= start, "odometer_end", "CROSS_FIELD_VIOLATION");
        }
        private Map<String, String> normalize(Map<String, String> fields) {
            var normalized = new HashMap<>(fields);
            normalized.put("odometer_start", Integer.toString(start));
            normalized.put("odometer_end", Integer.toString(end));
            return normalized;
        }
    }

    private static final String WAYBILL_ID_FIELD = "waybill_id";

    private static final List<String> COLUMNS = List.of(
            WAYBILL_ID_FIELD, "vehicle_id", "driver_id", "departure_at", "return_at",
            "odometer_start", "odometer_end", "route_description"
    );

    private static final Pattern WAYBILL_ID = Pattern.compile("WB-[0-9]{6}");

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
        return WAYBILL_ID_FIELD;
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
        return Set.of("route_description");
    }

    @Override
    public Map<String, String> validate(Map<String, String> fields, RecordLookup references) {
        FieldValidation.format(fields, WAYBILL_ID_FIELD, WAYBILL_ID);
        var vehicleId = FieldValidation.format(fields, "vehicle_id", VehicleValidator.VEHICLE_ID_PATTERN);
        var driverId = FieldValidation.format(fields, "driver_id", DriverValidator.DRIVER_ID_PATTERN);

        var departure = FieldValidation.timestamp(fields, "departure_at");
        var returned = FieldValidation.timestamp(fields, "return_at");
        require(!returned.isBefore(departure), "return_at", "CROSS_FIELD_VIOLATION");

        var odometerStart = FieldValidation.odometer(fields, "odometer_start");
        var odometerEnd = FieldValidation.odometer(fields, "odometer_end");
        var mileage = new TripMileage(odometerStart, odometerEnd);

        require(references.exists(VehicleValidator.ID, vehicleId), "vehicle_id", "REFERENCE_NOT_FOUND");
        require(references.exists(DriverValidator.ID, driverId), "driver_id", "REFERENCE_NOT_FOUND");

        return mileage.normalize(fields);
    }
}
