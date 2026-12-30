package ru.x5.practice.fleet.report;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.Comparator;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import ru.x5.practice.fleet.catalog.Waybill;

public record Violation(
        String type,
        @JsonProperty("occurred_at") String occurredAt,
        @JsonProperty("vehicle_id") String vehicleId,
        @JsonProperty("driver_id") @Nullable String driverId,
        @JsonProperty("subject_type") String subjectType,
        @JsonProperty("subject_id") String subjectId,
        @JsonProperty("related_id") @Nullable String relatedId,
        Map<String, Object> details
) {
    public static final Comparator<Violation> REPORT_ORDER = Comparator.comparing(Violation::occurredAt)
            .thenComparing(Violation::type)
            .thenComparing(Violation::subjectId)
            .thenComparing(Violation::relatedId, Comparator.nullsFirst(Comparator.naturalOrder()));

    public static Violation waybill(
            String type,
            Waybill trip,
            @Nullable String relatedId,
            Map<String, Object> details
    ) {
        return new Violation(
                type,
                trip.departureAt(),
                trip.vehicleId(),
                trip.driverId(),
                "waybill",
                trip.waybillId(),
                relatedId,
                details
        );
    }
}
