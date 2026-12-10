package rs.teslaris.researchinfrastructure.service.interfaces;

import org.springframework.stereotype.Service;
import rs.teslaris.core.dto.document.DocumentFileDTO;
import rs.teslaris.core.dto.document.DocumentFileResponseDTO;
import rs.teslaris.core.service.interfaces.JPAService;
import rs.teslaris.researchinfrastructure.dto.ResearchInfrastructureDTO;
import rs.teslaris.researchinfrastructure.dto.ResearchInfrastructureResponseDTO;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructure;

@Service
public interface ResearchInfrastructureService extends JPAService<ResearchInfrastructure> {

    ResearchInfrastructureResponseDTO readResearchInfrastructure(Integer researchInfrastructureId);

    ResearchInfrastructure createResearchInfrastructure(
        ResearchInfrastructureDTO researchInfrastructureDTO);

    void updateResearchInfrastructure(Integer researchInfrastructureId,
                                      ResearchInfrastructureDTO researchInfrastructureDTO);

    void deleteResearchInfrastructure(Integer researchInfrastructureId);

    DocumentFileResponseDTO addFile(Integer researchInfrastructureId, DocumentFileDTO file);

    DocumentFileResponseDTO updateFile(Integer researchInfrastructureId, DocumentFileDTO file);

    void deleteFile(Integer researchInfrastructureId, Integer documentFileId);
}
