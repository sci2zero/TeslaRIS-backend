package rs.teslaris.sdg.dto;

import rs.teslaris.sdg.guard.SdgClassificationState;

public record SdgClassificationStatusDTO(
    boolean configured,
    boolean nightlyEnabled,
    boolean classifierHealthy,
    SdgClassificationState state
) {
}
