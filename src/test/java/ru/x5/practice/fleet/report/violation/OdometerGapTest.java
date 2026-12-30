package ru.x5.practice.fleet.report.violation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static ru.x5.practice.fleet.report.violation.ViolationFixtures.trip;
import static ru.x5.practice.fleet.report.violation.ViolationFixtures.vehicle;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import ru.x5.practice.fleet.report.ReportData;
import ru.x5.practice.fleet.report.Violation;

public final class OdometerGapTest {

    @Test
    public void odometerGapAllowsFiveKilometersAndReportsSix() {
        var first = trip("WB-000001", "V-001", "D-001", "08:00", "09:00", 1005, 1100);
        var second = trip("WB-000002", "V-001", "D-001", "09:00", "10:00", 1106, 1200);
        var data = new ReportData(
                Map.of("V-001", vehicle("V-001", "active")), Map.of(), List.of(first, second), Map.of(), List.of(), List.of()
        );

        assertEquals(List.of(Violation.waybill("ODOMETER_GAP", second, first.waybillId(), Map.of(
                "expected", 1100, "actual", 1106, "delta", 6
        ))), new OdometerGap().find(data));
    }
}
