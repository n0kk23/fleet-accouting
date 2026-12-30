package ru.x5.practice.fleet.report.violation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static ru.x5.practice.fleet.report.violation.ViolationFixtures.trip;
import static ru.x5.practice.fleet.report.violation.ViolationFixtures.vehicle;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import ru.x5.practice.fleet.catalog.Vehicle;
import ru.x5.practice.fleet.catalog.Waybill;
import ru.x5.practice.fleet.persistence.FleetRecord;
import ru.x5.practice.fleet.report.ReportData;
import ru.x5.practice.fleet.report.exception.FuelNormMissingException;

public final class FuelOverrunTest {

    @Test
    public void fuelOverrunRequiresMoreThanTenPercentAboveNorm() {
        var vehicle = new Vehicle(
                "V-001", "А123ВС77", "Test", "Test", "truck", 2020, "diesel",
                new BigDecimal("10"), 1000, null, 1000, "C", "active"
        );
        var trip = new Waybill(
                "WB-000001", vehicle.vehicleId(), "D-001", "2025-01-01T08:00:00", "2025-01-01T12:00:00",
                1000, 1100, null, 100
        );
        var norm = new FleetRecord("diesel:winter", null, Map.of("coefficient", "1"));
        var fuelAtThreshold = new FleetRecord("F-000001", null, Map.of(
                "vehicle_id", vehicle.vehicleId(), "filled_at", "2025-01-01T12:00:00", "liters", "11.00"
        ));
        var fuelAboveThreshold = new FleetRecord("F-000001", null, Map.of(
                "vehicle_id", vehicle.vehicleId(), "filled_at", "2025-01-01T12:00:00", "liters", "11.01"
        ));
        var rule = new FuelOverrun();

        var atThreshold = new ReportData(
                Map.of(vehicle.vehicleId(), vehicle), Map.of(), List.of(trip), Map.of(), List.of(norm),
                List.of(fuelAtThreshold)
        );
        assertTrue(rule.find(atThreshold).isEmpty());

        var aboveThreshold = new ReportData(
                Map.of(vehicle.vehicleId(), vehicle), Map.of(), List.of(trip), Map.of(), List.of(norm),
                List.of(fuelAboveThreshold)
        );
        var violations = rule.find(aboveThreshold);
        assertEquals(1, violations.size());
        assertEquals(vehicle.vehicleId(), violations.getFirst().subjectId());
    }

    @Test
    public void fuelOverrunRequiresANormForTheTripSeason() {
        var vehicle = vehicle("V-001", "active");
        var trip = trip("WB-000001", "V-001", "D-001", "08:00", "09:00", 1000, 1100);
        var summerNorm = new FleetRecord("diesel:summer", null, Map.of("coefficient", "1"));
        var data = new ReportData(Map.of("V-001", vehicle), Map.of(), List.of(trip), Map.of(), List.of(summerNorm), List.of());

        assertThrows(FuelNormMissingException.class, () -> new FuelOverrun().find(data));
    }
}
