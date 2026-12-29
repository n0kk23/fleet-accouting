package ru.x5.practice.fleet.importing;

import java.util.List;
import org.jspecify.annotations.Nullable;

public record ImportResult(
        int total,
        int accepted,
        int rejected,
        int skipped,
        List<RowError> errors
) {
    public ImportResult {
        errors = List.copyOf(errors);
    }

    public record RowError(int row, @Nullable String field, String code) {}
}
