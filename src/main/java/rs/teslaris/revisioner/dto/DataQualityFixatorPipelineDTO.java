package rs.teslaris.revisioner.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.util.List;

public record DataQualityFixatorPipelineDTO(

    @NotBlank
    String pipelineName,

    @NotBlank
    String profileName,

    Integer version,

    @NotNull
    List<String> matchedRemarkKeys,

    List<String> explicitlySkippedRemarkKeys,

    @NotNull
    List<String> appliedFixators,

    @NotNull
    Boolean createVersionOnEveryStep,

    @JsonProperty("isMandatoryAfterMigration")
    Boolean isMandatoryAfterMigration,

    @Positive
    Integer migrationOrder,

    List<String> migratedTypeFilter
) {
}
