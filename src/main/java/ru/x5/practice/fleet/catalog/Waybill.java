package ru.x5.practice.fleet.catalog;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.Comparator;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import ru.x5.practice.fleet.utils.ValueParser;

public record Waybill(
        @JsonProperty("waybill_id") String waybillId,
        @JsonProperty("vehicle_id") String vehicleId,
        @JsonProperty("driver_id") String driverId,
        @JsonProperty("departure_at") String departureAt,
        @JsonProperty("return_at") String returnAt,
        @JsonProperty("odometer_start") int odometerStart,
        @JsonProperty("odometer_end") int odometerEnd,
        @JsonProperty("route_description") @Nullable String routeDescription,
        @JsonProperty("mileage_km") int mileageKm
) {
    public static final Comparator<Waybill> BY_DEPARTURE = Comparator.comparing(Waybill::departureAt)
            .thenComparing(Waybill::waybillId);

    public static Waybill from(Map<String, String> fields) {
        var start = ValueParser.nonNegativeInt(fields.get("odometer_start"));
        var end = ValueParser.nonNegativeInt(fields.get("odometer_end"));
        var mileageKm = end - start;
        var route = fields.getOrDefault("route_description", "");

        return new Waybill(
                fields.get("waybill_id"),
                fields.get("vehicle_id"),
                fields.get("driver_id"),
                fields.get("departure_at"),
                fields.get("return_at"),
                start,
                end,
                route.isEmpty() ? null : route,
                mileageKm
        );
    }
}
