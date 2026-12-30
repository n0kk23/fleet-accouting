package ru.x5.practice.fleet.report;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;

public record UtilizationRow(
        @JsonProperty("vehicle_id") String vehicleId,
        String plate,
        String type,
        @JsonProperty("days_in_month") int daysInMonth,
        @JsonProperty("days_on_line") int daysOnLine,
        @JsonProperty("days_in_maintenance") int daysInMaintenance,
        @JsonProperty("days_idle") int daysIdle,
        BigDecimal utilization
) {}
