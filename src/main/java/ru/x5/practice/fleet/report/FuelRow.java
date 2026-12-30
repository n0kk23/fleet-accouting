package ru.x5.practice.fleet.report;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;
import org.jspecify.annotations.Nullable;

public record FuelRow(
        @JsonProperty("vehicle_id") String vehicleId,
        String plate,
        @JsonProperty("fuel_type") String fuelType,
        @JsonProperty("mileage_km") long mileageKm,
        @JsonProperty("norm_liters") BigDecimal normLiters,
        @JsonProperty("actual_liters") BigDecimal actualLiters,
        @JsonProperty("deviation_liters") BigDecimal deviationLiters,
        @JsonProperty("deviation_pct") @Nullable BigDecimal deviationPct,
        boolean overrun
) {}
