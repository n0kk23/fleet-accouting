package ru.x5.practice.fleet.report;

import java.math.RoundingMode;
import java.time.YearMonth;
import java.util.Comparator;
import java.util.List;
import org.springframework.stereotype.Service;
import ru.x5.practice.fleet.catalog.Vehicle;
import ru.x5.practice.fleet.persistence.FleetRepository;

@Service
public final class FuelReport {

    private final FleetRepository repository;

    public FuelReport(FleetRepository repository) {
        this.repository = repository;
    }

    public List<FuelRow> find(YearMonth month) {
        var data = ReportData.from(repository.readDatasets(FuelConsumption.DATASETS));

        return FuelConsumption.summarize(data, month).entrySet().stream()
                .map(entry -> row(data.vehicles().get(entry.getKey().vehicleId()), entry.getValue()))
                .sorted(Comparator.comparing(FuelRow::vehicleId))
                .toList();
    }

    private FuelRow row(Vehicle vehicle, FuelConsumption fuel) {
        var norm = fuel.normLiters();
        var actual = fuel.actualLiters();
        var deviation = actual.subtract(norm);
        var deviationPct = norm.signum() == 0
                ? null
                : deviation.movePointRight(2).divide(norm, 1, RoundingMode.HALF_UP);

        return new FuelRow(
                vehicle.vehicleId(),
                vehicle.plate(),
                vehicle.fuelType(),
                fuel.mileageKm(),
                norm.setScale(2, RoundingMode.HALF_UP),
                actual.setScale(2, RoundingMode.HALF_UP),
                deviation.setScale(2, RoundingMode.HALF_UP),
                deviationPct,
                actual.compareTo(norm.multiply(FuelConsumption.OVERRUN_FACTOR)) > 0
        );
    }
}
