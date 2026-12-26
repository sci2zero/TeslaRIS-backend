package rs.teslaris.researchinfrastructure.service.interfaces;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import rs.teslaris.core.dto.document.DocumentFileDTO;
import rs.teslaris.core.dto.document.DocumentFileResponseDTO;
import rs.teslaris.core.service.interfaces.JPAService;
import rs.teslaris.core.util.institution.OrganisationUnitAssociationCalculator.OrganisationUnitAssociation;
import rs.teslaris.researchinfrastructure.dto.OrganisationUnitResearchInfrastructureDTO;
import rs.teslaris.researchinfrastructure.dto.ResearchInfrastructureDTO;
import rs.teslaris.researchinfrastructure.dto.ResearchInfrastructureResponseDTO;
import rs.teslaris.researchinfrastructure.indexmodel.ResearchInfrastructureIndex;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructure;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructureKind;

@Service
public interface ResearchInfrastructureService extends JPAService<ResearchInfrastructure> {

    ResearchInfrastructureResponseDTO readResearchInfrastructure(Integer researchInfrastructureId);

    ResearchInfrastructure createResearchInfrastructure(
        ResearchInfrastructureDTO researchInfrastructureDTO);

    void updateResearchInfrastructure(Integer researchInfrastructureId,
                                      ResearchInfrastructureDTO researchInfrastructureDTO);

    Page<ResearchInfrastructureIndex> searchResearchInfrastructures(
        List<String> tokens, List<ResearchInfrastructureKind> kinds, List<Integer> typeIds,
        Pageable pageable);

    Page<OrganisationUnitResearchInfrastructureDTO>
    findResearchInfrastructuresForOrganisationUnit(
        Integer organisationUnitId, boolean includeIndirect, Pageable pageable);

    void deleteResearchInfrastructure(Integer researchInfrastructureId);

    CompletableFuture<Void> reindexResearchInfrastructures();

    void refreshResearchInfrastructureIndex(Integer researchInfrastructureId);

    OrganisationUnitAssociation calculateAssociation(Integer researchInfrastructureId);

    OrganisationUnitAssociation calculateAssociation(
        ResearchInfrastructureDTO researchInfrastructureDTO);

    DocumentFileResponseDTO addFile(Integer researchInfrastructureId, DocumentFileDTO file);

    DocumentFileResponseDTO updateFile(Integer researchInfrastructureId, DocumentFileDTO file);

    void deleteFile(Integer researchInfrastructureId, Integer documentFileId);
}
