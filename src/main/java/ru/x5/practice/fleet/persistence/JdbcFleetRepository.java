package ru.x5.practice.fleet.persistence;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.StringJoiner;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;
import org.springframework.jdbc.core.simple.JdbcClient;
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
public class JdbcFleetRepository implements FleetRepository {

    private static final TypeReference<Map<String, String>> FIELD_MAP = new TypeReference<>() {};

    private final JdbcClient jdbc;
    private final NamedParameterJdbcTemplate batchJdbc;
    private final ObjectMapper json;
    private final DatasetRegistry datasets;
    private final TransactionTemplate pageTransaction;

    public JdbcFleetRepository(
            JdbcClient jdbc,
            NamedParameterJdbcTemplate batchJdbc,
            ObjectMapper json,
            DatasetRegistry datasets,
            PlatformTransactionManager transactionManager
    ) {
        this.jdbc = jdbc;
        this.batchJdbc = batchJdbc;
        this.json = json;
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
        var conditions = new StringJoiner(" AND ").add("dataset = :dataset");
        var params = new MapSqlParameterSource("dataset", dataset)
                .addValue("limit", limit)
                .addValue("offset", offset);

        if (!filters.isEmpty()) {
            conditions.add("payload @> CAST(:filters AS jsonb)");
            params.addValue("filters", json.writeValueAsString(filters));
        }

        var from = dates.from();
        if (from != null) {
            conditions.add("left(payload->>'departure_at', 10) >= :fromDate");
            params.addValue("fromDate", from.toString());
        }

        var to = dates.to();
        if (to != null) {
            conditions.add("left(payload->>'departure_at', 10) <= :toDate");
            params.addValue("toDate", to.toString());
        }

        var order = dataset.equals(WaybillValidator.ID)
                ? "payload->>'departure_at', record_key"
                : "record_key";

        return Objects.requireNonNull(pageTransaction.execute(status -> {
            var total = jdbc.sql("""
                    SELECT count(*)
                    FROM fleet_records
                    WHERE %s
                    """.formatted(conditions))
                    .paramSource(params)
                    .query(Long.class)
                    .single();
            var items = jdbc.sql("""
                    SELECT payload
                    FROM fleet_records
                    WHERE %s
                    ORDER BY %s
                    LIMIT :limit OFFSET :offset
                    """.formatted(conditions, order))
                    .paramSource(params)
                    .query((result, row) -> mapper.apply(json.readValue(result.getString("payload"), FIELD_MAP)))
                    .list();
            return new Page<>(items, total, limit, offset);
        }));
    }

    @Override
    public @Nullable FleetRecord find(String dataset, String key) {
        return jdbc.sql("""
                SELECT record_key, unique_value, payload
                FROM fleet_records
                WHERE dataset = :dataset
                  AND record_key = :key
                """)
                .param("dataset", dataset)
                .param("key", key)
                .query(this::readRecord)
                .optional()
                .orElse(null);
    }

    @Override
    public FleetDatasets readDatasets(Set<String> datasetIds) {
        var recordsByDataset = jdbc.sql("""
                SELECT dataset, record_key, unique_value, payload
                FROM fleet_records
                WHERE dataset IN (:datasets)
                """)
                .param("datasets", datasetIds)
                .query((result, row) -> Map.entry(result.getString("dataset"), readRecord(result, row)))
                .list()
                .stream()
                .collect(Collectors.groupingBy(
                        Map.Entry::getKey,
                        Collectors.mapping(Map.Entry::getValue, Collectors.toList())
                ));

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
        var counts = jdbc.sql("""
                SELECT dataset, count(*)
                FROM fleet_records
                GROUP BY dataset
                """)
                .query((result, row) -> Map.entry(result.getString(1), result.getLong(2)))
                .list()
                .stream()
                .collect(Collectors.toUnmodifiableMap(Map.Entry::getKey, Map.Entry::getValue));

        return datasets.ids().stream()
                .collect(Collectors.toUnmodifiableMap(id -> id, id -> counts.getOrDefault(id, 0L)));
    }

    @Override
    public boolean exists(String datasetId, String key) {
        return jdbc.sql("""
                SELECT EXISTS (
                    SELECT 1
                    FROM fleet_records
                    WHERE dataset = :dataset
                      AND record_key = :key
                )
                """)
                .param("dataset", datasetId)
                .param("key", key)
                .query(Boolean.class)
                .single();
    }

    @Override
    public void lockImport(Dataset dataset) {
        jdbc.sql("SELECT pg_advisory_xact_lock(hashtext(:lockName))")
                .param("lockName", "fleet-import:" + dataset.id())
                .query().listOfRows();
    }

    @Override
    public List<FleetRecord> findExisting(
            Dataset dataset,
            List<String> keys,
            List<String> uniqueValues
    ) {
        var match = "record_key IN (:keys)";
        var params = new MapSqlParameterSource("dataset", dataset.id())
                .addValue("keys", keys);

        if (!uniqueValues.isEmpty()) {
            match += "\n      OR unique_value IN (:uniqueValues)";
            params.addValue("uniqueValues", uniqueValues);
        }

        return jdbc.sql("""
                SELECT record_key, unique_value, payload
                FROM fleet_records
                WHERE dataset = :dataset
                  AND (%s)
                """.formatted(match))
                .paramSource(params)
                .query(this::readRecord)
                .list();
    }

    @Override
    public void insertAll(Dataset dataset, List<FleetRecord> records) {
        var batch = records.stream()
                .map(row -> new MapSqlParameterSource("dataset", dataset.id())
                        .addValue("key", row.key())
                        .addValue("uniqueValue", row.uniqueValue(), Types.VARCHAR)
                        .addValue("payload", json.writeValueAsString(row.fields())))
                .toArray(SqlParameterSource[]::new);

        batchJdbc.batchUpdate("""
                INSERT INTO fleet_records (dataset, record_key, unique_value, payload)
                VALUES (:dataset, :key, :uniqueValue, CAST(:payload AS jsonb))
                """,
                batch
        );
    }

    private FleetRecord readRecord(ResultSet result, int row) throws SQLException {
        return new FleetRecord(
                result.getString("record_key"),
                result.getString("unique_value"),
                json.readValue(result.getString("payload"), FIELD_MAP)
        );
    }
}
