package ru.x5.practice.fleet.utils;

import java.time.LocalDate;
import org.jspecify.annotations.Nullable;

public record Day(String start, String end) {

    public Day(LocalDate date) {
        this(date + "T00:00:00", date.plusDays(1) + "T00:00:00");
    }

    public boolean intersects(String startedAt, @Nullable String finishedAt) {
        return startedAt.compareTo(end) < 0
                && (finishedAt == null || (
                        finishedAt.compareTo(start) > 0 && finishedAt.compareTo(startedAt) > 0
                ));
    }
}
