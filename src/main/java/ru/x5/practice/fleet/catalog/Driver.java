package ru.x5.practice.fleet.catalog;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import java.util.Map;

public record Driver(
        @JsonProperty("driver_id") String driverId,
        @JsonProperty("full_name") String fullName,
        @JsonProperty("license_number") String licenseNumber,
        @JsonProperty("license_categories") List<String> licenseCategories,
        @JsonProperty("license_valid_until") String licenseValidUntil,
        @JsonProperty("hired_at") String hiredAt,
        String status
) {
    public static Driver from(Map<String, String> fields) {
        return new Driver(
                fields.get("driver_id"),
                fields.get("full_name"),
                fields.get("license_number"),
                List.of(fields.get("license_categories").split(";")),
                fields.get("license_valid_until"),
                fields.get("hired_at"),
                fields.get("status")
        );
    }
}
