package rs.teslaris.assessment.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.util.List;
import rs.teslaris.core.dto.commontypes.FlexibleDateDTO;
import rs.teslaris.core.dto.commontypes.MultilingualContentDTO;

public record AssessmentRulebookDTO(

    @Valid
    @NotNull(message = "You have to provide assessment rulebook name.")
    List<MultilingualContentDTO> name,

    @Valid
    List<MultilingualContentDTO> description,

    @Valid
    @NotNull(message = "You have to provide an issue date.")
    FlexibleDateDTO issueDate,

    @Positive(message = "Publisher ID must be > 0")
    Integer publisherId
) {
}
