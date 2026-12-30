package ru.x5.practice.fleet.report.violation;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Component;
import ru.x5.practice.fleet.dataset.validation.DriverValidator;
import ru.x5.practice.fleet.dataset.validation.WaybillValidator;
import ru.x5.practice.fleet.report.ReportData;
import ru.x5.practice.fleet.report.Violation;

@Component
public final class LicenseExpired implements ViolationRule {

    @Override
    public String type() {
        return "LICENSE_EXPIRED";
    }

    @Override
    public Set<String> datasets() {
        return Set.of(DriverValidator.ID, WaybillValidator.ID);
    }

    @Override
    public List<Violation> find(ReportData data) {
        var rows = new ArrayList<Violation>();

        for (var trip : data.waybills()) {
            var driver = data.drivers().get(trip.driverId());
            var departureDate = trip.departureAt().substring(0, 10);

            if (driver.licenseValidUntil().compareTo(departureDate) < 0) {
                var details = Map.<String, Object>of("license_valid_until", driver.licenseValidUntil());
                rows.add(Violation.waybill(type(), trip, null, details));
            }
        }

        return rows;
    }
}
