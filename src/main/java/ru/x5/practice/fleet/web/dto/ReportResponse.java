package ru.x5.practice.fleet.web.dto;

import java.util.List;
import java.util.Map;

public record ReportResponse(String report, Map<String, ?> params, List<?> rows) {}
