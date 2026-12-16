package rs.teslaris.core.service.interfaces.project;

import java.util.Set;

public interface OrganisationUnitCollaborationLookup {

    Set<Integer> findSharedProjectIds(Integer sourceOrganisationUnitId,
                                      Integer targetOrganisationUnitId,
                                      Integer yearFrom, Integer yearTo);
}
