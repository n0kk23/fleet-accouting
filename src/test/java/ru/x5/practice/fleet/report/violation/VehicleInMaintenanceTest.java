package ru.x5.practice.fleet.report.violation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static ru.x5.practice.fleet.report.violation.ViolationFixtures.trip;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import ru.x5.practice.fleet.report.Maintenance;
import ru.x5.practice.fleet.report.ReportData;
import ru.x5.practice.fleet.report.Violation;

public final class VehicleInMaintenanceTest {

    @Test
    public void vehicleInMaintenanceAllowsDepartureAtRepairEnd() {
        var during = trip("WB-000001", "V-001", "D-001", "09:00", "10:00", 1000, 1100);
        var after = trip("WB-000002", "V-001", "D-001", "10:00", "11:00", 1100, 1200);
        var repair = new Maintenance("M-00001", "V-001", "repair", "2025-01-01T08:00:00", "2025-01-01T10:00:00", 1000);
        var data = new ReportData(Map.of(), Map.of(), List.of(during, after),
                Map.of("V-001", List.of(repair)), List.of(), List.of());

        assertEquals(List.of(Violation.waybill("VEHICLE_IN_MAINTENANCE", during, repair.id(), Map.of(
                "maintenance_type", "repair", "started_at", "2025-01-01T08:00:00", "finished_at", "2025-01-01T10:00:00"
        ))), new VehicleInMaintenance().find(data));
    }
}
