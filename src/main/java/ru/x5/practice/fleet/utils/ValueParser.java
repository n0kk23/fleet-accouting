package ru.x5.practice.fleet.utils;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.format.ResolverStyle;
import java.time.temporal.ChronoField;
import java.util.Locale;
import java.util.regex.Pattern;

public final class ValueParser {

    private static final Pattern INTEGER = Pattern.compile("[0-9]+");
    private static final Pattern DECIMAL = Pattern.compile("[0-9]+(?:\\.[0-9]+)?");
    private static final int MAX_DECIMAL_LENGTH = 32;

    private static final DateTimeFormatter YEAR_MONTH = new DateTimeFormatterBuilder()
            .appendValue(ChronoField.YEAR, 4)
            .appendPattern("-MM")
            .toFormatter(Locale.ROOT)
            .withResolverStyle(ResolverStyle.STRICT);
    private static final DateTimeFormatter DATE = new DateTimeFormatterBuilder()
            .append(YEAR_MONTH)
            .appendPattern("-dd")
            .toFormatter(Locale.ROOT)
            .withResolverStyle(ResolverStyle.STRICT);
    private static final DateTimeFormatter TIMESTAMP = new DateTimeFormatterBuilder()
            .append(DATE)
            .appendPattern("'T'HH:mm:ss")
            .toFormatter(Locale.ROOT)
            .withResolverStyle(ResolverStyle.STRICT);

    private ValueParser() {}

    public static int nonNegativeInt(String value) {
        requireFormat(value, INTEGER);
        return Integer.parseInt(value);
    }

    public static long nonNegativeLong(String value) {
        requireFormat(value, INTEGER);
        return Long.parseLong(value);
    }

    public static BigDecimal decimal(String value) {
        requireFormat(value, DECIMAL);
        if (value.length() > MAX_DECIMAL_LENGTH) {
            throw new NumberFormatException("Decimal value is too long");
        }

        return new BigDecimal(value);
    }

    public static YearMonth yearMonth(String value) {
        return YearMonth.parse(value, YEAR_MONTH);
    }

    public static LocalDate date(String value) {
        return LocalDate.parse(value, DATE);
    }

    public static LocalDateTime timestamp(String value) {
        return LocalDateTime.parse(value, TIMESTAMP);
    }

    private static void requireFormat(String value, Pattern pattern) {
        if (!pattern.matcher(value).matches()) {
            throw new IllegalArgumentException("Invalid numeric format");
        }
    }
}
