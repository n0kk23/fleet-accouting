package ru.x5.practice.fleet.persistence;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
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

    public JdbcFleetRepository(
            JdbcClient jdbc,
            NamedParameterJdbcTemplate batchJdbc,
            ObjectMapper json,
            DatasetRegistry datasets
    ) {
        this.jdbc = jdbc;
        this.batchJdbc = batchJdbc;
        this.json = json;
        this.datasets = datasets;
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
        var conditions = new StringBuilder("dataset = :dataset");
        var params = new MapSqlParameterSource("dataset", dataset)
                .addValue("limit", limit)
                .addValue("offset", offset);

        if (!filters.isEmpty()) {
            conditions.append("\n      AND payload @> CAST(:filters AS jsonb)");
            params.addValue("filters", json.writeValueAsString(filters));
        }

        var from = dates.from();
        if (from != null) {
            conditions.append("\n      AND left(payload->>'departure_at', 10) >= :fromDate");
            params.addValue("fromDate", from.toString());
        }

        var to = dates.to();
        if (to != null) {
            conditions.append("\n      AND left(payload->>'departure_at', 10) <= :toDate");
            params.addValue("toDate", to.toString());
        }

        var order = dataset.equals(WaybillValidator.ID)
                ? "payload->>'departure_at', record_key"
                : "record_key";

        return jdbc.sql("""
                WITH matching AS NOT MATERIALIZED (
                    SELECT record_key, payload
                    FROM fleet_records
                    WHERE %s
                ),
                totals AS (
                    SELECT count(*) AS total
                    FROM matching
                ),
                selected AS (
                    SELECT record_key, payload
                    FROM matching
                    ORDER BY %s
                    LIMIT :limit OFFSET :offset
                )
                SELECT totals.total, selected.payload
                FROM totals
                LEFT JOIN selected ON TRUE
                ORDER BY %s
                """.formatted(conditions, order, order))
                .paramSource(params)
                .query(result -> {
                    result.next();
                    var total = result.getLong("total");
                    var items = new ArrayList<T>();

                    do {
                        var payload = result.getString("payload");
                        if (payload != null) {
                            items.add(mapper.apply(json.readValue(payload, FIELD_MAP)));
                        }
                    } while (result.next());

                    return new Page<>(items, total, limit, offset);
                });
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
