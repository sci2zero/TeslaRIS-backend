package rs.teslaris.core.service.impl.project;

import java.util.Set;
import org.springframework.stereotype.Service;
import rs.teslaris.core.service.interfaces.project.OrganisationUnitCollaborationLookup;

@Service
public class OrganisationUnitCollaborationLookupImpl
    implements OrganisationUnitCollaborationLookup {

    @Override
    public Set<Integer> findSharedProjectIds(Integer sourceOrganisationUnitId,
                                             Integer targetOrganisationUnitId,
                                             Integer yearFrom, Integer yearTo) {
        return Set.of();
    }
}
