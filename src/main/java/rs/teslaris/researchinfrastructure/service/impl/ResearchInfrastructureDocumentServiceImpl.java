package rs.teslaris.researchinfrastructure.service.impl;

import jakarta.validation.ValidationException;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rs.teslaris.core.annotation.Traceable;
import rs.teslaris.core.converter.document.DocumentFileConverter;
import rs.teslaris.core.dto.document.DocumentFileDTO;
import rs.teslaris.core.dto.document.DocumentFileResponseDTO;
import rs.teslaris.core.indexmodel.DocumentPublicationIndex;
import rs.teslaris.core.indexrepository.DocumentPublicationIndexRepository;
import rs.teslaris.core.model.commontypes.ApproveStatus;
import rs.teslaris.core.model.document.DocumentFile;
import rs.teslaris.core.service.impl.JPAServiceImpl;
import rs.teslaris.core.service.interfaces.commontypes.MultilingualContentService;
import rs.teslaris.core.service.interfaces.document.DocumentFileService;
import rs.teslaris.core.service.interfaces.document.DocumentPublicationService;
import rs.teslaris.core.util.exceptionhandling.exception.NotFoundException;
import rs.teslaris.researchinfrastructure.converter.ResearchInfrastructureDocumentConverter;
import rs.teslaris.researchinfrastructure.dto.ResearchInfrastructureDocumentDTO;
import rs.teslaris.researchinfrastructure.dto.ResearchInfrastructureDocumentResponseDTO;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructureDocument;
import rs.teslaris.researchinfrastructure.repository.ResearchInfrastructureDocumentRepository;
import rs.teslaris.researchinfrastructure.service.interfaces.ResearchInfrastructureDocumentService;
import rs.teslaris.researchinfrastructure.service.interfaces.ResearchInfrastructureService;

@Service
@RequiredArgsConstructor
@Transactional
@Traceable
public class ResearchInfrastructureDocumentServiceImpl
    extends JPAServiceImpl<ResearchInfrastructureDocument>
    implements ResearchInfrastructureDocumentService {

    private final ResearchInfrastructureDocumentRepository
        researchInfrastructureDocumentRepository;

    private final ResearchInfrastructureService researchInfrastructureService;

    private final DocumentPublicationService documentPublicationService;

    private final DocumentPublicationIndexRepository documentPublicationIndexRepository;

    private final MultilingualContentService multilingualContentService;

    private final DocumentFileService documentFileService;


    @Override
    protected JpaRepository<ResearchInfrastructureDocument, Integer> getEntityRepository() {
        return researchInfrastructureDocumentRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public List<ResearchInfrastructureDocumentResponseDTO> readDocuments(
        Integer researchInfrastructureId) {
        var documents = researchInfrastructureDocumentRepository
            .findAllByResearchInfrastructureId(researchInfrastructureId).stream()
            .map(ResearchInfrastructureDocumentConverter::toResponseDTO)
            .toList();
        setDisplayFieldsFromIndex(documents);

        return documents;
    }

    @Override
    public ResearchInfrastructureDocumentResponseDTO addDocument(
        Integer researchInfrastructureId, ResearchInfrastructureDocumentDTO dto) {
        var document = new ResearchInfrastructureDocument();
        document.setResearchInfrastructure(
            researchInfrastructureService.findOne(researchInfrastructureId));
        document.setApproveStatus(ApproveStatus.APPROVED);
        setCommonFields(document, dto);

        var response = ResearchInfrastructureDocumentConverter.toResponseDTO(save(document));
        setDisplayFieldsFromIndex(List.of(response));

        return response;
    }

    @Override
    public void updateDocument(Integer researchInfrastructureId,
                               Integer researchInfrastructureDocumentId,
                               ResearchInfrastructureDocumentDTO dto) {
        var document =
            findOwnDocument(researchInfrastructureId, researchInfrastructureDocumentId);
        document.getRelationDescription().clear();
        setCommonFields(document, dto);

        save(document);
    }

    @Override
    public void deleteDocument(Integer researchInfrastructureId,
                               Integer researchInfrastructureDocumentId) {
        findOwnDocument(researchInfrastructureId, researchInfrastructureDocumentId);
        delete(researchInfrastructureDocumentId);
    }

    @Override
    public DocumentFileResponseDTO addProof(Integer researchInfrastructureId,
                                            Integer researchInfrastructureDocumentId,
                                            DocumentFileDTO proof) {
        var document =
            findOwnDocument(researchInfrastructureId, researchInfrastructureDocumentId);
        var documentFile = documentFileService.saveNewDocument(proof, false);
        document.getProofs().add(documentFile);
        save(document);

        return DocumentFileConverter.toDTO(documentFile);
    }

    @Override
    public DocumentFileResponseDTO updateProof(Integer researchInfrastructureId,
                                               Integer researchInfrastructureDocumentId,
                                               DocumentFileDTO proof) {
        findProof(findOwnDocument(researchInfrastructureId, researchInfrastructureDocumentId),
            proof.getId());
        return documentFileService.editDocumentFile(proof, false);
    }

    @Override
    public void deleteProof(Integer researchInfrastructureId,
                            Integer researchInfrastructureDocumentId, Integer proofId) {
        var document =
            findOwnDocument(researchInfrastructureId, researchInfrastructureDocumentId);
        var documentFile = findProof(document, proofId);
        document.getProofs().remove(documentFile);
        save(document);

        documentFileService.deleteDocumentFile(documentFile.getServerFilename());
    }

    @Override
    @Transactional(readOnly = true)
    public List<ResearchInfrastructureDocumentResponseDTO> readForDocument(Integer documentId) {
        return researchInfrastructureDocumentRepository.findAllByDocumentId(documentId).stream()
            .map(ResearchInfrastructureDocumentConverter::toResponseDTO)
            .toList();
    }

    @Override
    public ResearchInfrastructureDocumentResponseDTO addForDocument(
        Integer documentId, ResearchInfrastructureDocumentDTO dto) {
        dto.setDocumentId(documentId);
        return addDocument(requireResearchInfrastructure(dto), dto);
    }

    @Override
    public void updateForDocument(Integer documentId, Integer researchInfrastructureDocumentId,
                                  ResearchInfrastructureDocumentDTO dto) {
        var document = findOwnDocumentForDocument(documentId, researchInfrastructureDocumentId);
        dto.setDocumentId(documentId);
        document.setResearchInfrastructure(
            researchInfrastructureService.findOne(requireResearchInfrastructure(dto)));
        document.getRelationDescription().clear();
        setCommonFields(document, dto);

        save(document);
    }

    @Override
    public void deleteForDocument(Integer documentId, Integer researchInfrastructureDocumentId) {
        findOwnDocumentForDocument(documentId, researchInfrastructureDocumentId);
        delete(researchInfrastructureDocumentId);
    }

    private ResearchInfrastructureDocument findOwnDocument(
        Integer researchInfrastructureId, Integer researchInfrastructureDocumentId) {
        var document = findOne(researchInfrastructureDocumentId);
        if (!document.getResearchInfrastructure().getId().equals(researchInfrastructureId)) {
            throw new NotFoundException("Research infrastructure document does not exist.");
        }

        return document;
    }

    private ResearchInfrastructureDocument findOwnDocumentForDocument(
        Integer documentId, Integer researchInfrastructureDocumentId) {
        var document = findOne(researchInfrastructureDocumentId);
        if (!document.getDocument().getId().equals(documentId)) {
            throw new NotFoundException("Research infrastructure document does not exist.");
        }

        return document;
    }

    private Integer requireResearchInfrastructure(ResearchInfrastructureDocumentDTO dto) {
        if (Objects.isNull(dto.getResearchInfrastructureId())) {
            throw new ValidationException("researchInfrastructureRequiredMessage");
        }

        return dto.getResearchInfrastructureId();
    }

    private DocumentFile findProof(ResearchInfrastructureDocument document, Integer proofId) {
        return document.getProofs().stream()
            .filter(proof -> proof.getId().equals(proofId))
            .findFirst()
            .orElseThrow(() -> new NotFoundException(
                "Research infrastructure document proof does not exist."));
    }

    private void setCommonFields(ResearchInfrastructureDocument document,
                                 ResearchInfrastructureDocumentDTO dto) {
        document.setDocument(documentPublicationService.findOne(dto.getDocumentId()));
        document.setRelationType(dto.getRelationType());
        document.setRelationDescription(
            multilingualContentService.getMultilingualContent(dto.getRelationDescription()));
    }

    private void setDisplayFieldsFromIndex(
        List<ResearchInfrastructureDocumentResponseDTO> documents) {
        var documentIds = documents.stream()
            .map(ResearchInfrastructureDocumentResponseDTO::getDocumentId).distinct().toList();
        if (documentIds.isEmpty()) {
            return;
        }

        var indexes = documentPublicationIndexRepository
            .findDocumentPublicationIndexByDatabaseIdIn(documentIds,
                PageRequest.of(0, documentIds.size()))
            .getContent().stream()
            .collect(Collectors.toMap(DocumentPublicationIndex::getDatabaseId, index -> index,
                (first, second) -> first));

        documents.forEach(document -> {
            var index = indexes.get(document.getDocumentId());
            if (Objects.nonNull(index)) {
                document.setDocumentTitleSr(index.getTitleSr());
                document.setDocumentTitleOther(index.getTitleOther());
                document.setDocumentType(index.getType());
            }
        });
    }
}
