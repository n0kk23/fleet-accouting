package ru.x5.practice.fleet.report.violation;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import ru.x5.practice.fleet.catalog.Waybill;
import ru.x5.practice.fleet.report.Violation;

public final class WaybillOverlaps {

    private WaybillOverlaps() {}

    public static List<Violation> find(
            List<Waybill> waybills,
            Function<Waybill, String> groupBy,
            String type
    ) {
        var activeByGroup = new HashMap<String, List<Waybill>>();
        var rows = new ArrayList<Violation>();

        for (var trip : waybills) {
            if (trip.departureAt().equals(trip.returnAt())) {
                continue;
            }

            var active = activeByGroup.computeIfAbsent(groupBy.apply(trip), id -> new ArrayList<>());
            active.removeIf(previous -> previous.returnAt().compareTo(trip.departureAt()) <= 0);

            for (var previous : active) {
                var details = Map.<String, Object>of(
                        "related_departure_at", previous.departureAt(),
                        "related_return_at", previous.returnAt()
                );

                rows.add(Violation.waybill(type, trip, previous.waybillId(), details));
            }

            active.add(trip);
        }

        return rows;
    }
}
