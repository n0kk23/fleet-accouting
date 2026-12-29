CREATE TABLE IF NOT EXISTS fleet_records (
    dataset TEXT NOT NULL,
    record_key TEXT NOT NULL,
    unique_value TEXT,
    payload JSONB NOT NULL,
    PRIMARY KEY (dataset, record_key),
    UNIQUE (dataset, unique_value)
);
