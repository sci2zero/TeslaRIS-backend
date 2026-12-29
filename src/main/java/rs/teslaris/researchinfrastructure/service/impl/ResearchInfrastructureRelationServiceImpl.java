package rs.teslaris.researchinfrastructure.service.impl;

import jakarta.validation.ValidationException;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rs.teslaris.core.annotation.Traceable;
import rs.teslaris.core.converter.commontypes.FlexibleDateConverter;
import rs.teslaris.core.converter.document.DocumentFileConverter;
import rs.teslaris.core.dto.document.DocumentFileDTO;
import rs.teslaris.core.dto.document.DocumentFileResponseDTO;
import rs.teslaris.core.model.commontypes.ApproveStatus;
import rs.teslaris.core.model.commontypes.FlexibleDate;
import rs.teslaris.core.model.document.DocumentFile;
import rs.teslaris.core.service.impl.JPAServiceImpl;
import rs.teslaris.core.service.interfaces.commontypes.MultilingualContentService;
import rs.teslaris.core.service.interfaces.document.DocumentFileService;
import rs.teslaris.core.util.exceptionhandling.exception.DateRangeException;
import rs.teslaris.core.util.exceptionhandling.exception.NotFoundException;
import rs.teslaris.researchinfrastructure.converter.ResearchInfrastructureRelationConverter;
import rs.teslaris.researchinfrastructure.dto.ResearchInfrastructureRelationDTO;
import rs.teslaris.researchinfrastructure.dto.ResearchInfrastructureRelationResponseDTO;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructureRelation;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructureRelationType;
import rs.teslaris.researchinfrastructure.repository.ResearchInfrastructureRelationRepository;
import rs.teslaris.researchinfrastructure.service.interfaces.ResearchInfrastructureRelationService;
import rs.teslaris.researchinfrastructure.service.interfaces.ResearchInfrastructureService;

@Service
@RequiredArgsConstructor
@Transactional
@Traceable
public class ResearchInfrastructureRelationServiceImpl
    extends JPAServiceImpl<ResearchInfrastructureRelation>
    implements ResearchInfrastructureRelationService {

    private final ResearchInfrastructureRelationRepository
        researchInfrastructureRelationRepository;

    private final ResearchInfrastructureService researchInfrastructureService;

    private final MultilingualContentService multilingualContentService;

    private final DocumentFileService documentFileService;


    @Override
    protected JpaRepository<ResearchInfrastructureRelation, Integer> getEntityRepository() {
        return researchInfrastructureRelationRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public List<ResearchInfrastructureRelationResponseDTO> readRelations(
        Integer researchInfrastructureId) {
        return researchInfrastructureRelationRepository.findAllByResearchInfrastructureId(
                researchInfrastructureId).stream()
            .map(relation -> ResearchInfrastructureRelationConverter.toResponseDTO(relation,
                researchInfrastructureId))
            .toList();
    }

    @Override
    public ResearchInfrastructureRelationResponseDTO addRelation(
        Integer researchInfrastructureId, ResearchInfrastructureRelationDTO dto) {
        var relation = new ResearchInfrastructureRelation();
        relation.setSourceResearchInfrastructure(
            researchInfrastructureService.findOne(researchInfrastructureId));
        relation.setApproveStatus(ApproveStatus.APPROVED);
        setCommonFields(relation, dto);

        return ResearchInfrastructureRelationConverter.toResponseDTO(save(relation),
            researchInfrastructureId);
    }

    @Override
    public void updateRelation(Integer researchInfrastructureId, Integer relationId,
                               ResearchInfrastructureRelationDTO dto) {
        var relation = findOwnRelation(researchInfrastructureId, relationId);
        relation.getRelationDescription().clear();
        setCommonFields(relation, dto);

        save(relation);
    }

    @Override
    public void deleteRelation(Integer researchInfrastructureId, Integer relationId) {
        findOwnRelation(researchInfrastructureId, relationId);
        delete(relationId);
    }

    @Override
    public DocumentFileResponseDTO addProof(Integer researchInfrastructureId, Integer relationId,
                                            DocumentFileDTO proof) {
        var relation = findOwnRelation(researchInfrastructureId, relationId);
        var documentFile = documentFileService.saveNewDocument(proof, false);
        relation.getProofs().add(documentFile);
        save(relation);

        return DocumentFileConverter.toDTO(documentFile);
    }

    @Override
    public DocumentFileResponseDTO updateProof(Integer researchInfrastructureId,
                                               Integer relationId, DocumentFileDTO proof) {
        findProof(findOwnRelation(researchInfrastructureId, relationId), proof.getId());
        return documentFileService.editDocumentFile(proof, false);
    }

    @Override
    public void deleteProof(Integer researchInfrastructureId, Integer relationId,
                            Integer proofId) {
        var relation = findOwnRelation(researchInfrastructureId, relationId);
        var documentFile = findProof(relation, proofId);
        relation.getProofs().remove(documentFile);
        save(relation);

        documentFileService.deleteDocumentFile(documentFile.getServerFilename());
    }

    private DocumentFile findProof(ResearchInfrastructureRelation relation, Integer proofId) {
        return relation.getProofs().stream()
            .filter(proof -> proof.getId().equals(proofId))
            .findFirst()
            .orElseThrow(() -> new NotFoundException(
                "Research infrastructure relation proof does not exist."));
    }

    // Only the source owns the relation, the target just displays it.
    private ResearchInfrastructureRelation findOwnRelation(Integer researchInfrastructureId,
                                                           Integer relationId) {
        var relation = findOne(relationId);
        if (!relation.getSourceResearchInfrastructure().getId()
            .equals(researchInfrastructureId)) {
            throw new NotFoundException("Research infrastructure relation does not exist.");
        }

        return relation;
    }

    private void setCommonFields(ResearchInfrastructureRelation relation,
                                 ResearchInfrastructureRelationDTO dto) {
        var source = relation.getSourceResearchInfrastructure();
        if (source.getId().equals(dto.getTargetResearchInfrastructureId())) {
            throw new ValidationException("researchInfrastructureRelationSelfLinkMessage");
        }

        var target = researchInfrastructureService.findOne(
            dto.getTargetResearchInfrastructureId());
        if (!dto.getRelationType().allows(source.getKind(), target.getKind())) {
            throw new ValidationException("researchInfrastructureRelationKindNotAllowedMessage");
        }

        var dateFrom = FlexibleDateConverter.fromDTO(dto.getDateFrom());
        var dateTo = FlexibleDateConverter.fromDTO(dto.getDateTo());
        if (!FlexibleDate.isRangeOrdered(dateFrom, dateTo)) {
            throw new DateRangeException(
                "researchInfrastructureRelationEndBeforeStartMessage");
        }

        if (dto.getRelationType().equals(ResearchInfrastructureRelationType.PART_OF) &&
            isPartOf(target.getId(), source.getId())) {
            throw new ValidationException("researchInfrastructureRelationCycleMessage");
        }

        relation.setRelationType(dto.getRelationType());
        relation.setTargetResearchInfrastructure(target);
        relation.setDateFrom(dateFrom);
        relation.setDateTo(dateTo);
        relation.setRelationDescription(
            multilingualContentService.getMultilingualContent(dto.getRelationDescription()));
    }

    // Direct or indirect.
    private boolean isPartOf(Integer partId, Integer wholeId) {
        var visited = new HashSet<Integer>();
        var current = Set.of(partId);

        while (!current.isEmpty()) {
            if (current.contains(wholeId)) {
                return true;
            }

            visited.addAll(current);
            current = researchInfrastructureRelationRepository
                .findPartOfRelationsBySourceIds(current).stream()
                .map(relation -> relation.getTargetResearchInfrastructure().getId())
                .filter(id -> !visited.contains(id))
                .collect(Collectors.toSet());
        }

        return false;
    }
}
