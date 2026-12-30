package ru.x5.practice.fleet.report;

import com.fasterxml.jackson.annotation.JsonProperty;
import org.jspecify.annotations.Nullable;

public record MaintenanceDueRow(
        @JsonProperty("vehicle_id") String vehicleId,
        String plate,
        @JsonProperty("current_odometer_km") int currentOdometerKm,
        @JsonProperty("service_odometer_km") int serviceOdometerKm,
        @JsonProperty("last_service_at") @Nullable String lastServiceAt,
        @JsonProperty("service_interval_km") int serviceIntervalKm,
        @JsonProperty("km_since_service") int kmSinceService,
        @JsonProperty("km_remaining") int kmRemaining,
        String status
) {}
