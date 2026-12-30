package ru.x5.practice.fleet.persistence;

import static org.jooq.Records.mapping;
import static org.jooq.impl.DSL.count;
import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.function;
import static org.jooq.impl.DSL.jsonbGetAttributeAsText;
import static org.jooq.impl.DSL.left;
import static org.jooq.impl.DSL.name;
import static org.jooq.impl.DSL.param;
import static org.jooq.impl.DSL.table;
import static org.jooq.impl.DSL.val;
import static org.jooq.impl.SQLDataType.INTEGER;
import static org.jooq.impl.SQLDataType.OTHER;
import static org.jooq.impl.SQLDataType.VARCHAR;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.JSONB;
import org.jooq.Record;
import org.jooq.Table;
import org.jooq.impl.SQLDataType;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import ru.x5.practice.fleet.dataset.Dataset;
import ru.x5.practice.fleet.dataset.DatasetRegistry;
import ru.x5.practice.fleet.dataset.DateRange;
import ru.x5.practice.fleet.dataset.validation.DriverValidator;
import ru.x5.practice.fleet.dataset.validation.FuelNormValidator;
import ru.x5.practice.fleet.dataset.validation.FuelRecordValidator;
import ru.x5.practice.fleet.dataset.validation.MaintenanceValidator;
import ru.x5.practice.fleet.dataset.validation.VehicleValidator;
import ru.x5.practice.fleet.dataset.validation.WaybillValidator;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

@Repository
public class JooqFleetRepository implements FleetRepository {

    private static final TypeReference<Map<String, String>> FIELD_MAP = new TypeReference<>() {};
    private static final int ISO_DATE_LENGTH = 10;
    private static final String IMPORT_LOCK_PREFIX = "fleet-import:";

    private static final Table<Record> FLEET_RECORDS = table(name("fleet_records"));
    private static final Field<String> DATASET = field(name("dataset"), VARCHAR);
    private static final Field<String> RECORD_KEY = field(name("record_key"), VARCHAR);
    private static final Field<String> UNIQUE_VALUE = field(name("unique_value"), VARCHAR);
    private static final Field<JSONB> PAYLOAD = field(name("payload"), SQLDataType.JSONB);
    private static final Field<String> DEPARTURE_AT = jsonbGetAttributeAsText(PAYLOAD, "departure_at");

    private final DSLContext db;
    private final ObjectMapper json;
    private final Field<Map<String, String>> decodedPayload;
    private final DatasetRegistry datasets;
    private final TransactionTemplate pageTransaction;

    public JooqFleetRepository(
            DSLContext db,
            ObjectMapper json,
            DatasetRegistry datasets,
            PlatformTransactionManager transactionManager
    ) {
        this.db = db;
        this.json = json;
        this.decodedPayload = PAYLOAD.convertFrom(payload -> json.readValue(payload.data(), FIELD_MAP));
        this.datasets = datasets;
        this.pageTransaction = new TransactionTemplate(transactionManager);
        pageTransaction.setReadOnly(true);
        pageTransaction.setIsolationLevel(TransactionDefinition.ISOLATION_REPEATABLE_READ);
        pageTransaction.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    @Override
    public <T> Page<T> page(
            String dataset,
            Map<String, String> filters,
            DateRange dates,
            int limit,
            long offset,
            Function<Map<String, String>, T> mapper
    ) {
        var condition = DATASET.eq(dataset);
        if (!filters.isEmpty()) {
            condition = condition.and(PAYLOAD.contains(JSONB.valueOf(json.writeValueAsString(filters))));
        }

        var departureDate = left(DEPARTURE_AT, ISO_DATE_LENGTH);
        var from = dates.from();
        if (from != null) {
            condition = condition.and(departureDate.ge(from.toString()));
        }
        var to = dates.to();
        if (to != null) {
            condition = condition.and(departureDate.le(to.toString()));
        }

        var order = dataset.equals(WaybillValidator.ID)
                ? List.of(DEPARTURE_AT, RECORD_KEY)
                : List.of(RECORD_KEY);
        var pageCondition = condition;

        return Objects.requireNonNull(pageTransaction.execute(status -> {
            var total = db.select(count().coerce(Long.class))
                    .from(FLEET_RECORDS)
                    .where(pageCondition)
                    .fetchSingle()
                    .value1();
            var items = db.select(decodedPayload)
                    .from(FLEET_RECORDS)
                    .where(pageCondition)
                    .orderBy(order)
                    .limit(limit)
                    .offset(offset)
                    .fetch(row -> mapper.apply(row.value1()));
            return new Page<>(items, total, limit, offset);
        }));
    }

    @Override
    public @Nullable FleetRecord find(String dataset, String key) {
        return db.select(RECORD_KEY, UNIQUE_VALUE, decodedPayload)
                .from(FLEET_RECORDS)
                .where(DATASET.eq(dataset).and(RECORD_KEY.eq(key)))
                .fetchOptional(mapping(FleetRecord::new))
                .orElse(null);
    }

    @Override
    public FleetDatasets readDatasets(Set<String> datasetIds) {
        var recordsByDataset = db.select(DATASET, RECORD_KEY, UNIQUE_VALUE, decodedPayload)
                .from(FLEET_RECORDS)
                .where(DATASET.in(datasetIds))
                .fetchGroups(DATASET, row -> new FleetRecord(row.value2(), row.value3(), row.value4()));

        return new FleetDatasets(
                recordsByDataset.getOrDefault(VehicleValidator.ID, List.of()),
                recordsByDataset.getOrDefault(DriverValidator.ID, List.of()),
                recordsByDataset.getOrDefault(WaybillValidator.ID, List.of()),
                recordsByDataset.getOrDefault(MaintenanceValidator.ID, List.of()),
                recordsByDataset.getOrDefault(FuelNormValidator.ID, List.of()),
                recordsByDataset.getOrDefault(FuelRecordValidator.ID, List.of())
        );
    }

    @Override
    public Map<String, Long> counts() {
        var total = count().coerce(Long.class);
        var counts = db.select(DATASET, total)
                .from(FLEET_RECORDS)
                .groupBy(DATASET)
                .fetchMap(DATASET, total);

        return datasets.ids().stream()
                .collect(Collectors.toUnmodifiableMap(id -> id, id -> counts.getOrDefault(id, 0L)));
    }

    @Override
    public boolean exists(String datasetId, String key) {
        return db.fetchExists(db.selectOne()
                .from(FLEET_RECORDS)
                .where(DATASET.eq(datasetId).and(RECORD_KEY.eq(key))));
    }

    @Override
    public void lockImport(Dataset dataset) {
        var lockKey = function(name("hashtext"), INTEGER, val(IMPORT_LOCK_PREFIX + dataset.id()));
        db.select(function(name("pg_advisory_xact_lock"), OTHER, lockKey)).fetch();
    }

    @Override
    public List<FleetRecord> findExisting(
            Dataset dataset,
            List<String> keys,
            List<String> uniqueValues
    ) {
        var match = RECORD_KEY.in(keys);
        if (!uniqueValues.isEmpty()) {
            match = match.or(UNIQUE_VALUE.in(uniqueValues));
        }

        return db.select(RECORD_KEY, UNIQUE_VALUE, decodedPayload)
                .from(FLEET_RECORDS)
                .where(DATASET.eq(dataset.id()).and(match))
                .fetch(mapping(FleetRecord::new));
    }

    @Override
    public void insertAll(Dataset dataset, List<FleetRecord> records) {
        if (records.isEmpty()) {
            return;
        }

        var insert = db.insertInto(FLEET_RECORDS, DATASET, RECORD_KEY, UNIQUE_VALUE, PAYLOAD)
                .values(param(DATASET), param(RECORD_KEY), param(UNIQUE_VALUE), param(PAYLOAD));
        var batch = db.batch(insert);
        for (var row : records) {
            var payload = JSONB.valueOf(json.writeValueAsString(row.fields()));
            batch = batch.bind(dataset.id(), row.key(), row.uniqueValue(), payload);
        }
        batch.execute();
    }
}
