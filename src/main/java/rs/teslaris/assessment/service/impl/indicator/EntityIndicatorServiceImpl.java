package rs.teslaris.assessment.service.impl.indicator;

import java.time.LocalDateTime;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Primary;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rs.teslaris.assessment.dto.indicator.EntityIndicatorDTO;
import rs.teslaris.assessment.model.indicator.EntityIndicator;
import rs.teslaris.assessment.model.indicator.EntityIndicatorSource;
import rs.teslaris.assessment.repository.indicator.EntityIndicatorRepository;
import rs.teslaris.assessment.service.interfaces.indicator.EntityIndicatorService;
import rs.teslaris.assessment.service.interfaces.indicator.IndicatorService;
import rs.teslaris.core.converter.commontypes.FlexibleDateConverter;
import rs.teslaris.core.converter.document.DocumentFileConverter;
import rs.teslaris.core.dto.document.DocumentFileDTO;
import rs.teslaris.core.dto.document.DocumentFileResponseDTO;
import rs.teslaris.core.model.document.AccessRights;
import rs.teslaris.core.service.impl.JPAServiceImpl;
import rs.teslaris.core.service.interfaces.document.DocumentFileService;
import rs.teslaris.core.util.exceptionhandling.exception.CantEditException;

@Service
@Primary
@RequiredArgsConstructor
public class EntityIndicatorServiceImpl extends JPAServiceImpl<EntityIndicator> implements
    EntityIndicatorService {

    protected final IndicatorService indicatorService;

    private final EntityIndicatorRepository entityIndicatorRepository;

    private final DocumentFileService documentFileService;


    @Override
    @Transactional(readOnly = true)
    public EntityIndicator findByUserId(Integer userId) {
        return entityIndicatorRepository.findByUserId(userId);
    }

    @Override
    @Transactional(readOnly = true)
    public boolean isUserTheOwnerOfEntityIndicator(Integer userId, Integer entityIndicatorId) {
        return entityIndicatorRepository.isUserTheOwnerOfEntityIndicator(userId, entityIndicatorId);
    }

    @Override
    @Transactional
    public DocumentFileResponseDTO addEntityIndicatorProof(DocumentFileDTO proof,
                                                           Integer entityIndicatorId) {
        var entityIndicator = findOne(entityIndicatorId);
        proof.setAccessRights(AccessRights.COMMISSION_ONLY);
        var documentFile = documentFileService.saveNewDocument(proof, false);
        entityIndicator.getProofs().add(documentFile);

        save(entityIndicator);

        return DocumentFileConverter.toDTO(documentFile);
    }

    @Override
    @Transactional
    public DocumentFileResponseDTO updateEntityIndicatorProof(DocumentFileDTO updatedProof) {
        updatedProof.setAccessRights(AccessRights.COMMISSION_ONLY);
        return documentFileService.editDocumentFile(updatedProof, false);
    }

    @Override
    @Transactional
    public void deleteEntityIndicatorProof(Integer entityIndicatorId, Integer proofId) {
        var documentFile = documentFileService.findOne(proofId);
        var entityIndicator = findOne(entityIndicatorId);
        entityIndicator.getProofs().remove(documentFile);

        documentFileService.delete(proofId);
        save(entityIndicator);
    }

    @Override
    @Transactional
    public void deleteEntityIndicator(Integer entityIndicatorId) {
        // TODO: Do we need any reference constraint checks here
        entityIndicatorRepository.delete(findOne(entityIndicatorId));
    }

    @Override
    protected JpaRepository<EntityIndicator, Integer> getEntityRepository() {
        return entityIndicatorRepository;
    }

    protected void setCommonFields(EntityIndicator entityIndicator,
                                   EntityIndicatorDTO entityIndicatorDTO) {
        if (Objects.nonNull(entityIndicator.getSource()) &&
            !entityIndicator.getSource().equals(EntityIndicatorSource.MANUAL)) {
            throw new CantEditException(
                "Only manually entered indicators are editable.");
        }

        entityIndicator.setTimestamp(LocalDateTime.now());
        entityIndicator.setSource(EntityIndicatorSource.MANUAL);

        entityIndicator.setNumericValue(entityIndicatorDTO.getNumericValue());
        entityIndicator.setBooleanValue(entityIndicatorDTO.getBooleanValue());
        entityIndicator.setTextualValue(entityIndicatorDTO.getTextualValue());
        entityIndicator.setDateFrom(
            FlexibleDateConverter.fromDTONullable(entityIndicatorDTO.getDateFrom()));
        entityIndicator.setDateTo(
            FlexibleDateConverter.fromDTONullable(entityIndicatorDTO.getDateTo()));

        entityIndicator.setIndicator(indicatorService.findOne(entityIndicatorDTO.getIndicatorId()));
    }
}
