package rs.teslaris.core.dto.commontypes;

import jakarta.validation.constraints.NotNull;
import rs.teslaris.core.model.commontypes.SDGoal;

public record SdgGoalScoreDTO(
    @NotNull(message = "You have to provide a sustainable development goal.")
    SDGoal goal,

    Double score
) {
}
