package ru.x5.practice.fleet.importing.csv;

import java.nio.charset.CharacterCodingException;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import ru.x5.practice.fleet.dataset.Dataset;
import ru.x5.practice.fleet.importing.error.EmptyImportFileException;
import ru.x5.practice.fleet.importing.error.InvalidImportEncodingException;
import ru.x5.practice.fleet.importing.error.MissingImportColumnsException;

public final class CsvFile {

    private final CsvReader reader;
    private final Map<String, Integer> columns;
    private final int width;

    private CsvFile(
            CsvReader reader,
            Map<String, Integer> columns,
            int width
    ) {
        this.reader = reader;
        this.columns = columns;
        this.width = width;
    }

    public static CsvFile read(Dataset dataset, byte[] bytes) {
        CsvReader reader;
        try {
            reader = new CsvReader(bytes);
        } catch (CharacterCodingException exception) {
            throw new InvalidImportEncodingException("The CSV must be UTF-8", exception);
        }

        var header = reader.next();
        if (header == null || (!header.malformed()
                && header.fields().size() == 1
                && header.fields().getFirst().isBlank())) {
            throw new EmptyImportFileException("The CSV has no header");
        }

        var indexes = new HashMap<String, Integer>();
        for (var i = 0; i < header.fields().size(); i++) {
            indexes.put(header.fields().get(i).strip(), i);
        }

        if (header.malformed() || indexes.size() != header.fields().size()
                || !indexes.keySet().containsAll(dataset.columns())) {
            throw new MissingImportColumnsException("The CSV header is missing required columns");
        }

        var columns = dataset.columns().stream()
                .collect(
                        Collectors.toUnmodifiableMap(
                                Function.identity(),
                                indexes::get
                        )
                );
        return new CsvFile(reader, columns, header.fields().size());
    }

    public CsvRow next() {
        for (var row = reader.next(); row != null; row = reader.next()) {
            var values = row.fields();
            if (!row.malformed() && values.size() == 1 && values.getFirst().isBlank()) {
                continue;
            }
            if (row.malformed() || values.size() != width) {
                return new CsvRow.Malformed(row.line());
            }
            var fields = columns.entrySet().stream()
                    .collect(Collectors.toUnmodifiableMap(
                            Map.Entry::getKey,
                            column -> values.get(column.getValue()).strip()
                    ));

            return new CsvRow.Parsed(row.line(), fields);
        }

        return new CsvRow.End();
    }
}
