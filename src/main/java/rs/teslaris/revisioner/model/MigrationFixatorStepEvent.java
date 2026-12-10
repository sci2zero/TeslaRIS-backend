package rs.teslaris.revisioner.model;

import jakarta.annotation.Nullable;
import java.time.Instant;
import java.util.List;

public record MigrationFixatorStepEvent(
    String runId,
    Instant assessedSince,
    Integer userId,

    List<String> migratedEntityTypes,


    @Nullable
    List<String> remainingPipelineNames
) {
}
