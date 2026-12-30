package ru.x5.practice.fleet.report.violation;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import ru.x5.practice.fleet.catalog.Waybill;
import ru.x5.practice.fleet.report.ReportData;

public final class DriverOverlapTest {

    @Test
    public void driverOverlapExcludesTripsThatOnlyTouchAtAnEndpoint() {
        var first = new Waybill(
                "WB-000001", "V-001", "D-001", "2025-01-01T08:00:00", "2025-01-01T10:00:00",
                1000, 1100, null, 100
        );
        var overlapping = new Waybill(
                "WB-000002", "V-002", "D-001", "2025-01-01T09:00:00", "2025-01-01T10:00:00",
                2000, 2050, null, 50
        );
        var adjacent = new Waybill(
                "WB-000003", "V-003", "D-001", "2025-01-01T10:00:00", "2025-01-01T11:00:00",
                3000, 3050, null, 50
        );
        var data = new ReportData(
                Map.of(), Map.of(), List.of(first, overlapping, adjacent), Map.of(), List.of(), List.of()
        );

        var violations = new DriverOverlap().find(data);

        assertEquals(1, violations.size());
        assertEquals(overlapping.waybillId(), violations.getFirst().subjectId());
        assertEquals(first.waybillId(), violations.getFirst().relatedId());
    }
}
