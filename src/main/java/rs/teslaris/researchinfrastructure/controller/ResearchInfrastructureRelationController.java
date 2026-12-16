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
import rs.teslaris.researchinfrastructure.dto.ResearchInfrastructureRelationDTO;
import rs.teslaris.researchinfrastructure.dto.ResearchInfrastructureRelationResponseDTO;
import rs.teslaris.researchinfrastructure.service.interfaces.ResearchInfrastructureRelationService;

@RestController
@RequestMapping("/api/research-infrastructure/{researchInfrastructureId}/relation")
@RequiredArgsConstructor
@Traceable
public class ResearchInfrastructureRelationController {

    private final ResearchInfrastructureRelationService researchInfrastructureRelationService;


    @GetMapping
    public List<ResearchInfrastructureRelationResponseDTO> readRelations(
        @PathVariable Integer researchInfrastructureId) {
        return researchInfrastructureRelationService.readRelations(researchInfrastructureId);
    }

    @PostMapping
    @PreAuthorize("hasAuthority('EDIT_RESEARCH_INFRASTRUCTURES')")
    @ResearchInfrastructureEditCheck
    @ResponseStatus(HttpStatus.CREATED)
    @Idempotent
    public ResearchInfrastructureRelationResponseDTO addRelation(
        @PathVariable Integer researchInfrastructureId,
        @RequestBody @Valid ResearchInfrastructureRelationDTO dto) {
        return researchInfrastructureRelationService.addRelation(researchInfrastructureId, dto);
    }

    @PutMapping("/{relationId}")
    @PreAuthorize("hasAuthority('EDIT_RESEARCH_INFRASTRUCTURES')")
    @ResearchInfrastructureEditCheck
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void updateRelation(@PathVariable Integer researchInfrastructureId,
                               @PathVariable Integer relationId,
                               @RequestBody @Valid ResearchInfrastructureRelationDTO dto) {
        researchInfrastructureRelationService.updateRelation(researchInfrastructureId, relationId,
            dto);
    }

    @DeleteMapping("/{relationId}")
    @PreAuthorize("hasAuthority('EDIT_RESEARCH_INFRASTRUCTURES')")
    @ResearchInfrastructureEditCheck
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteRelation(@PathVariable Integer researchInfrastructureId,
                               @PathVariable Integer relationId) {
        researchInfrastructureRelationService.deleteRelation(researchInfrastructureId, relationId);
    }

    @PatchMapping("/{relationId}")
    @PreAuthorize("hasAuthority('EDIT_RESEARCH_INFRASTRUCTURES')")
    @ResearchInfrastructureEditCheck
    @Idempotent
    public DocumentFileResponseDTO addProof(@PathVariable Integer researchInfrastructureId,
                                            @PathVariable Integer relationId,
                                            @ModelAttribute @Valid DocumentFileDTO proof) {
        return researchInfrastructureRelationService.addProof(researchInfrastructureId, relationId,
            proof);
    }

    @PatchMapping("/{relationId}/update-proof")
    @PreAuthorize("hasAuthority('EDIT_RESEARCH_INFRASTRUCTURES')")
    @ResearchInfrastructureEditCheck
    @Idempotent
    public DocumentFileResponseDTO updateProof(@PathVariable Integer researchInfrastructureId,
                                               @PathVariable Integer relationId,
                                               @ModelAttribute @Valid DocumentFileDTO proof) {
        return researchInfrastructureRelationService.updateProof(researchInfrastructureId,
            relationId, proof);
    }

    @DeleteMapping("/{relationId}/{proofId}")
    @PreAuthorize("hasAuthority('EDIT_RESEARCH_INFRASTRUCTURES')")
    @ResearchInfrastructureEditCheck
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteProof(@PathVariable Integer researchInfrastructureId,
                            @PathVariable Integer relationId, @PathVariable Integer proofId) {
        researchInfrastructureRelationService.deleteProof(researchInfrastructureId, relationId,
            proofId);
    }
}
