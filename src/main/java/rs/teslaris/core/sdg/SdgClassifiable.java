package rs.teslaris.core.sdg;

import java.util.Set;
import rs.teslaris.core.model.commontypes.SdgGoalScore;

public interface SdgClassifiable {

    Integer getId();

    Set<SdgGoalScore> getSdgs();

    void setSdgs(Set<SdgGoalScore> sdgs);
}
