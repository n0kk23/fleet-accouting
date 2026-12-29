package ru.x5.practice.fleet.dataset.validation;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import ru.x5.practice.fleet.dataset.error.RowValidationException;

public class FieldValidationTest {

    @Test
    public void acceptsLeapDayAndPreservesTimestampSeconds() {
        var fields = Map.of("date", "2024-02-29", "timestamp", "2024-02-29T14:30:09");

        assertDoesNotThrow(() -> FieldValidation.date(fields, "date"));
        assertEquals(LocalDateTime.of(2024, 2, 29, 14, 30, 9), FieldValidation.timestamp(fields, "timestamp"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"2025-02-29", "2024-2-29", "+10000-02-28"})
    public void rejectsInvalidCalendarDatesAndNonCanonicalDateFormats(String value) {
        var error = assertThrows(RowValidationException.class,
                () -> FieldValidation.date(Map.of("date", value), "date"));

        assertEquals("INVALID_FORMAT", error.code());
    }

    @ParameterizedTest
    @ValueSource(strings = {"2024-02-29T14:30", "2024-02-29T14:30:09Z", "2024-02-29T24:00:00"})
    public void rejectsMissingSecondsOffsetsAndInvalidHours(String value) {
        var error = assertThrows(RowValidationException.class,
                () -> FieldValidation.timestamp(Map.of("filled_at", value), "filled_at"));

        assertEquals("filled_at", error.field());
        assertEquals("INVALID_FORMAT", error.code());
    }

    @ParameterizedTest
    @CsvSource({"+1, INVALID_FORMAT", "-1, INVALID_FORMAT", "2147483648, INVALID_VALUE"})
    public void distinguishesIntegerSyntaxFromOverflow(String value, String expectedCode) {
        var error = assertThrows(RowValidationException.class,
                () -> FieldValidation.integer(Map.of("year", value), "year"));

        assertEquals(expectedCode, error.code());
    }

    @Test
    public void enforcesInclusiveOdometerLimit() {
        assertEquals(2_000_000, FieldValidation.odometer(Map.of("odometer_km", "02000000"), "odometer_km"));

        var error = assertThrows(RowValidationException.class,
                () -> FieldValidation.odometer(Map.of("odometer_km", "2000001"), "odometer_km"));

        assertEquals("INVALID_VALUE", error.code());
    }

    @Test
    public void parsesDecimalExactlyAndRejectsZeroWhenPositiveIsRequired() {
        assertEquals(new BigDecimal("0.10"), FieldValidation.decimal(Map.of("liters", "0.10"), "liters"));

        var error = assertThrows(RowValidationException.class,
                () -> FieldValidation.positiveDecimal(Map.of("liters", "0.00"), "liters"));

        assertEquals("INVALID_VALUE", error.code());
    }

    @ParameterizedTest
    @CsvSource({"1e3, INVALID_FORMAT", "123456789012345678901234567890123, INVALID_VALUE"})
    public void distinguishesDecimalSyntaxFromLengthLimit(String value, String expectedCode) {
        var error = assertThrows(RowValidationException.class,
                () -> FieldValidation.decimal(Map.of("liters", value), "liters"));

        assertEquals(expectedCode, error.code());
    }
}
