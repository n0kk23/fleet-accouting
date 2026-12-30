package ru.x5.practice.fleet.report;

import java.time.YearMonth;
import ru.x5.practice.fleet.utils.ValueParser;

public record VehicleMonth(String vehicleId, YearMonth month) {

    public VehicleMonth(String vehicleId, String timestamp) {
        this(vehicleId, ValueParser.yearMonth(timestamp.substring(0, 7)));
    }
}
