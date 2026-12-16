package rs.teslaris.researchinfrastructure.service.interfaces;

import java.util.List;
import org.springframework.stereotype.Service;
import rs.teslaris.core.dto.document.DocumentFileDTO;
import rs.teslaris.core.dto.document.DocumentFileResponseDTO;
import rs.teslaris.core.service.interfaces.JPAService;
import rs.teslaris.researchinfrastructure.dto.ResearchInfrastructureRelationDTO;
import rs.teslaris.researchinfrastructure.dto.ResearchInfrastructureRelationResponseDTO;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructureRelation;

@Service
public interface ResearchInfrastructureRelationService
    extends JPAService<ResearchInfrastructureRelation> {

    List<ResearchInfrastructureRelationResponseDTO> readRelations(
        Integer researchInfrastructureId);

    ResearchInfrastructureRelationResponseDTO addRelation(Integer researchInfrastructureId,
                                                          ResearchInfrastructureRelationDTO dto);

    void updateRelation(Integer researchInfrastructureId, Integer relationId,
                        ResearchInfrastructureRelationDTO dto);

    void deleteRelation(Integer researchInfrastructureId, Integer relationId);

    DocumentFileResponseDTO addProof(Integer researchInfrastructureId, Integer relationId,
                                     DocumentFileDTO proof);

    DocumentFileResponseDTO updateProof(Integer researchInfrastructureId, Integer relationId,
                                        DocumentFileDTO proof);

    void deleteProof(Integer researchInfrastructureId, Integer relationId, Integer proofId);
}
