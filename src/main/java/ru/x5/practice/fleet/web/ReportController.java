package ru.x5.practice.fleet.web;

import java.nio.charset.StandardCharsets;
import java.time.YearMonth;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import ru.x5.practice.fleet.report.DriverReport;
import ru.x5.practice.fleet.report.FuelReport;
import ru.x5.practice.fleet.report.MaintenanceDueReport;
import ru.x5.practice.fleet.report.UtilizationReport;
import ru.x5.practice.fleet.report.ViolationReport;
import ru.x5.practice.fleet.web.dto.ReportResponse;
import ru.x5.practice.fleet.web.error.InvalidParameterException;

@RestController
@RequestMapping("/reports")
public final class ReportController {

    private static final MediaType CSV = new MediaType("text", "csv", StandardCharsets.UTF_8);

    private static final List<String> FUEL_COLUMNS = List.of(
            "vehicle_id", "plate", "fuel_type", "mileage_km", "norm_liters",
            "actual_liters", "deviation_liters", "deviation_pct", "overrun"
    );
    private static final List<String> MAINTENANCE_COLUMNS = List.of(
            "vehicle_id", "plate", "current_odometer_km", "service_odometer_km", "last_service_at",
            "service_interval_km", "km_since_service", "km_remaining", "status"
    );
    private static final List<String> UTILIZATION_COLUMNS = List.of(
            "vehicle_id", "plate", "type", "days_in_month", "days_on_line",
            "days_in_maintenance", "days_idle", "utilization"
    );
    private static final List<String> DRIVER_COLUMNS = List.of(
            "driver_id", "full_name", "trips", "mileage_km", "violations"
    );
    private static final List<String> VIOLATION_COLUMNS = List.of(
            "type", "occurred_at", "vehicle_id", "driver_id", "subject_type", "subject_id", "related_id", "details"
    );

    private final FuelReport fuel;
    private final MaintenanceDueReport maintenanceDue;
    private final UtilizationReport utilization;
    private final DriverReport drivers;
    private final ViolationReport violations;
    private final ReportCsv csv;

    public ReportController(
            FuelReport fuel,
            MaintenanceDueReport maintenanceDue,
            UtilizationReport utilization,
            DriverReport drivers,
            ViolationReport violations,
            ReportCsv csv
    ) {
        this.fuel = fuel;
        this.maintenanceDue = maintenanceDue;
        this.utilization = utilization;
        this.drivers = drivers;
        this.violations = violations;
        this.csv = csv;
    }

    @GetMapping(value = "/fuel", params = "format!=csv")
    public ReportResponse fuel(@RequestParam Map<String, String> parameters) {
        var month = new QueryParameters(parameters).month();
        requireJsonFormat(parameters);
        return new ReportResponse("fuel", monthParams(month), fuel.find(month));
    }

    @GetMapping(value = "/fuel", params = "format=csv")
    public ResponseEntity<String> fuelCsv(@RequestParam Map<String, String> parameters) {
        var month = new QueryParameters(parameters).month();
        return ResponseEntity.ok().contentType(CSV).body(csv.write(FUEL_COLUMNS, fuel.find(month)));
    }

    @GetMapping(value = "/maintenance-due", params = "format!=csv")
    public ReportResponse maintenanceDue(@RequestParam Map<String, String> parameters) {
        var asOf = new QueryParameters(parameters).requiredDate("as_of");
        requireJsonFormat(parameters);
        return new ReportResponse("maintenance-due", Map.of("as_of", asOf.toString()), maintenanceDue.find(asOf));
    }

    @GetMapping(value = "/maintenance-due", params = "format=csv")
    public ResponseEntity<String> maintenanceDueCsv(@RequestParam Map<String, String> parameters) {
        var asOf = new QueryParameters(parameters).requiredDate("as_of");
        return ResponseEntity.ok().contentType(CSV).body(csv.write(MAINTENANCE_COLUMNS, maintenanceDue.find(asOf)));
    }

    @GetMapping(value = "/utilization", params = "format!=csv")
    public ReportResponse utilization(@RequestParam Map<String, String> parameters) {
        var month = new QueryParameters(parameters).month();
        requireJsonFormat(parameters);
        return new ReportResponse("utilization", monthParams(month), utilization.find(month));
    }

    @GetMapping(value = "/utilization", params = "format=csv")
    public ResponseEntity<String> utilizationCsv(@RequestParam Map<String, String> parameters) {
        var month = new QueryParameters(parameters).month();
        return ResponseEntity.ok().contentType(CSV).body(csv.write(UTILIZATION_COLUMNS, utilization.find(month)));
    }

    @GetMapping(value = "/drivers", params = "format!=csv")
    public ReportResponse drivers(@RequestParam Map<String, String> parameters) {
        var month = new QueryParameters(parameters).month();
        requireJsonFormat(parameters);
        return new ReportResponse("drivers", monthParams(month), drivers.find(month));
    }

    @GetMapping(value = "/drivers", params = "format=csv")
    public ResponseEntity<String> driversCsv(@RequestParam Map<String, String> parameters) {
        var month = new QueryParameters(parameters).month();
        return ResponseEntity.ok().contentType(CSV).body(csv.write(DRIVER_COLUMNS, drivers.find(month)));
    }

    @GetMapping(value = "/violations", params = "format!=csv")
    public ReportResponse violations(@RequestParam Map<String, String> parameters) {
        var type = parameters.get("type");
        var dates = new QueryParameters(parameters).dates();
        requireJsonFormat(parameters);
        var params = new HashMap<String, String>();
        for (var name : List.of("type", "from", "to")) {
            if (parameters.containsKey(name)) {
                params.put(name, parameters.get(name));
            }
        }

        return new ReportResponse("violations", params, violations.find(type, dates));
    }

    @GetMapping(value = "/violations", params = "format=csv")
    public ResponseEntity<String> violationsCsv(@RequestParam Map<String, String> parameters) {
        var type = parameters.get("type");
        var dates = new QueryParameters(parameters).dates();
        return ResponseEntity.ok().contentType(CSV).body(csv.write(VIOLATION_COLUMNS, violations.find(type, dates)));
    }

    private Map<String, Integer> monthParams(YearMonth month) {
        return Map.of("year", month.getYear(), "month", month.getMonthValue());
    }

    private void requireJsonFormat(Map<String, String> parameters) {
        if (!parameters.getOrDefault("format", "json").equals("json")) {
            throw new InvalidParameterException("Invalid parameter: format");
        }
    }
}
