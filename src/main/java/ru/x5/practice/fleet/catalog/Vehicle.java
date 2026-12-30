package ru.x5.practice.fleet.catalog;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import ru.x5.practice.fleet.utils.ValueParser;

public record Vehicle(
        @JsonProperty("vehicle_id") String vehicleId,
        String plate,
        String brand,
        String model,
        String type,
        int year,
        @JsonProperty("fuel_type") String fuelType,
        @JsonProperty("base_consumption_l_100km") BigDecimal baseConsumptionL100km,
        @JsonProperty("odometer_km") int odometerKm,
        @JsonProperty("last_service_odometer_km") @Nullable Integer lastServiceOdometerKm,
        @JsonProperty("service_interval_km") int serviceIntervalKm,
        @JsonProperty("license_category") String licenseCategory,
        String status
) {
    public static Vehicle from(Map<String, String> fields) {
        var lastService = fields.getOrDefault("last_service_odometer_km", "");

        return new Vehicle(
                fields.get("vehicle_id"),
                fields.get("plate"),
                fields.get("brand"),
                fields.get("model"),
                fields.get("type"),
                ValueParser.nonNegativeInt(fields.get("year")),
                fields.get("fuel_type"),
                ValueParser.decimal(fields.get("base_consumption_l_100km")),
                ValueParser.nonNegativeInt(fields.get("odometer_km")),
                lastService.isEmpty() ? null : ValueParser.nonNegativeInt(lastService),
                ValueParser.nonNegativeInt(fields.get("service_interval_km")),
                fields.get("license_category"),
                fields.get("status")
        );
    }
}
