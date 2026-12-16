package rs.teslaris.reporting.controller.visualizations;

import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import rs.teslaris.reporting.dto.OrganisationUnitCollaborationNetworkDTO;
import rs.teslaris.reporting.service.interfaces.visualizations.OrganisationUnitCollaborationNetworkService;

@RestController
@RequestMapping("/api/collaboration-network/organisation-unit")
@RequiredArgsConstructor
public class OrganisationUnitCollaborationNetworkController {

    private final OrganisationUnitCollaborationNetworkService
        organisationUnitCollaborationNetworkService;


    @GetMapping("/{organisationUnitId}")
    public OrganisationUnitCollaborationNetworkDTO getOrganisationUnitCollaborationNetwork(
        @PathVariable Integer organisationUnitId,
        @RequestParam Integer depth,
        @RequestParam Integer yearFrom,
        @RequestParam Integer yearTo) {
        return organisationUnitCollaborationNetworkService.findCollaborationNetwork(
            organisationUnitId, depth, yearFrom, yearTo);
    }
}
