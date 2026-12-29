package rs.teslaris.exporter.dto;

import java.time.Instant;

public record CommonExportFailureDTO(
    Integer databaseId,
    String nameSr,
    String nameOther,
    String reason,
    Instant failingSince
) {
}
