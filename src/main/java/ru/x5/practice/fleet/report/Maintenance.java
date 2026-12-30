package ru.x5.practice.fleet.report;

import java.util.Comparator;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import ru.x5.practice.fleet.catalog.Waybill;
import ru.x5.practice.fleet.utils.ValueParser;

public record Maintenance(
        String id,
        String vehicleId,
        String type,
        String startedAt,
        @Nullable String finishedAt,
        int odometerKm
) {

    public static final Comparator<Maintenance> BY_START = Comparator.comparing(Maintenance::startedAt)
            .thenComparing(Maintenance::id);

    public static Maintenance from(Map<String, String> fields) {
        // Пустая ячейка CSV или отсутствующий ключ означают, что срок окончания не указан.
        // В отчёте null обозначает обслуживание без ограничения по времени.
        var finished = fields.getOrDefault("finished_at", "");

        return new Maintenance(
                fields.get("maintenance_id"),
                fields.get("vehicle_id"),
                fields.get("type"),
                fields.get("started_at"),
                finished.isEmpty() ? null : finished,
                ValueParser.nonNegativeInt(fields.get("odometer_km"))
        );
    }

    public boolean intersects(Waybill trip) {
        return !trip.departureAt().equals(trip.returnAt())
                && startedAt.compareTo(trip.returnAt()) < 0
                && (finishedAt == null || (
                        startedAt.compareTo(finishedAt) < 0
                                && trip.departureAt().compareTo(finishedAt) < 0
                ));
    }
}
