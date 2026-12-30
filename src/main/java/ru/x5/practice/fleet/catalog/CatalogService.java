package ru.x5.practice.fleet.catalog;

import java.util.Map;
import org.springframework.stereotype.Service;
import ru.x5.practice.fleet.dataset.DateRange;
import ru.x5.practice.fleet.dataset.validation.DriverValidator;
import ru.x5.practice.fleet.dataset.validation.VehicleValidator;
import ru.x5.practice.fleet.dataset.validation.WaybillValidator;
import ru.x5.practice.fleet.persistence.FleetRepository;
import ru.x5.practice.fleet.persistence.Page;

@Service
public final class CatalogService {

    private final FleetRepository repository;

    public CatalogService(FleetRepository repository) {
        this.repository = repository;
    }

    public Page<Vehicle> vehicles(Map<String, String> filters, int limit, long offset) {
        return repository.page(
                VehicleValidator.ID,
                filters,
                DateRange.UNBOUNDED,
                limit,
                offset,
                Vehicle::from
        );
    }

    public Page<Driver> drivers(Map<String, String> filters, int limit, long offset) {
        return repository.page(
                DriverValidator.ID,
                filters,
                DateRange.UNBOUNDED,
                limit,
                offset,
                Driver::from
        );
    }

    public Page<Waybill> waybills(Map<String, String> filters, DateRange dates, int limit, long offset) {
        return repository.page(
                WaybillValidator.ID,
                filters,
                dates,
                limit,
                offset,
                Waybill::from
        );
    }

    public Vehicle vehicle(String id) {
        return Vehicle.from(fields(VehicleValidator.ID, id));
    }

    public Driver driver(String id) {
        return Driver.from(fields(DriverValidator.ID, id));
    }

    public Waybill waybill(String id) {
        return Waybill.from(fields(WaybillValidator.ID, id));
    }

    private Map<String, String> fields(String dataset, String id) {
        var record = repository.find(dataset, id);
        if (record == null) {
            throw new CatalogRecordNotFoundException("Record not found in " + dataset + ": " + id);
        }

        return record.fields();
    }
}
