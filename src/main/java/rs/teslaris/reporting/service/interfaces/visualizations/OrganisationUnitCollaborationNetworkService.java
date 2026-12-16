package rs.teslaris.reporting.service.interfaces.visualizations;

import org.springframework.stereotype.Service;
import rs.teslaris.core.service.interfaces.project.OrganisationUnitCollaborationLookup;
import rs.teslaris.reporting.dto.OrganisationUnitCollaborationNetworkDTO;

@Service
public interface OrganisationUnitCollaborationNetworkService
    extends OrganisationUnitCollaborationLookup {

    OrganisationUnitCollaborationNetworkDTO findCollaborationNetwork(Integer organisationUnitId,
                                                                     Integer depth,
                                                                     Integer yearFrom,
                                                                     Integer yearTo);
}
