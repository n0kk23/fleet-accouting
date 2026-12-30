package ru.x5.practice.fleet.web;

import java.util.HashMap;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import ru.x5.practice.fleet.catalog.CatalogService;
import ru.x5.practice.fleet.catalog.Driver;
import ru.x5.practice.fleet.catalog.Vehicle;
import ru.x5.practice.fleet.catalog.Waybill;
import ru.x5.practice.fleet.dataset.validation.DriverValidator;
import ru.x5.practice.fleet.dataset.validation.VehicleValidator;
import ru.x5.practice.fleet.persistence.Page;

@RestController
public final class CatalogController {

    private final CatalogService service;

    public CatalogController(CatalogService service) {
        this.service = service;
    }

    @GetMapping("/vehicles")
    public Page<Vehicle> vehicles(@RequestParam Map<String, String> parameters) {
        var query = new QueryParameters(parameters);
        var filters = new HashMap<String, String>();

        query.filter(filters, "status", VehicleValidator.STATUSES::contains);
        query.filter(filters, "type", VehicleValidator.TYPES::contains);
        query.filter(filters, "fuel_type", VehicleValidator.FUEL_TYPES::contains);

        return service.vehicles(filters, query.limit(), query.number("offset", 0));
    }

    @GetMapping("/drivers")
    public Page<Driver> drivers(@RequestParam Map<String, String> parameters) {
        var query = new QueryParameters(parameters);
        var filters = new HashMap<String, String>();

        query.filter(filters, "status", DriverValidator.STATUSES::contains);

        return service.drivers(filters, query.limit(), query.number("offset", 0));
    }

    @GetMapping("/waybills")
    public Page<Waybill> waybills(@RequestParam Map<String, String> parameters) {
        var query = new QueryParameters(parameters);
        var filters = new HashMap<String, String>();

        query.filter(filters, "vehicle_id", VehicleValidator.VEHICLE_ID_PATTERN.asMatchPredicate());
        query.filter(filters, "driver_id", DriverValidator.DRIVER_ID_PATTERN.asMatchPredicate());

        return service.waybills(filters, query.dates(), query.limit(), query.number("offset", 0));
    }

    @GetMapping("/vehicles/{id}")
    public Vehicle vehicle(@PathVariable("id") String id) {
        return service.vehicle(id);
    }

    @GetMapping("/drivers/{id}")
    public Driver driver(@PathVariable("id") String id) {
        return service.driver(id);
    }

    @GetMapping("/waybills/{id}")
    public Waybill waybill(@PathVariable("id") String id) {
        return service.waybill(id);
    }
}
