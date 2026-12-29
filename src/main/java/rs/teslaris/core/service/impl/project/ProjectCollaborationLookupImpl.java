package rs.teslaris.core.service.impl.project;

import java.util.Set;
import org.springframework.stereotype.Service;
import rs.teslaris.core.service.interfaces.project.ProjectCollaborationLookup;

@Service
public class ProjectCollaborationLookupImpl implements ProjectCollaborationLookup {

    @Override
    public Set<Integer> findSharedProjectIds(Integer sourcePersonId, Integer targetPersonId,
                                             Integer yearFrom, Integer yearTo) {
        return Set.of();
    }
}
