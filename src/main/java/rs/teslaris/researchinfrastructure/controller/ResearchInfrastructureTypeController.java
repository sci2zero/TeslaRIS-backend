package rs.teslaris.researchinfrastructure.controller;

import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.apache.logging.log4j.util.Strings;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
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
import rs.teslaris.researchinfrastructure.converter.ResearchInfrastructureTypeConverter;
import rs.teslaris.researchinfrastructure.dto.ResearchInfrastructureTypeDTO;
import rs.teslaris.researchinfrastructure.dto.ResearchInfrastructureTypeNodeDTO;
import rs.teslaris.researchinfrastructure.dto.ResearchInfrastructureTypeResponseDTO;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructureKind;
import rs.teslaris.researchinfrastructure.service.interfaces.ResearchInfrastructureTypeService;

@RestController
@RequestMapping("/api/research-infrastructure-type")
@RequiredArgsConstructor
@Traceable
public class ResearchInfrastructureTypeController {

    private final ResearchInfrastructureTypeService researchInfrastructureTypeService;


    @GetMapping("/search")
    public Page<ResearchInfrastructureTypeResponseDTO> searchTypes(
        Pageable pageable,
        @RequestParam("tokens") List<String> tokens,
        @RequestParam("lang") String language,
        @RequestParam(value = "kind", required = false) ResearchInfrastructureKind kind) {
        return researchInfrastructureTypeService.searchTypes(pageable, Strings.join(tokens, ' '),
            language.toUpperCase(), kind);
    }

    @GetMapping("/{typeId}")
    public ResearchInfrastructureTypeResponseDTO readType(@PathVariable Integer typeId) {
        return researchInfrastructureTypeService.readType(typeId);
    }

    @GetMapping("/children/{parentId}")
    public List<ResearchInfrastructureTypeNodeDTO> getChildTypes(
        @PathVariable Integer parentId,
        @RequestParam(value = "kind", required = false) ResearchInfrastructureKind kind) {
        return researchInfrastructureTypeService.getChildTypes(parentId, kind);
    }

    @PostMapping
    @PreAuthorize("hasAuthority('EDIT_RESEARCH_INFRASTRUCTURE_TYPES')")
    @ResponseStatus(HttpStatus.CREATED)
    @Idempotent
    public ResearchInfrastructureTypeResponseDTO createType(
        @RequestBody @Valid ResearchInfrastructureTypeDTO typeDTO) {
        return ResearchInfrastructureTypeConverter.toResponseDTO(
            researchInfrastructureTypeService.createType(typeDTO));
    }

    @PutMapping("/{typeId}")
    @PreAuthorize("hasAuthority('EDIT_RESEARCH_INFRASTRUCTURE_TYPES')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void updateType(@RequestBody @Valid ResearchInfrastructureTypeDTO typeDTO,
                           @PathVariable Integer typeId) {
        researchInfrastructureTypeService.updateType(typeId, typeDTO);
    }

    @DeleteMapping("/{typeId}")
    @PreAuthorize("hasAuthority('EDIT_RESEARCH_INFRASTRUCTURE_TYPES')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteType(@PathVariable Integer typeId) {
        researchInfrastructureTypeService.deleteType(typeId);
    }
}
