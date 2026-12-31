package rs.teslaris.core.revision;

import java.util.Collection;

public interface ClientVisibilityRefresher {

    void refresh(Collection<Integer> organisationUnitIds);
}
