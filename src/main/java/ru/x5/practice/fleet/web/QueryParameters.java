package ru.x5.practice.fleet.web;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeParseException;
import java.util.Map;
import java.util.function.Predicate;
import org.jspecify.annotations.Nullable;
import ru.x5.practice.fleet.dataset.DateRange;
import ru.x5.practice.fleet.utils.ValueParser;
import ru.x5.practice.fleet.web.error.InvalidParameterException;

public record QueryParameters(Map<String, String> values) {

    public void filter(Map<String, String> filters, String name, Predicate<String> allowed) {
        var value = values.get(name);
        if (value != null) {
            if (!allowed.test(value)) {
                throw new InvalidParameterException("Invalid parameter: " + name);
            }
            filters.put(name, value);
        }
    }

    public int limit() {
        var limit = number("limit", 100);
        if (limit < 1 || limit > 1000) {
            throw new InvalidParameterException("Invalid parameter: limit");
        }
        return (int) limit;
    }

    public DateRange dates() {
        var from = date("from");
        var to = date("to");
        if (from != null && to != null && from.isAfter(to)) {
            throw new InvalidParameterException("Invalid parameter: from/to");
        }
        return new DateRange(from, to);
    }

    public YearMonth month() {
        var year = number("year", 0);
        var month = number("month", 0);
        if (year < 2000 || year > 2100) {
            throw new InvalidParameterException("Invalid parameter: year");
        }
        if (month < 1 || month > 12) {
            throw new InvalidParameterException("Invalid parameter: month");
        }

        return YearMonth.of((int) year, (int) month);
    }

    public LocalDate requiredDate(String name) {
        var date = date(name);
        if (date == null) {
            throw new InvalidParameterException("Invalid parameter: " + name);
        }

        return date;
    }

    public long number(String name, long defaultValue) {
        var value = values.get(name);
        if (value == null) {
            return defaultValue;
        }

        try {
            return ValueParser.nonNegativeLong(value);
        } catch (IllegalArgumentException exception) {
            throw new InvalidParameterException("Invalid parameter: " + name);
        }
    }

    private @Nullable LocalDate date(String name) {
        var value = values.get(name);
        if (value == null) {
            return null;
        }

        try {
            return ValueParser.date(value);
        } catch (DateTimeParseException exception) {
            throw new InvalidParameterException("Invalid parameter: " + name);
        }
    }
}
