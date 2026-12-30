package ru.x5.practice.fleet.report;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.time.YearMonth;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import ru.x5.practice.fleet.catalog.Waybill;
import ru.x5.practice.fleet.dataset.DateRange;
import ru.x5.practice.fleet.persistence.FleetRepository;
import ru.x5.practice.fleet.report.violation.DriverOverlap;
import ru.x5.practice.fleet.report.violation.LicenseCategoryMismatch;
import ru.x5.practice.fleet.report.violation.LicenseExpired;
import ru.x5.practice.fleet.report.violation.ViolationRule;

@Service
public final class DriverReport {

    public record Row(
            @JsonProperty("driver_id") String driverId,
            @JsonProperty("full_name") String fullName,
            int trips,
            @JsonProperty("mileage_km") long mileageKm,
            long violations
    ) {}

    private final FleetRepository repository;
    private final List<ViolationRule> rules;

    public DriverReport(
            FleetRepository repository,
            DriverOverlap driverOverlap,
            LicenseCategoryMismatch licenseCategoryMismatch,
            LicenseExpired licenseExpired
    ) {
        this.repository = repository;
        rules = List.of(driverOverlap, licenseCategoryMismatch, licenseExpired);
    }

    public List<Row> find(YearMonth month) {
        var datasets = rules.stream().flatMap(rule -> rule.datasets().stream()).collect(Collectors.toSet());
        var data = ReportData.from(repository.readDatasets(datasets));
        var dates = new DateRange(month.atDay(1), month.atEndOfMonth());
        var tripsByDriver = data.waybills().stream()
                .filter(trip -> dates.contains(trip.departureAt()))
                .collect(Collectors.groupingBy(Waybill::driverId));
        var violationsByTrip = rules.stream()
                .flatMap(rule -> rule.find(data).stream())
                .filter(violation -> violation.subjectType().equals("waybill"))
                .collect(Collectors.groupingBy(Violation::subjectId, Collectors.counting()));

        return tripsByDriver.entrySet().stream()
                .map(entry -> {
                    var driver = data.drivers().get(entry.getKey());
                    var trips = entry.getValue();
                    return new Row(
                            driver.driverId(),
                            driver.fullName(),
                            trips.size(),
                            trips.stream().mapToLong(Waybill::mileageKm).sum(),
                            trips.stream().mapToLong(trip -> violationsByTrip.getOrDefault(trip.waybillId(), 0L)).sum()
                    );
                })
                .sorted(Comparator.comparing(Row::driverId))
                .toList();
    }
}
