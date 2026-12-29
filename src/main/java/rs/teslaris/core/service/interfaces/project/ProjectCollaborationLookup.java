package rs.teslaris.core.service.interfaces.project;

import java.util.Set;

public interface ProjectCollaborationLookup {

    Set<Integer> findSharedProjectIds(Integer sourcePersonId, Integer targetPersonId,
                                      Integer yearFrom, Integer yearTo);
}
