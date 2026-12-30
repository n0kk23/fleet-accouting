package ru.x5.practice.fleet.dataset.validation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import ru.x5.practice.fleet.dataset.RecordLookup;
import ru.x5.practice.fleet.dataset.error.RowValidationException;

public final class DatasetValidationTest {

    private static final RecordLookup VEHICLE_ONLY = (dataset, id) ->
            VehicleValidator.ID.equals(dataset) && "V-001".equals(id);

    private static final Map<String, String> FUEL_RECORD = Map.of(
            "record_id", "F-000001",
            "vehicle_id", "V-001",
            "driver_id", "",
            "filled_at", "2026-01-15T09:00:00",
            "liters", "12.5",
            "price_per_liter", "62.50",
            "station", ""
    );

    @Test
    public void acceptsFuelRecordWithoutDriver() {
        var validated = new FuelRecordValidator().validate(FUEL_RECORD, VEHICLE_ONLY);

        assertEquals("", validated.get("driver_id"));
    }

    @Test
    public void rejectsUnknownDriverOnFuelRecord() {
        var fields = new HashMap<>(FUEL_RECORD);
        fields.put("driver_id", "D-099");
        var validator = new FuelRecordValidator();

        var error = assertThrows(RowValidationException.class, () -> validator.validate(fields, VEHICLE_ONLY));

        assertEquals("driver_id", error.field());
        assertEquals("REFERENCE_NOT_FOUND", error.code());
    }

    @ParameterizedTest
    @CsvSource({
        "2026-01-15T08:59:59, 1200, return_at",
        "2026-01-15T10:00:00, 999, odometer_end"
    })
    public void rejectsInconsistentWaybillFields(String returnAt, String odometerEnd, String expectedField) {
        var fields = Map.of(
                "waybill_id", "WB-000001",
                "vehicle_id", "V-001",
                "driver_id", "D-001",
                "departure_at", "2026-01-15T09:00:00",
                "return_at", returnAt,
                "odometer_start", "1000",
                "odometer_end", odometerEnd
        );
        var validator = new WaybillValidator();

        var error = assertThrows(RowValidationException.class, () -> validator.validate(fields, (dataset, id) -> true));

        assertEquals(expectedField, error.field());
        assertEquals("CROSS_FIELD_VIOLATION", error.code());
    }
}
