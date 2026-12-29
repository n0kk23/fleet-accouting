package ru.x5.practice.fleet.dataset.validation;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.time.temporal.ChronoField;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;
import ru.x5.practice.fleet.dataset.error.RowValidationException;

public final class FieldValidation {

    private static final Pattern INTEGER = Pattern.compile("[0-9]+");
    private static final Pattern DECIMAL = Pattern.compile("[0-9]+(?:\\.[0-9]+)?");

    private static final DateTimeFormatter DATE = new DateTimeFormatterBuilder()
            .appendValue(ChronoField.YEAR, 4)
            .appendPattern("-MM-dd")
            .toFormatter(Locale.ROOT)
            .withResolverStyle(ResolverStyle.STRICT);
    private static final DateTimeFormatter TIMESTAMP = new DateTimeFormatterBuilder()
            .append(DATE)
            .appendPattern("'T'HH:mm:ss")
            .toFormatter(Locale.ROOT)
            .withResolverStyle(ResolverStyle.STRICT);

    private static final int MAX_ODOMETER_KM = 2_000_000;
    private static final int MAX_DECIMAL_LENGTH = 32;

    private FieldValidation() {}

    public static String format(Map<String, String> fields, String field, Pattern pattern) {
        var value = fields.getOrDefault(field, "");
        require(pattern.matcher(value).matches(), field, "INVALID_FORMAT");
        return value;
    }

    public static int integer(Map<String, String> fields, String field) {
        var value = format(fields, field, INTEGER);
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException exception) {
            throw new RowValidationException(field, "INVALID_VALUE");
        }
    }

    public static int odometer(Map<String, String> fields, String field) {
        var value = integer(fields, field);
        require(value <= MAX_ODOMETER_KM, field, "INVALID_VALUE");
        return value;
    }

    public static BigDecimal decimal(Map<String, String> fields, String field) {
        var value = format(fields, field, DECIMAL);
        require(value.length() <= MAX_DECIMAL_LENGTH, field, "INVALID_VALUE");
        return new BigDecimal(value);
    }

    public static BigDecimal positiveDecimal(Map<String, String> fields, String field) {
        var value = decimal(fields, field);
        require(value.signum() > 0, field, "INVALID_VALUE");
        return value;
    }

    public static void date(Map<String, String> fields, String field) {
        try {
            LocalDate.parse(fields.getOrDefault(field, ""), DATE);
        } catch (DateTimeParseException exception) {
            throw new RowValidationException(field, "INVALID_FORMAT");
        }
    }

    public static LocalDateTime timestamp(Map<String, String> fields, String field) {
        try {
            return LocalDateTime.parse(fields.getOrDefault(field, ""), TIMESTAMP);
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
