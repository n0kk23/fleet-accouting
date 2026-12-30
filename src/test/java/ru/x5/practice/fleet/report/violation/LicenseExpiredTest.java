package ru.x5.practice.fleet.report.violation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static ru.x5.practice.fleet.report.violation.ViolationFixtures.driver;
import static ru.x5.practice.fleet.report.violation.ViolationFixtures.trip;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import ru.x5.practice.fleet.report.ReportData;
import ru.x5.practice.fleet.report.Violation;

public final class LicenseExpiredTest {

    @Test
    public void licenseExpiredAcceptsTripsOnTheExpirationDate() {
        var valid = trip("WB-000001", "V-001", "D-001", "08:00", "09:00", 1000, 1100);
        var expired = trip("WB-000002", "V-001", "D-002", "09:00", "10:00", 1100, 1200);
        var drivers = Map.of("D-001", driver("D-001", "C", "2025-01-01"), "D-002", driver("D-002", "C", "2024-12-31"));
        var data = new ReportData(Map.of(), drivers, List.of(valid, expired), Map.of(), List.of(), List.of());

        assertEquals(List.of(Violation.waybill("LICENSE_EXPIRED", expired, null, Map.of("license_valid_until", "2024-12-31"))),
                new LicenseExpired().find(data));
    }
}
