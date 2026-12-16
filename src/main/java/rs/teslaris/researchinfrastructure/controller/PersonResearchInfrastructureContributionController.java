package rs.teslaris.researchinfrastructure.controller;

import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import rs.teslaris.core.annotation.Idempotent;
import rs.teslaris.core.annotation.Traceable;
import rs.teslaris.core.dto.document.DocumentFileDTO;
import rs.teslaris.core.dto.document.DocumentFileResponseDTO;
import rs.teslaris.researchinfrastructure.annotation.ResearchInfrastructureEditCheck;
import rs.teslaris.researchinfrastructure.dto.PersonResearchInfrastructureContributionDTO;
import rs.teslaris.researchinfrastructure.service.interfaces.PersonResearchInfrastructureContributionService;

@RestController
@RequestMapping("/api/research-infrastructure/{researchInfrastructureId}/person-contribution")
@RequiredArgsConstructor
@Traceable
public class PersonResearchInfrastructureContributionController {

    private final PersonResearchInfrastructureContributionService
        personResearchInfrastructureContributionService;


    @GetMapping
    public List<PersonResearchInfrastructureContributionDTO> readContributions(
        @PathVariable Integer researchInfrastructureId) {
        return personResearchInfrastructureContributionService.readContributions(
            researchInfrastructureId);
    }

    @PostMapping
    @PreAuthorize("hasAuthority('EDIT_RESEARCH_INFRASTRUCTURES')")
    @ResearchInfrastructureEditCheck
    @ResponseStatus(HttpStatus.CREATED)
    @Idempotent
    public PersonResearchInfrastructureContributionDTO addContribution(
        @PathVariable Integer researchInfrastructureId,
        @RequestBody @Valid PersonResearchInfrastructureContributionDTO dto) {
        return personResearchInfrastructureContributionService.addContribution(
            researchInfrastructureId, dto);
    }

    @PutMapping("/{contributionId}")
    @PreAuthorize("hasAuthority('EDIT_RESEARCH_INFRASTRUCTURES')")
    @ResearchInfrastructureEditCheck
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void updateContribution(@PathVariable Integer researchInfrastructureId,
                                   @PathVariable Integer contributionId,
                                   @RequestBody @Valid
                                   PersonResearchInfrastructureContributionDTO dto) {
        personResearchInfrastructureContributionService.updateContribution(
            researchInfrastructureId, contributionId, dto);
    }

    @DeleteMapping("/{contributionId}")
    @PreAuthorize("hasAuthority('EDIT_RESEARCH_INFRASTRUCTURES')")
    @ResearchInfrastructureEditCheck
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteContribution(@PathVariable Integer researchInfrastructureId,
                                   @PathVariable Integer contributionId) {
        personResearchInfrastructureContributionService.deleteContribution(
            researchInfrastructureId, contributionId);
    }

    @PatchMapping("/{contributionId}")
    @PreAuthorize("hasAuthority('EDIT_RESEARCH_INFRASTRUCTURES')")
    @ResearchInfrastructureEditCheck
    @Idempotent
    public DocumentFileResponseDTO addProof(@PathVariable Integer researchInfrastructureId,
                                            @PathVariable Integer contributionId,
                                            @ModelAttribute @Valid DocumentFileDTO proof) {
        return personResearchInfrastructureContributionService.addProof(researchInfrastructureId,
            contributionId, proof);
    }

    @PatchMapping("/{contributionId}/update-proof")
    @PreAuthorize("hasAuthority('EDIT_RESEARCH_INFRASTRUCTURES')")
    @ResearchInfrastructureEditCheck
    @Idempotent
    public DocumentFileResponseDTO updateProof(@PathVariable Integer researchInfrastructureId,
                                               @PathVariable Integer contributionId,
                                               @ModelAttribute @Valid DocumentFileDTO proof) {
        return personResearchInfrastructureContributionService.updateProof(
            researchInfrastructureId, contributionId, proof);
    }

    @DeleteMapping("/{contributionId}/{proofId}")
    @PreAuthorize("hasAuthority('EDIT_RESEARCH_INFRASTRUCTURES')")
    @ResearchInfrastructureEditCheck
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteProof(@PathVariable Integer researchInfrastructureId,
                            @PathVariable Integer contributionId,
                            @PathVariable Integer proofId) {
        personResearchInfrastructureContributionService.deleteProof(researchInfrastructureId,
            contributionId, proofId);
    }
}
