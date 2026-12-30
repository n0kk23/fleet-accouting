package ru.x5.practice.fleet.report.violation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static ru.x5.practice.fleet.report.violation.ViolationFixtures.driver;
import static ru.x5.practice.fleet.report.violation.ViolationFixtures.trip;
import static ru.x5.practice.fleet.report.violation.ViolationFixtures.vehicle;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import ru.x5.practice.fleet.report.ReportData;
import ru.x5.practice.fleet.report.Violation;

public final class LicenseCategoryMismatchTest {

    @Test
    public void licenseCategoryMismatchRequiresTheVehicleCategory() {
        var licensed = trip("WB-000001", "V-001", "D-001", "08:00", "09:00", 1000, 1100);
        var unlicensed = trip("WB-000002", "V-001", "D-002", "09:00", "10:00", 1100, 1200);
        var drivers = Map.of("D-001", driver("D-001", "C", "2025-01-02"), "D-002", driver("D-002", "B", "2025-01-02"));
        var data = new ReportData(Map.of("V-001", vehicle("V-001", "active")), drivers,
                List.of(licensed, unlicensed), Map.of(), List.of(), List.of());

        assertEquals(List.of(Violation.waybill("LICENSE_CATEGORY_MISMATCH", unlicensed, null, Map.of(
                "required", "C", "driver_categories", List.of("B")
        ))), new LicenseCategoryMismatch().find(data));
    }
}
