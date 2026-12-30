package ru.x5.practice.fleet.dataset;

import java.time.LocalDate;
import org.jspecify.annotations.Nullable;
import ru.x5.practice.fleet.utils.ValueParser;

public record DateRange(@Nullable LocalDate from, @Nullable LocalDate to) {

    public static final DateRange UNBOUNDED = new DateRange(null, null);

    public boolean contains(String timestamp) {
        var date = ValueParser.date(timestamp.substring(0, 10));
        return (from == null || !date.isBefore(from)) && (to == null || !date.isAfter(to));
    }
}
