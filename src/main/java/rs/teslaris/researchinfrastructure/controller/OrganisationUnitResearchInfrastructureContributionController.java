package rs.teslaris.researchinfrastructure.controller;

import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import rs.teslaris.core.annotation.Idempotent;
import rs.teslaris.core.annotation.Traceable;
import rs.teslaris.researchinfrastructure.annotation.ResearchInfrastructureEditCheck;
import rs.teslaris.researchinfrastructure.dto.OrganisationUnitResearchInfrastructureContributionDTO;
import rs.teslaris.researchinfrastructure.service.interfaces.OrganisationUnitResearchInfrastructureContributionService;

@RestController
@RequestMapping(
    "/api/research-infrastructure/{researchInfrastructureId}/organisation-unit-contribution")
@RequiredArgsConstructor
@Traceable
public class OrganisationUnitResearchInfrastructureContributionController {

    private final OrganisationUnitResearchInfrastructureContributionService
        organisationUnitResearchInfrastructureContributionService;


    @GetMapping
    public List<OrganisationUnitResearchInfrastructureContributionDTO> readContributions(
        @PathVariable Integer researchInfrastructureId) {
        return organisationUnitResearchInfrastructureContributionService.readContributions(
            researchInfrastructureId);
    }

    @PostMapping
    @PreAuthorize("hasAuthority('EDIT_RESEARCH_INFRASTRUCTURES')")
    @ResearchInfrastructureEditCheck
    @ResponseStatus(HttpStatus.CREATED)
    @Idempotent
    public OrganisationUnitResearchInfrastructureContributionDTO addContribution(
        @PathVariable Integer researchInfrastructureId,
        @RequestBody @Valid OrganisationUnitResearchInfrastructureContributionDTO dto) {
        return organisationUnitResearchInfrastructureContributionService.addContribution(
            researchInfrastructureId, dto);
    }

    @PutMapping("/{contributionId}")
    @PreAuthorize("hasAuthority('EDIT_RESEARCH_INFRASTRUCTURES')")
    @ResearchInfrastructureEditCheck
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void updateContribution(@PathVariable Integer researchInfrastructureId,
                                   @PathVariable Integer contributionId,
                                   @RequestBody @Valid
                                   OrganisationUnitResearchInfrastructureContributionDTO dto) {
        organisationUnitResearchInfrastructureContributionService.updateContribution(
            researchInfrastructureId, contributionId, dto);
    }

    @DeleteMapping("/{contributionId}")
    @PreAuthorize("hasAuthority('EDIT_RESEARCH_INFRASTRUCTURES')")
    @ResearchInfrastructureEditCheck
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteContribution(@PathVariable Integer researchInfrastructureId,
                                   @PathVariable Integer contributionId) {
        organisationUnitResearchInfrastructureContributionService.deleteContribution(
            researchInfrastructureId, contributionId);
    }
}
