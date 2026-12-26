package rs.teslaris.researchinfrastructure.controller;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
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
import rs.teslaris.core.util.search.StringUtil;
import rs.teslaris.researchinfrastructure.annotation.ResearchInfrastructureEditCheck;
import rs.teslaris.researchinfrastructure.converter.ResearchInfrastructureConverter;
import rs.teslaris.researchinfrastructure.dto.OrganisationUnitResearchInfrastructureDTO;
import rs.teslaris.researchinfrastructure.dto.ResearchInfrastructureDTO;
import rs.teslaris.researchinfrastructure.dto.ResearchInfrastructureResponseDTO;
import rs.teslaris.researchinfrastructure.indexmodel.ResearchInfrastructureIndex;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructureKind;
import rs.teslaris.researchinfrastructure.service.interfaces.ResearchInfrastructureCreationService;
import rs.teslaris.researchinfrastructure.service.interfaces.ResearchInfrastructureService;

@RestController
@RequestMapping("/api/research-infrastructure")
@RequiredArgsConstructor
@Traceable
public class ResearchInfrastructureController {

    private final ResearchInfrastructureService researchInfrastructureService;

    private final ResearchInfrastructureCreationService researchInfrastructureCreationService;


    @GetMapping("/{researchInfrastructureId}/can-edit")
    @PreAuthorize("hasAuthority('EDIT_RESEARCH_INFRASTRUCTURES')")
    @ResearchInfrastructureEditCheck
    public boolean canEditResearchInfrastructure(@PathVariable Integer researchInfrastructureId) {
        return true;
    }

    @GetMapping("/simple-search")
    public Page<ResearchInfrastructureIndex> searchResearchInfrastructures(
        @RequestParam("tokens")
        @NotNull(message = "You have to provide a valid search input.") List<String> tokens,
        @RequestParam(required = false) List<ResearchInfrastructureKind> kinds,
        @RequestParam(required = false) List<Integer> typeIds,
        Pageable pageable) {
        StringUtil.sanitizeTokens(tokens);
        return researchInfrastructureService.searchResearchInfrastructures(tokens, kinds, typeIds,
            pageable);
    }

    @GetMapping("/for-organisation-unit/{organisationUnitId}")
    public Page<OrganisationUnitResearchInfrastructureDTO>
    findResearchInfrastructuresForOrganisationUnit(
        @PathVariable Integer organisationUnitId,
        @RequestParam(required = false) boolean includeIndirect,
        Pageable pageable) {
        return researchInfrastructureService.findResearchInfrastructuresForOrganisationUnit(
            organisationUnitId, includeIndirect, pageable);
    }

    @GetMapping("/{researchInfrastructureId}")
    public ResearchInfrastructureResponseDTO readResearchInfrastructure(
        @PathVariable Integer researchInfrastructureId) {
        return researchInfrastructureService.readResearchInfrastructure(researchInfrastructureId);
    }

    @PostMapping
    @PreAuthorize("hasAuthority('EDIT_RESEARCH_INFRASTRUCTURES')")
    @ResearchInfrastructureEditCheck("CREATE")
    @ResponseStatus(HttpStatus.CREATED)
    @Idempotent
    public ResearchInfrastructureResponseDTO createResearchInfrastructure(
        @RequestBody @Valid ResearchInfrastructureDTO researchInfrastructureDTO) {
        return ResearchInfrastructureConverter.toResponseDTO(
            researchInfrastructureCreationService.createResearchInfrastructure(
                researchInfrastructureDTO));
    }

    @PutMapping("/{researchInfrastructureId}")
    @PreAuthorize("hasAuthority('EDIT_RESEARCH_INFRASTRUCTURES')")
    @ResearchInfrastructureEditCheck
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void updateResearchInfrastructure(
        @PathVariable Integer researchInfrastructureId,
        @RequestBody @Valid ResearchInfrastructureDTO researchInfrastructureDTO) {
        researchInfrastructureService.updateResearchInfrastructure(researchInfrastructureId,
            researchInfrastructureDTO);
    }

    @DeleteMapping("/{researchInfrastructureId}")
    @PreAuthorize("hasAuthority('DELETE_RESEARCH_INFRASTRUCTURES')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteResearchInfrastructure(@PathVariable Integer researchInfrastructureId) {
        researchInfrastructureService.deleteResearchInfrastructure(researchInfrastructureId);
    }

    @PatchMapping("/{researchInfrastructureId}")
    @PreAuthorize("hasAuthority('EDIT_RESEARCH_INFRASTRUCTURES')")
    @ResearchInfrastructureEditCheck
    @Idempotent
    public DocumentFileResponseDTO addFile(@PathVariable Integer researchInfrastructureId,
                                           @ModelAttribute @Valid DocumentFileDTO file) {
        return researchInfrastructureService.addFile(researchInfrastructureId, file);
    }

    @PatchMapping("/{researchInfrastructureId}/update-file")
    @PreAuthorize("hasAuthority('EDIT_RESEARCH_INFRASTRUCTURES')")
    @ResearchInfrastructureEditCheck
    @Idempotent
    public DocumentFileResponseDTO updateFile(@PathVariable Integer researchInfrastructureId,
                                              @ModelAttribute @Valid DocumentFileDTO file) {
        return researchInfrastructureService.updateFile(researchInfrastructureId, file);
    }

    @DeleteMapping("/{researchInfrastructureId}/{documentFileId}")
    @PreAuthorize("hasAuthority('EDIT_RESEARCH_INFRASTRUCTURES')")
    @ResearchInfrastructureEditCheck
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteFile(@PathVariable Integer researchInfrastructureId,
                           @PathVariable Integer documentFileId) {
        researchInfrastructureService.deleteFile(researchInfrastructureId, documentFileId);
    }
}
