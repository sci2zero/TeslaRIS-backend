package rs.teslaris.reporting.dto;

import java.util.List;

public record OrganisationUnitCollaborationNetworkDTO(
    List<OrganisationUnitNode> nodes,
    List<CollaborationLink> links
) {
}
