package rs.teslaris.researchinfrastructure.controller;

import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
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
import rs.teslaris.core.annotation.PublicationEditCheck;
import rs.teslaris.core.annotation.Traceable;
import rs.teslaris.researchinfrastructure.dto.ResearchInfrastructureDocumentDTO;
import rs.teslaris.researchinfrastructure.dto.ResearchInfrastructureDocumentResponseDTO;
import rs.teslaris.researchinfrastructure.service.interfaces.ResearchInfrastructureDocumentService;

@RestController
@RequestMapping("/api/document/{documentId}/research-infrastructure")
@RequiredArgsConstructor
@Traceable
public class DocumentResearchInfrastructureController {

    private final ResearchInfrastructureDocumentService researchInfrastructureDocumentService;


    @GetMapping
    public List<ResearchInfrastructureDocumentResponseDTO> readResearchInfrastructures(
        @PathVariable Integer documentId) {
        return researchInfrastructureDocumentService.readForDocument(documentId);
    }

    @PostMapping
    @PublicationEditCheck
    @ResponseStatus(HttpStatus.CREATED)
    @Idempotent
    public ResearchInfrastructureDocumentResponseDTO addResearchInfrastructure(
        @PathVariable Integer documentId,
        @RequestBody @Valid ResearchInfrastructureDocumentDTO dto) {
        return researchInfrastructureDocumentService.addForDocument(documentId, dto);
    }

    @PutMapping("/{researchInfrastructureDocumentId}")
    @PublicationEditCheck
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void updateResearchInfrastructure(@PathVariable Integer documentId,
                                             @PathVariable Integer researchInfrastructureDocumentId,
                                             @RequestBody @Valid
                                             ResearchInfrastructureDocumentDTO dto) {
        researchInfrastructureDocumentService.updateForDocument(documentId,
            researchInfrastructureDocumentId, dto);
    }

    @DeleteMapping("/{researchInfrastructureDocumentId}")
    @PublicationEditCheck
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteResearchInfrastructure(@PathVariable Integer documentId,
                                             @PathVariable
                                             Integer researchInfrastructureDocumentId) {
        researchInfrastructureDocumentService.deleteForDocument(documentId,
            researchInfrastructureDocumentId);
    }
}
