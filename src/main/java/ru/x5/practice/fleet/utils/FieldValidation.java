package ru.x5.practice.fleet.utils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.Map;
import java.util.regex.Pattern;
import ru.x5.practice.fleet.dataset.error.RowValidationException;

public final class FieldValidation {

    private static final int MAX_ODOMETER_KM = 2_000_000;

    private FieldValidation() {}

    public static String format(Map<String, String> fields, String field, Pattern pattern) {
        var value = fields.getOrDefault(field, "");
        require(pattern.matcher(value).matches(), field, "INVALID_FORMAT");
        return value;
    }

    public static int integer(Map<String, String> fields, String field) {
        try {
            return ValueParser.nonNegativeInt(fields.getOrDefault(field, ""));
        } catch (NumberFormatException exception) {
            throw new RowValidationException(field, "INVALID_VALUE");
        } catch (IllegalArgumentException exception) {
            throw new RowValidationException(field, "INVALID_FORMAT");
        }
    }

    public static int odometer(Map<String, String> fields, String field) {
        var value = integer(fields, field);
        require(value <= MAX_ODOMETER_KM, field, "INVALID_VALUE");
        return value;
    }

    public static BigDecimal decimal(Map<String, String> fields, String field) {
        try {
            return ValueParser.decimal(fields.getOrDefault(field, ""));
        } catch (NumberFormatException exception) {
            throw new RowValidationException(field, "INVALID_VALUE");
        } catch (IllegalArgumentException exception) {
            throw new RowValidationException(field, "INVALID_FORMAT");
        }
    }

    public static BigDecimal positiveDecimal(Map<String, String> fields, String field) {
        var value = decimal(fields, field);
        require(value.signum() > 0, field, "INVALID_VALUE");
        return value;
    }

    public static void date(Map<String, String> fields, String field) {
        try {
            ValueParser.date(fields.getOrDefault(field, ""));
        } catch (DateTimeParseException exception) {
            throw new RowValidationException(field, "INVALID_FORMAT");
        }
    }

    public static LocalDateTime timestamp(Map<String, String> fields, String field) {
        try {
            return ValueParser.timestamp(fields.getOrDefault(field, ""));
        } catch (DateTimeParseException exception) {
            throw new RowValidationException(field, "INVALID_FORMAT");
        }
    }

    public static void require(boolean condition, String field, String code) {
        if (!condition) {
            throw new RowValidationException(field, code);
        }
    }
}
