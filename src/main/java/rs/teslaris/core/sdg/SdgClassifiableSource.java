package rs.teslaris.core.sdg;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import rs.teslaris.core.model.commontypes.SdgClassificationTarget;
import rs.teslaris.core.model.commontypes.SdgGoalScore;

public interface SdgClassifiableSource {

    SdgClassificationTarget target();

    List<Integer> findIdsWithoutGoals(Integer afterId, int limit);

    List<Integer> findAllIds(Integer afterId, int limit);

    List<Integer> findIdsWithoutGoalsAmong(Collection<Integer> ids);

    Map<Integer, SdgClassificationText> buildTexts(Collection<Integer> ids);

    SdgSaveResult saveGoals(Map<Integer, SdgClassificationText> classifiedTexts,
                            Map<Integer, Set<SdgGoalScore>> goals);

    void markMissing(Collection<Integer> ids);
}
