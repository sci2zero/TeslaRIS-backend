package rs.teslaris.core.converter.commontypes;

import java.util.Collection;
import java.util.List;
import java.util.Objects;
import rs.teslaris.core.dto.commontypes.SdgGoalScoreDTO;
import rs.teslaris.core.model.commontypes.SdgGoalScore;
import rs.teslaris.core.util.sdg.SdgGoalScoreUtil;

public class SdgGoalScoreConverter {

    public static List<SdgGoalScoreDTO> toDTO(Collection<SdgGoalScore> sdgs) {
        if (Objects.isNull(sdgs)) {
            return null;
        }

        return SdgGoalScoreUtil.sortedForDisplay(sdgs).stream()
            .map(sdg -> new SdgGoalScoreDTO(sdg.goal(), sdg.score()))
            .toList();
    }
}
