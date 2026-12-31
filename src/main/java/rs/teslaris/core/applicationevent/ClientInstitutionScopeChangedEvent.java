package rs.teslaris.core.applicationevent;

import java.util.List;

public record ClientInstitutionScopeChangedEvent(
    List<Integer> organisationUnitIds
) {
}
