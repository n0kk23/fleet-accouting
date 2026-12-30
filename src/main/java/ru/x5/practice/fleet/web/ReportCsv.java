package ru.x5.practice.fleet.web;

import java.util.List;
import java.util.Map;
import java.util.StringJoiner;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

@Component
public final class ReportCsv {

    private static final TypeReference<Map<String, Object>> ROW = new TypeReference<>() {};

    private final ObjectMapper json;

    public ReportCsv(ObjectMapper json) {
        this.json = json;
    }

    public String write(List<String> columns, List<?> rows) {
        var csv = new StringBuilder(String.join(",", columns)).append("\r\n");
        for (var row : rows) {
            var fields = json.convertValue(row, ROW);
            var line = new StringJoiner(",");
            for (var column : columns) {
                var field = switch (fields.get(column)) {
                    case null -> "";
                    case Map<?, ?> details -> json.writeValueAsString(details);
                    case Object value -> value.toString();
                };
                if (field.contains(",") || field.contains("\"") || field.contains("\n") || field.contains("\r")) {
                    field = "\"" + field.replace("\"", "\"\"") + "\"";
                }
                line.add(field);
            }
            csv.append(line).append("\r\n");
        }

        return csv.toString();
    }
}
