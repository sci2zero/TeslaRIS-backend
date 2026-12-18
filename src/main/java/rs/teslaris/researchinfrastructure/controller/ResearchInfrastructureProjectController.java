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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import rs.teslaris.core.annotation.Idempotent;
import rs.teslaris.core.annotation.Traceable;
import rs.teslaris.core.dto.document.DocumentFileDTO;
import rs.teslaris.core.dto.document.DocumentFileResponseDTO;
import rs.teslaris.core.dto.funding.FundingPartDTO;
import rs.teslaris.core.dto.project.ProjectResearchInfrastructureDTO;
import rs.teslaris.core.service.interfaces.project.ProjectResearchInfrastructureService;
import rs.teslaris.researchinfrastructure.annotation.ResearchInfrastructureEditCheck;
import rs.teslaris.researchinfrastructure.service.interfaces.ResearchInfrastructureService;

@RestController
@RequestMapping("/api/research-infrastructure/{researchInfrastructureId}/project")
@RequiredArgsConstructor
@Traceable
public class ResearchInfrastructureProjectController {

    private final ProjectResearchInfrastructureService projectResearchInfrastructureService;

    private final ResearchInfrastructureService researchInfrastructureService;


    @GetMapping
    public List<ProjectResearchInfrastructureDTO> readLinks(
        @PathVariable Integer researchInfrastructureId) {
        return projectResearchInfrastructureService.readLinksForResearchInfrastructure(
            researchInfrastructureId);
    }

    @GetMapping("/funding-parts")
    @PreAuthorize("hasAuthority('EDIT_RESEARCH_INFRASTRUCTURES')")
    @ResearchInfrastructureEditCheck
    public List<FundingPartDTO> readAvailableFundingParts(
        @PathVariable Integer researchInfrastructureId, @RequestParam Integer projectId,
        @RequestParam(required = false) Integer linkId) {
        return projectResearchInfrastructureService.readAvailableFundingParts(projectId, linkId);
    }

    @PostMapping
    @PreAuthorize("hasAuthority('EDIT_RESEARCH_INFRASTRUCTURES')")
    @ResearchInfrastructureEditCheck
    @ResponseStatus(HttpStatus.CREATED)
    @Idempotent
    public ProjectResearchInfrastructureDTO addLink(@PathVariable Integer researchInfrastructureId,
                                                    @RequestBody @Valid
                                                    ProjectResearchInfrastructureDTO dto) {
        researchInfrastructureService.findOne(researchInfrastructureId);
        return projectResearchInfrastructureService.addLink(researchInfrastructureId, dto);
    }

    @PutMapping("/{linkId}")
    @PreAuthorize("hasAuthority('EDIT_RESEARCH_INFRASTRUCTURES')")
    @ResearchInfrastructureEditCheck
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void updateLink(@PathVariable Integer researchInfrastructureId,
                           @PathVariable Integer linkId,
                           @RequestBody @Valid ProjectResearchInfrastructureDTO dto) {
        projectResearchInfrastructureService.updateLink(researchInfrastructureId, linkId, dto);
    }

    @DeleteMapping("/{linkId}")
    @PreAuthorize("hasAuthority('EDIT_RESEARCH_INFRASTRUCTURES')")
    @ResearchInfrastructureEditCheck
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteLink(@PathVariable Integer researchInfrastructureId,
                           @PathVariable Integer linkId) {
        projectResearchInfrastructureService.deleteLink(researchInfrastructureId, linkId);
    }

    @PatchMapping("/{linkId}")
    @PreAuthorize("hasAuthority('EDIT_RESEARCH_INFRASTRUCTURES')")
    @ResearchInfrastructureEditCheck
    @Idempotent
    public DocumentFileResponseDTO addProof(@PathVariable Integer researchInfrastructureId,
                                            @PathVariable Integer linkId,
                                            @ModelAttribute @Valid DocumentFileDTO proof) {
        return projectResearchInfrastructureService.addProof(researchInfrastructureId, linkId,
            proof);
    }

    @PatchMapping("/{linkId}/update-proof")
    @PreAuthorize("hasAuthority('EDIT_RESEARCH_INFRASTRUCTURES')")
    @ResearchInfrastructureEditCheck
    @Idempotent
    public DocumentFileResponseDTO updateProof(@PathVariable Integer researchInfrastructureId,
                                               @PathVariable Integer linkId,
                                               @ModelAttribute @Valid DocumentFileDTO proof) {
        return projectResearchInfrastructureService.updateProof(researchInfrastructureId, linkId,
            proof);
    }

    @DeleteMapping("/{linkId}/{proofId}")
    @PreAuthorize("hasAuthority('EDIT_RESEARCH_INFRASTRUCTURES')")
    @ResearchInfrastructureEditCheck
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteProof(@PathVariable Integer researchInfrastructureId,
                            @PathVariable Integer linkId,
                            @PathVariable Integer proofId) {
        projectResearchInfrastructureService.deleteProof(researchInfrastructureId, linkId,
            proofId);
    }
}
