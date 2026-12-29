package ru.x5.practice.fleet.persistence;

import java.sql.Types;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.namedparam.SqlParameterSource;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import ru.x5.practice.fleet.dataset.Dataset;
import ru.x5.practice.fleet.dataset.DatasetRegistry;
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
    public Map<String, Long> counts() {
        var counts = jdbc.sql("SELECT dataset, count(*) FROM fleet_records GROUP BY dataset")
                .query((result, row) -> Map.entry(result.getString(1), result.getLong(2)))
                .list().stream()
                .collect(
                        Collectors.toUnmodifiableMap(
                                Map.Entry::getKey, Map.Entry::getValue
                        )
                );

        return datasets.ids().stream()
                .collect(Collectors.toUnmodifiableMap(id -> id, id -> counts.getOrDefault(id, 0L)));
    }

    @Override
    public boolean exists(String datasetId, String key) {
        return jdbc.sql("""
                SELECT EXISTS (SELECT 1 FROM fleet_records WHERE dataset = :dataset AND record_key = :key)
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
        var sql = """
                SELECT record_key, unique_value, payload
                FROM fleet_records
                WHERE dataset = :dataset AND (record_key IN (:keys)
                """;
        var params = new MapSqlParameterSource("dataset", dataset.id())
                .addValue("keys", keys);
        if (!uniqueValues.isEmpty()) {
            sql += " OR unique_value IN (:uniqueValues)";
            params.addValue("uniqueValues", uniqueValues);
        }
        return jdbc.sql(sql + ")")
                .paramSource(params)
                .query((result, row) -> new FleetRecord(
                        result.getString("record_key"),
                        result.getString("unique_value"),
                        json.readValue(result.getString("payload"), FIELD_MAP)
                ))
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
                """, batch);
    }
}
