package rs.teslaris.exporter.dto;

import java.time.Instant;
import rs.teslaris.exporter.model.common.CommonExportStatus;

public record CommonExportStateDTO(
    String entityType,
    CommonExportStatus status,
    Instant startedAt,
    Instant finishedAt,
    Instant lastSuccessfulRun,
    boolean fullExport,
    int exportedCount,
    int failedCount,
    String runError
) {
}
