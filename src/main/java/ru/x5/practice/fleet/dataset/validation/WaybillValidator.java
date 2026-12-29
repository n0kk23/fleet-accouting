package ru.x5.practice.fleet.dataset.validation;

import static ru.x5.practice.fleet.dataset.validation.FieldValidation.require;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;
import ru.x5.practice.fleet.dataset.Dataset;
import ru.x5.practice.fleet.dataset.RecordLookup;

@Component
public final class WaybillValidator implements Dataset {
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

    private static final List<String> COLUMNS = List.of(
            "waybill_id", "vehicle_id", "driver_id", "departure_at", "return_at",
            "odometer_start", "odometer_end", "route_description"
    );

    private static final Pattern WAYBILL_ID = Pattern.compile("WB-[0-9]{6}");

    @Override
    public String id() {
        return "waybills";
    }

    @Override
    public List<String> columns() {
        return COLUMNS;
    }

    @Override
    public Set<String> optionalFields() {
        return Set.of("route_description");
    }

    @Override
    public Map<String, String> validate(Map<String, String> fields, RecordLookup references) {
        FieldValidation.format(fields, "waybill_id", WAYBILL_ID);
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
