package rs.teslaris.researchinfrastructure.service.interfaces;

import java.util.List;
import org.springframework.stereotype.Service;
import rs.teslaris.core.dto.document.DocumentFileDTO;
import rs.teslaris.core.dto.document.DocumentFileResponseDTO;
import rs.teslaris.core.service.interfaces.JPAService;
import rs.teslaris.researchinfrastructure.dto.ResearchInfrastructureDocumentDTO;
import rs.teslaris.researchinfrastructure.dto.ResearchInfrastructureDocumentResponseDTO;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructureDocument;

@Service
public interface ResearchInfrastructureDocumentService
    extends JPAService<ResearchInfrastructureDocument> {

    List<ResearchInfrastructureDocumentResponseDTO> readDocuments(
        Integer researchInfrastructureId);

    ResearchInfrastructureDocumentResponseDTO addDocument(Integer researchInfrastructureId,
                                                          ResearchInfrastructureDocumentDTO dto);

    void updateDocument(Integer researchInfrastructureId, Integer researchInfrastructureDocumentId,
                        ResearchInfrastructureDocumentDTO dto);

    void deleteDocument(Integer researchInfrastructureId, Integer researchInfrastructureDocumentId);

    DocumentFileResponseDTO addProof(Integer researchInfrastructureId,
                                     Integer researchInfrastructureDocumentId,
                                     DocumentFileDTO proof);

    DocumentFileResponseDTO updateProof(Integer researchInfrastructureId,
                                        Integer researchInfrastructureDocumentId,
                                        DocumentFileDTO proof);

    void deleteProof(Integer researchInfrastructureId, Integer researchInfrastructureDocumentId,
                     Integer proofId);

    List<ResearchInfrastructureDocumentResponseDTO> readForDocument(Integer documentId);

    ResearchInfrastructureDocumentResponseDTO addForDocument(Integer documentId,
                                                             ResearchInfrastructureDocumentDTO dto);

    void updateForDocument(Integer documentId, Integer researchInfrastructureDocumentId,
                           ResearchInfrastructureDocumentDTO dto);

    void deleteForDocument(Integer documentId, Integer researchInfrastructureDocumentId);
}
