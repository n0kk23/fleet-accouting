package ru.x5.practice.fleet.report.violation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static ru.x5.practice.fleet.report.violation.ViolationFixtures.trip;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import ru.x5.practice.fleet.report.ReportData;
import ru.x5.practice.fleet.report.Violation;

public final class VehicleOverlapTest {

    @Test
    public void vehicleOverlapOnlyMatchesTripsForTheSameVehicle() {
        var first = trip("WB-000001", "V-001", "D-001", "08:00", "10:00", 1000, 1100);
        var otherVehicle = trip("WB-000002", "V-002", "D-001", "08:30", "10:00", 2000, 2100);
        var overlapping = trip("WB-000003", "V-001", "D-002", "09:00", "11:00", 1100, 1200);
        var data = new ReportData(Map.of(), Map.of(), List.of(first, otherVehicle, overlapping), Map.of(), List.of(), List.of());

        assertEquals(List.of(Violation.waybill("VEHICLE_OVERLAP", overlapping, first.waybillId(), Map.of(
                "related_departure_at", first.departureAt(), "related_return_at", first.returnAt()
        ))), new VehicleOverlap().find(data));
    }
}
