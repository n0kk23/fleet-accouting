package ru.x5.practice.fleet.report.violation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static ru.x5.practice.fleet.report.violation.ViolationFixtures.trip;
import static ru.x5.practice.fleet.report.violation.ViolationFixtures.vehicle;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import ru.x5.practice.fleet.report.ReportData;
import ru.x5.practice.fleet.report.Violation;

public final class MaintenanceOverdueTest {

    @Test
    public void maintenanceOverdueReportsTheFirstTripBeyondTheInterval() {
        var atLimit = trip("WB-000001", "V-001", "D-001", "08:00", "09:00", 1000, 2000);
        var overdue = trip("WB-000002", "V-001", "D-001", "09:00", "10:00", 2000, 2010);
        var later = trip("WB-000003", "V-001", "D-001", "10:00", "11:00", 2010, 2020);
        var data = new ReportData(Map.of("V-001", vehicle("V-001", "active")), Map.of(),
                List.of(atLimit, overdue, later), Map.of(), List.of(), List.of());

        assertEquals(List.of(Violation.waybill("MAINTENANCE_OVERDUE", overdue, null, Map.of(
                "service_odometer", 1000, "odometer_end", 2010, "km_since_service", 1010, "service_interval_km", 1000
        ))), new MaintenanceOverdue().find(data));
    }
}
