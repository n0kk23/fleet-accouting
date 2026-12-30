package ru.x5.practice.fleet.report.violation;

import java.util.List;
import java.util.Set;
import ru.x5.practice.fleet.report.ReportData;
import ru.x5.practice.fleet.report.Violation;

public interface ViolationRule {

    String type();

    Set<String> datasets();

    List<Violation> find(ReportData data);
}
