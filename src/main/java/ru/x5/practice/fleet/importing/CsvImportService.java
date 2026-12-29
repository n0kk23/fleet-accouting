package ru.x5.practice.fleet.importing;

import static ru.x5.practice.fleet.dataset.validation.FieldValidation.require;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import ru.x5.practice.fleet.dataset.Dataset;
import ru.x5.practice.fleet.dataset.error.RowValidationException;
import ru.x5.practice.fleet.importing.ImportResult.RowError;
import ru.x5.practice.fleet.importing.csv.CsvFile;
import ru.x5.practice.fleet.importing.csv.CsvRow;
import ru.x5.practice.fleet.persistence.FleetRecord;
import ru.x5.practice.fleet.persistence.FleetRepository;

@Service
public class CsvImportService implements ImportService {

    private static final int BATCH_SIZE = 500;

    private final FleetRepository repository;
    private final TransactionTemplate transactions;

    public CsvImportService(FleetRepository repository, TransactionTemplate transactions) {
        this.repository = repository;
        this.transactions = transactions;
    }

    @Override
    public ImportResult load(Dataset dataset, byte[] bytes) {
        var csv = CsvFile.read(dataset, bytes);
        return Objects.requireNonNull(transactions.execute(status -> importRows(dataset, csv)));
    }

    private ImportResult importRows(Dataset dataset, CsvFile csv) {
        repository.lockImport(dataset);

        var errors = new ArrayList<RowError>();
        var batch = new ArrayList<PendingRecord>(BATCH_SIZE);
        var references = new CachedRecordLookup(repository);
        var total = 0;
        var accepted = 0;

        while (true) {
            switch (csv.next()) {
                case CsvRow.End ignored -> {
                    if (!batch.isEmpty()) {
                        accepted += save(dataset, batch, errors);
                    }

                    var sortedErrors = errors.stream()
                            .sorted(Comparator.comparingInt(RowError::row))
                            .toList();
                    var rejected = sortedErrors.size();
                    var skipped = total - accepted - rejected;

                    return new ImportResult(total, accepted, rejected, skipped, sortedErrors);
                }

                case CsvRow.Malformed row ->
                        errors.add(new RowError(row.line(), null, "PARSE_ERROR"));

                case CsvRow.Parsed row -> {
                    var fields = row.fields();
                    Map<String, String> normalizedFields;
                    try {
                        requireFields(dataset, fields);
                        normalizedFields = dataset.validate(fields, references);
                    } catch (RowValidationException invalid) {
                        errors.add(new RowError(row.line(), invalid.field(), invalid.code()));
                        break;
                    }

                    var key = dataset.recordKey(normalizedFields);
                    var uniqueField = dataset.uniqueField();
                    var uniqueValue = uniqueField == null ? null : normalizedFields.getOrDefault(uniqueField, "");
                    var record = new FleetRecord(key, uniqueValue, normalizedFields);
                    batch.add(new PendingRecord(row.line(), record));

                    if (batch.size() == BATCH_SIZE) {
                        accepted += save(dataset, batch, errors);
                        batch.clear();
                    }
                }

            }
            total++;
        }
    }

    private static void requireFields(Dataset dataset, Map<String, String> fields) {
        var optionalFields = dataset.optionalFields();
        for (var field : dataset.columns()) {
            var value = fields.getOrDefault(field, "");
            require(value.indexOf('\0') < 0, field, "INVALID_FORMAT");
            require(
                    !value.isEmpty() || optionalFields.contains(field),
                    field,
                    "REQUIRED_FIELD_MISSING"
            );
        }
    }

    private int save(
            Dataset dataset,
            List<PendingRecord> batch,
            List<RowError> errors
    ) {
        var keys = batch.stream()
                .map(row -> row.record().key())
                .distinct()
                .toList();
        var uniqueValues = batch.stream()
                .map(row -> row.record().uniqueValue())
                .filter(Objects::nonNull)
                .distinct()
                .toList();

        var payloads = new HashMap<String, Map<String, String>>();
        var occupiedValues = new HashSet<String>();
        for (var row : repository.findExisting(dataset, keys, uniqueValues)) {
            payloads.put(row.key(), row.fields());
            if (row.uniqueValue() != null) {
                occupiedValues.add(row.uniqueValue());
            }
        }

        var inserts = new ArrayList<FleetRecord>(batch.size());
        for (var pending : batch) {
            var row = pending.record();
            var existing = payloads.get(row.key());

            if (existing != null) {
                if (!existing.equals(row.fields())) {
                    errors.add(
                            new RowError(
                                    pending.line(),
                                    dataset.keyField(),
                                    "UNIQUE_VIOLATION"
                            )
                    );
                }
                continue;
            }

            if (row.uniqueValue() != null && !occupiedValues.add(row.uniqueValue())) {
                errors.add(
                        new RowError(
                                pending.line(),
                                dataset.uniqueField(),
                                "UNIQUE_VIOLATION"
                        )
                );
                continue;
            }

            payloads.put(row.key(), row.fields());
            inserts.add(row);
        }

        if (!inserts.isEmpty()) {
            repository.insertAll(dataset, inserts);
        }
        return inserts.size();
    }

    private record PendingRecord(int line, FleetRecord record) {}
}
