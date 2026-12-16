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
import rs.teslaris.researchinfrastructure.dto.ResearchInfrastructureDocumentDTO;
import rs.teslaris.researchinfrastructure.dto.ResearchInfrastructureDocumentResponseDTO;
import rs.teslaris.researchinfrastructure.service.interfaces.ResearchInfrastructureDocumentService;

@RestController
@RequestMapping("/api/research-infrastructure/{researchInfrastructureId}/document")
@RequiredArgsConstructor
@Traceable
public class ResearchInfrastructureDocumentController {

    private final ResearchInfrastructureDocumentService researchInfrastructureDocumentService;


    @GetMapping
    public List<ResearchInfrastructureDocumentResponseDTO> readDocuments(
        @PathVariable Integer researchInfrastructureId) {
        return researchInfrastructureDocumentService.readDocuments(researchInfrastructureId);
    }

    @PostMapping
    @PreAuthorize("hasAuthority('EDIT_RESEARCH_INFRASTRUCTURES')")
    @ResearchInfrastructureEditCheck
    @ResponseStatus(HttpStatus.CREATED)
    @Idempotent
    public ResearchInfrastructureDocumentResponseDTO addDocument(
        @PathVariable Integer researchInfrastructureId,
        @RequestBody @Valid ResearchInfrastructureDocumentDTO dto) {
        return researchInfrastructureDocumentService.addDocument(researchInfrastructureId, dto);
    }

    @PutMapping("/{researchInfrastructureDocumentId}")
    @PreAuthorize("hasAuthority('EDIT_RESEARCH_INFRASTRUCTURES')")
    @ResearchInfrastructureEditCheck
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void updateDocument(@PathVariable Integer researchInfrastructureId,
                               @PathVariable Integer researchInfrastructureDocumentId,
                               @RequestBody @Valid ResearchInfrastructureDocumentDTO dto) {
        researchInfrastructureDocumentService.updateDocument(researchInfrastructureId,
            researchInfrastructureDocumentId, dto);
    }

    @DeleteMapping("/{researchInfrastructureDocumentId}")
    @PreAuthorize("hasAuthority('EDIT_RESEARCH_INFRASTRUCTURES')")
    @ResearchInfrastructureEditCheck
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteDocument(@PathVariable Integer researchInfrastructureId,
                               @PathVariable Integer researchInfrastructureDocumentId) {
        researchInfrastructureDocumentService.deleteDocument(researchInfrastructureId,
            researchInfrastructureDocumentId);
    }

    @PatchMapping("/{researchInfrastructureDocumentId}")
    @PreAuthorize("hasAuthority('EDIT_RESEARCH_INFRASTRUCTURES')")
    @ResearchInfrastructureEditCheck
    @Idempotent
    public DocumentFileResponseDTO addProof(
        @PathVariable Integer researchInfrastructureId,
        @PathVariable Integer researchInfrastructureDocumentId,
        @ModelAttribute @Valid DocumentFileDTO proof) {
        return researchInfrastructureDocumentService.addProof(researchInfrastructureId,
            researchInfrastructureDocumentId, proof);
    }

    @PatchMapping("/{researchInfrastructureDocumentId}/update-proof")
    @PreAuthorize("hasAuthority('EDIT_RESEARCH_INFRASTRUCTURES')")
    @ResearchInfrastructureEditCheck
    @Idempotent
    public DocumentFileResponseDTO updateProof(
        @PathVariable Integer researchInfrastructureId,
        @PathVariable Integer researchInfrastructureDocumentId,
        @ModelAttribute @Valid DocumentFileDTO proof) {
        return researchInfrastructureDocumentService.updateProof(researchInfrastructureId,
            researchInfrastructureDocumentId, proof);
    }

    @DeleteMapping("/{researchInfrastructureDocumentId}/{proofId}")
    @PreAuthorize("hasAuthority('EDIT_RESEARCH_INFRASTRUCTURES')")
    @ResearchInfrastructureEditCheck
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteProof(@PathVariable Integer researchInfrastructureId,
                            @PathVariable Integer researchInfrastructureDocumentId,
                            @PathVariable Integer proofId) {
        researchInfrastructureDocumentService.deleteProof(researchInfrastructureId,
            researchInfrastructureDocumentId, proofId);
    }
}
