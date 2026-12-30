package ru.x5.practice.fleet.report.violation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static ru.x5.practice.fleet.report.violation.ViolationFixtures.trip;
import static ru.x5.practice.fleet.report.violation.ViolationFixtures.vehicle;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import ru.x5.practice.fleet.report.ReportData;
import ru.x5.practice.fleet.report.Violation;

public final class VehicleDecommissionedTest {

    @Test
    public void vehicleDecommissionedOnlyReportsTripsByDecommissionedVehicles() {
        var active = trip("WB-000001", "V-001", "D-001", "08:00", "09:00", 1000, 1100);
        var decommissioned = trip("WB-000002", "V-002", "D-001", "09:00", "10:00", 1000, 1100);
        var vehicles = Map.of("V-001", vehicle("V-001", "active"), "V-002", vehicle("V-002", "decommissioned"));
        var data = new ReportData(vehicles, Map.of(), List.of(active, decommissioned), Map.of(), List.of(), List.of());

        assertEquals(List.of(Violation.waybill("VEHICLE_DECOMMISSIONED", decommissioned, null, Map.of())),
                new VehicleDecommissioned().find(data));
    }
}
