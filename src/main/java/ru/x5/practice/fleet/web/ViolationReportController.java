package ru.x5.practice.fleet.web;

import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import ru.x5.practice.fleet.report.ViolationReport;
import ru.x5.practice.fleet.web.dto.ViolationReportResponse;

@RestController
public final class ViolationReportController {

    private final ViolationReport report;

    public ViolationReportController(ViolationReport report) {
        this.report = report;
    }

    @GetMapping("/reports/violations")
    public ViolationReportResponse violations(@RequestParam Map<String, String> parameters) {
        var type = parameters.get("type");
        var dates = new QueryParameters(parameters).dates();

        return new ViolationReportResponse(report.find(type, dates));
    }
}
