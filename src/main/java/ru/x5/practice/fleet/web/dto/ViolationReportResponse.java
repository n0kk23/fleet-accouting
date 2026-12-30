package ru.x5.practice.fleet.web.dto;

import java.util.List;
import ru.x5.practice.fleet.report.Violation;

public record ViolationReportResponse(List<Violation> rows) {}
