package ru.x5.practice.fleet.report.violation;

import java.math.BigDecimal;
import java.util.List;
import ru.x5.practice.fleet.catalog.Driver;
import ru.x5.practice.fleet.catalog.Vehicle;
import ru.x5.practice.fleet.catalog.Waybill;

public final class ViolationFixtures {

    private ViolationFixtures() {}

    public static Vehicle vehicle(String id, String status) {
        return new Vehicle(id, "А123ВС77", "Test", "Test", "truck", 2020, "diesel",
                BigDecimal.TEN, 1000, null, 1000, "C", status);
    }

    public static Driver driver(String id, String category, String validUntil) {
        return new Driver(id, "Test Driver", "00 00 000001", List.of(category), validUntil, "2020-01-01", "active");
    }

    public static Waybill trip(String id, String vehicleId, String driverId, String start, String end, int fromKm, int toKm) {
        return new Waybill(id, vehicleId, driverId, "2025-01-01T" + start + ":00", "2025-01-01T" + end + ":00",
                fromKm, toKm, null, toKm - fromKm);
    }
}
