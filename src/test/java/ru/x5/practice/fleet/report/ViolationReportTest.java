package ru.x5.practice.fleet.report;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import ru.x5.practice.fleet.dataset.DateRange;
import ru.x5.practice.fleet.dataset.validation.VehicleValidator;
import ru.x5.practice.fleet.dataset.validation.WaybillValidator;
import ru.x5.practice.fleet.persistence.FleetDatasets;
import ru.x5.practice.fleet.persistence.FleetRecord;
import ru.x5.practice.fleet.persistence.FleetRepository;
import ru.x5.practice.fleet.report.exception.UnknownViolationTypeException;
import ru.x5.practice.fleet.report.violation.ViolationRule;

public final class ViolationReportTest {

    @Test
    public void selectsNewlyRegisteredRuleAndLoadsOnlyItsDatasets() {
        var datasets = Set.of(WaybillValidator.ID);
        var empty = List.<FleetRecord>of();
        var repository = mock(FleetRepository.class);
        when(repository.readDatasets(datasets)).thenReturn(new FleetDatasets(empty, empty, empty, empty, empty, empty));

        var expected = new Violation(
                "NEW_RULE",
                "2025-01-01T10:00:00",
                "V-001",
                "D-001",
                "waybill",
                "WB-000001",
                null,
                Map.of()
        );
        var selected = mock(ViolationRule.class);
        when(selected.type()).thenReturn(expected.type());
        when(selected.datasets()).thenReturn(datasets);
        when(selected.find(new ReportData(Map.of(), Map.of(), List.of(), Map.of(), empty, empty)))
                .thenReturn(List.of(expected));

        var other = mock(ViolationRule.class);
        when(other.type()).thenReturn("OTHER_RULE");
        when(other.datasets()).thenReturn(Set.of(VehicleValidator.ID));

        try (var context = new AnnotationConfigApplicationContext()) {
            context.registerBean(FleetRepository.class, () -> repository);
            context.registerBean("selectedRule", ViolationRule.class, () -> selected);
            context.registerBean("otherRule", ViolationRule.class, () -> other);
            context.register(ViolationReport.class);
            context.refresh();

            var report = context.getBean(ViolationReport.class);
            assertEquals(List.of(expected), report.find(expected.type(), DateRange.UNBOUNDED));

            verify(repository).readDatasets(datasets);
            verify(other).type();
            verifyNoMoreInteractions(other);
        }
    }

    @Test
    public void filtersDatesInclusivelyAndSortsViolations() {
        var repository = mock(FleetRepository.class);
        var rule = mock(ViolationRule.class);
        var datasets = Set.of(WaybillValidator.ID);
        var empty = List.<FleetRecord>of();
        when(repository.readDatasets(datasets)).thenReturn(new FleetDatasets(empty, empty, empty, empty, empty, empty));
        when(rule.type()).thenReturn("DRIVER_OVERLAP");
        when(rule.datasets()).thenReturn(datasets);
        var first = violation("2025-01-01T00:00:00", "V-002");
        var last = violation("2025-01-31T23:59:59", "V-001");
        var outside = violation("2025-02-01T00:00:00", "V-001");
        when(rule.find(new ReportData(Map.of(), Map.of(), List.of(), Map.of(), empty, empty)))
                .thenReturn(List.of(outside, last, first));
        var report = new ViolationReport(repository, List.of(rule));

        assertEquals(List.of(first, last), report.find(null, new DateRange(
                LocalDate.of(2025, 1, 1), LocalDate.of(2025, 1, 31)
        )));
        assertEquals(List.of(), report.find(null, new DateRange(LocalDate.of(2025, 3, 1), null)));
    }

    @Test
    public void rejectsUnknownViolationTypeBeforeReadingData() {
        var repository = mock(FleetRepository.class);
        var rule = mock(ViolationRule.class);
        when(rule.type()).thenReturn("DRIVER_OVERLAP");
        var report = new ViolationReport(repository, List.of(rule));

        assertThrows(UnknownViolationTypeException.class, () -> report.find("UNKNOWN", DateRange.UNBOUNDED));
        verifyNoInteractions(repository);
    }

    private Violation violation(String occurredAt, String vehicleId) {
        return new Violation("DRIVER_OVERLAP", occurredAt, vehicleId, "D-001", "waybill", "WB-000001", null, Map.of());
    }
}
