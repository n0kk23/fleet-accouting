package ru.x5.practice.fleet.importing.csv;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.IOException;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import ru.x5.practice.fleet.dataset.validation.FuelNormValidator;
import ru.x5.practice.fleet.importing.error.EmptyImportFileException;
import ru.x5.practice.fleet.importing.error.InvalidImportEncodingException;
import ru.x5.practice.fleet.importing.error.MissingImportColumnsException;

public final class CsvFileTest {

    @Test
    public void mapsReorderedColumnsAndCountsPhysicalLinesAcrossQuotedFields() throws IOException {
        var csv = readFixture("reordered-multiline.csv");

        var first = assertInstanceOf(CsvRow.Parsed.class, csv.next());
        assertEquals(2, first.line());
        assertEquals(Map.of(
                "season", "early, summer\r\n\"warm\"",
                "coefficient", "1.00",
                "fuel_type", "diesel"
        ), first.fields());

        var second = assertInstanceOf(CsvRow.Parsed.class, csv.next());
        assertEquals(5, second.line());
        assertEquals("winter", second.fields().get("season"));
        assertInstanceOf(CsvRow.End.class, csv.next());
    }

    @Test
    public void resumesReadingAfterMalformedRows() throws IOException {
        var csv = readFixture("malformed-rows.csv");

        assertEquals(new CsvRow.Malformed(2), csv.next());
        assertEquals(new CsvRow.Malformed(3), csv.next());
        assertEquals(4, assertInstanceOf(CsvRow.Parsed.class, csv.next()).line());
    }

    @Test
    public void rejectsUnclosedQuoteAtEndOfFile() throws IOException {
        var csv = readFixture("unclosed-quote.csv");

        assertEquals(new CsvRow.Malformed(2), csv.next());
        assertInstanceOf(CsvRow.End.class, csv.next());
    }

    @Test
    public void rejectsInvalidUtf8EvenAfterAValidHeaderAndRow() {
        assertThrows(InvalidImportEncodingException.class, () -> readFixture("invalid-utf8.csv"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"missing-header-column.csv", "duplicate-header-column.csv"})
    public void rejectsMissingOrDuplicateHeaderColumns(String filename) {
        assertThrows(MissingImportColumnsException.class, () -> readFixture(filename));
    }

    @Test
    public void rejectsBomOnlyFileAsEmpty() {
        assertThrows(EmptyImportFileException.class, () -> readFixture("bom-only.csv"));
    }

    private static CsvFile readFixture(String filename) throws IOException {
        try (var input = CsvFileTest.class.getResourceAsStream(filename)) {
            assertNotNull(input, filename);
            var bytes = input.readAllBytes();
            return CsvFile.read(new FuelNormValidator(), bytes);
        }
    }
}
