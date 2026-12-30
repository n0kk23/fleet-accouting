package ru.x5.practice.fleet.report;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import ru.x5.practice.fleet.catalog.Driver;
import ru.x5.practice.fleet.catalog.Vehicle;
import ru.x5.practice.fleet.catalog.Waybill;
import ru.x5.practice.fleet.persistence.FleetDatasets;
import ru.x5.practice.fleet.persistence.FleetRecord;

public record ReportData(
        Map<String, Vehicle> vehicles,
        Map<String, Driver> drivers,
        List<Waybill> waybills,
        Map<String, List<Maintenance>> maintenanceByVehicle,
        List<FleetRecord> fuelNorms,
        List<FleetRecord> fuelRecords
) {

    public static ReportData from(FleetDatasets datasets) {
        var vehicles = datasets.vehicles().stream()
                .map(record -> Vehicle.from(record.fields()))
                .collect(Collectors.toUnmodifiableMap(Vehicle::vehicleId, Function.identity()));
        var drivers = datasets.drivers().stream()
                .map(record -> Driver.from(record.fields()))
                .collect(Collectors.toUnmodifiableMap(Driver::driverId, Function.identity()));
        var waybills = datasets.waybills().stream()
                .map(record -> Waybill.from(record.fields()))
                .sorted(Waybill.BY_DEPARTURE)
                .toList();
        var maintenanceByVehicle = datasets.maintenance().stream()
                .map(record -> Maintenance.from(record.fields()))
                .sorted(Maintenance.BY_START)
                .collect(Collectors.groupingBy(
                        Maintenance::vehicleId,
                        Collectors.toUnmodifiableList()
                ));

        return new ReportData(
                vehicles,
                drivers,
                waybills,
                maintenanceByVehicle,
                datasets.fuelNorms(),
                datasets.fuelRecords()
        );
    }
}
