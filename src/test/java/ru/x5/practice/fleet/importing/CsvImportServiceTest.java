package ru.x5.practice.fleet.importing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.io.IOException;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;
import ru.x5.practice.fleet.dataset.validation.FuelNormValidator;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@Transactional
public final class CsvImportServiceTest {

    @Autowired
    private ImportService service;

    @Autowired
    private FuelNormValidator fuelNorms;

    @Autowired
    private JdbcClient jdbc;

    @Test
    public void skipsEquivalentFuelNormAndRejectsChangedValueForSameKey() throws IOException {
        jdbc.sql("CREATE TEMP TABLE fleet_records (LIKE fleet_records INCLUDING ALL) ON COMMIT DROP").update();

        var first = service.load(fuelNorms, readFixture("fuel-norm-initial.csv"));
        assertEquals(new ImportResult(1, 1, 0, 0, List.of()), first);

        var equivalent = service.load(fuelNorms, readFixture("fuel-norm-equivalent.csv"));
        assertEquals(new ImportResult(1, 0, 0, 1, List.of()), equivalent);

        var changed = service.load(fuelNorms, readFixture("fuel-norm-changed.csv"));
        var duplicate = new ImportResult.RowError(2, "fuel_type", "UNIQUE_VIOLATION");
        assertEquals(new ImportResult(1, 0, 1, 0, List.of(duplicate)), changed);

        var stored = jdbc.sql("SELECT payload ->> 'coefficient' FROM fleet_records").query(String.class).single();
        assertEquals("1.1", stored);
    }

    private static byte[] readFixture(String filename) throws IOException {
        try (var input = CsvImportServiceTest.class.getResourceAsStream(filename)) {
            assertNotNull(input, filename);
            return input.readAllBytes();
        }
    }
}
