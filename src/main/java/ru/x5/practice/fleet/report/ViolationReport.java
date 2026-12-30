package ru.x5.practice.fleet.report;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import ru.x5.practice.fleet.dataset.DateRange;
import ru.x5.practice.fleet.persistence.FleetRepository;
import ru.x5.practice.fleet.report.exception.UnknownViolationTypeException;
import ru.x5.practice.fleet.report.violation.ViolationRule;

@Service
public final class ViolationReport {

    private final FleetRepository repository;
    private final Map<String, ViolationRule> rules;

    public ViolationReport(FleetRepository repository, List<ViolationRule> rules) {
        this.repository = repository;
        this.rules = rules.stream()
                .collect(
                        Collectors.toUnmodifiableMap(
                                ViolationRule::type,
                                Function.identity()
                        )
                );
    }

    public List<Violation> find(@Nullable String type, DateRange dates) {
        var selected = type == null ? rules.values() : List.of(rule(type));
        var datasets = selected.stream()
                .flatMap(rule -> rule.datasets().stream())
                .collect(Collectors.toSet());
        var data = ReportData.from(repository.readDatasets(datasets));

        return selected.stream()
                .flatMap(rule -> rule.find(data).stream())
                .filter(row -> dates.contains(row.occurredAt()))
                .sorted(Violation.REPORT_ORDER)
                .toList();
    }

    private ViolationRule rule(String type) {
        var rule = rules.get(type);
        if (rule == null) {
            throw new UnknownViolationTypeException("Invalid parameter: type");
        }

        return rule;
    }
}
