package ru.x5.practice.fleet.importing.csv;

import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import org.jspecify.annotations.Nullable;

public final class CsvReader {

    private static final String UTF8_BOM = "\uFEFF";

    private static final CsvReaderState START = new CsvReaderState.Start();
    private static final CsvReaderState UNQUOTED = new CsvReaderState.Unquoted();
    private static final CsvReaderState QUOTED = new CsvReaderState.Quoted();
    private static final CsvReaderState CLOSED = new CsvReaderState.Closed();

    private final String input;
    private int position;
    private int line = 1;

    public CsvReader(byte[] bytes) throws CharacterCodingException {
        input = StandardCharsets.UTF_8.newDecoder()
                .decode(ByteBuffer.wrap(bytes))
                .toString();

        position = input.startsWith(UTF8_BOM) ? UTF8_BOM.length() : 0;
    }

    public @Nullable RawCsvRow next() {
        if (position == input.length()) {
            return null;
        }

        var startLine = line;
        var fields = new ArrayList<String>();
        var field = new StringBuilder();
        var state = START;
        var malformed = false;

        while (position < input.length()) {
            var current = input.charAt(position++);

            if (current == '\r' || current == '\n') {
                var crlf = current == '\r'
                        && position < input.length()
                        && input.charAt(position) == '\n';
                if (crlf) {
                    position++;
                }
                line++;
                if (!(state instanceof CsvReaderState.Quoted)) {
                    break;
                }
                field.append(current);
                if (crlf) {
                    field.append('\n');
                }
            } else if (current == '"') {
                switch (state) {
                    case CsvReaderState.Start ignored -> state = QUOTED;
                    case CsvReaderState.Quoted ignored -> {
                        if (position < input.length() && input.charAt(position) == '"') {
                            position++;
                            field.append('"');
                        } else {
                            state = CLOSED;
                        }
                    }
                    case CsvReaderState.Unquoted ignored -> malformed = true;
                    case CsvReaderState.Closed ignored -> malformed = true;
                }
            } else if (current == ',' && !(state instanceof CsvReaderState.Quoted)) {
                fields.add(field.toString());
                field.setLength(0);
                state = START;
            } else {
                if (state instanceof CsvReaderState.Closed) {
                    malformed = true;
                }
                if (!(state instanceof CsvReaderState.Quoted)) {
                    state = UNQUOTED;
                }
                field.append(current);
            }
        }

        fields.add(field.toString());
        var malformedRow = malformed || state instanceof CsvReaderState.Quoted;
        return new RawCsvRow(startLine, fields, malformedRow);
    }
}
