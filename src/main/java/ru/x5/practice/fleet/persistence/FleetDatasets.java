package ru.x5.practice.fleet.persistence;

import java.util.List;

public record FleetDatasets(
        List<FleetRecord> vehicles,
        List<FleetRecord> drivers,
        List<FleetRecord> waybills,
        List<FleetRecord> maintenance,
        List<FleetRecord> fuelNorms,
        List<FleetRecord> fuelRecords
) {}
