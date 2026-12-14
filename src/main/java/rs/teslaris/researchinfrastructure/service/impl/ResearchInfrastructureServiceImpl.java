package rs.teslaris.researchinfrastructure.service.impl;

import jakarta.validation.ValidationException;
import java.util.HashSet;
import java.util.Objects;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rs.teslaris.core.annotation.Traceable;
import rs.teslaris.core.applicationevent.ResearchInfrastructureDeletedEvent;
import rs.teslaris.core.converter.commontypes.FlexibleDateConverter;
import rs.teslaris.core.converter.commontypes.GeoLocationConverter;
import rs.teslaris.core.converter.document.DocumentFileConverter;
import rs.teslaris.core.dto.document.DocumentFileDTO;
import rs.teslaris.core.dto.document.DocumentFileResponseDTO;
import rs.teslaris.core.model.commontypes.ApproveStatus;
import rs.teslaris.core.model.commontypes.FlexibleDate;
import rs.teslaris.core.model.commontypes.MultiLingualContent;
import rs.teslaris.core.model.document.DocumentFile;
import rs.teslaris.core.service.impl.JPAServiceImpl;
import rs.teslaris.core.service.interfaces.commontypes.MultilingualContentService;
import rs.teslaris.core.service.interfaces.commontypes.ResearchAreaService;
import rs.teslaris.core.service.interfaces.document.DocumentFileService;
import rs.teslaris.core.util.exceptionhandling.exception.DateRangeException;
import rs.teslaris.core.util.exceptionhandling.exception.NotFoundException;
import rs.teslaris.core.util.persistence.IdentifierUtil;
import rs.teslaris.core.util.search.StringUtil;
import rs.teslaris.core.util.visibility.PublicVisibility;
import rs.teslaris.researchinfrastructure.converter.ResearchInfrastructureConverter;
import rs.teslaris.researchinfrastructure.dto.ResearchInfrastructureDTO;
import rs.teslaris.researchinfrastructure.dto.ResearchInfrastructureResponseDTO;
import rs.teslaris.researchinfrastructure.indexmodel.ResearchInfrastructureIndex;
import rs.teslaris.researchinfrastructure.indexrepository.ResearchInfrastructureIndexRepository;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructure;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructureType;
import rs.teslaris.researchinfrastructure.repository.ResearchInfrastructureRepository;
import rs.teslaris.researchinfrastructure.repository.ResearchInfrastructureTypeRepository;
import rs.teslaris.researchinfrastructure.service.interfaces.ResearchInfrastructureService;

@Service
@RequiredArgsConstructor
@Transactional
@Traceable
public class ResearchInfrastructureServiceImpl extends JPAServiceImpl<ResearchInfrastructure>
    implements ResearchInfrastructureService {

    private final ResearchInfrastructureRepository researchInfrastructureRepository;

    private final ResearchInfrastructureTypeRepository researchInfrastructureTypeRepository;

    private final ResearchInfrastructureIndexRepository researchInfrastructureIndexRepository;

    private final MultilingualContentService multilingualContentService;

    private final ResearchAreaService researchAreaService;

    private final DocumentFileService documentFileService;

    private final ApplicationEventPublisher applicationEventPublisher;


    @Override
    protected JpaRepository<ResearchInfrastructure, Integer> getEntityRepository() {
        return researchInfrastructureRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public ResearchInfrastructureResponseDTO readResearchInfrastructure(
        Integer researchInfrastructureId) {
        return ResearchInfrastructureConverter.toResponseDTO(findOne(researchInfrastructureId));
    }

    @Override
    public ResearchInfrastructure createResearchInfrastructure(
        ResearchInfrastructureDTO researchInfrastructureDTO) {
        var researchInfrastructure = new ResearchInfrastructure();
        setCommonFields(researchInfrastructure, researchInfrastructureDTO);
        researchInfrastructure.setApproveStatus(ApproveStatus.APPROVED);

        var saved = save(researchInfrastructure);
        indexResearchInfrastructure(saved, new ResearchInfrastructureIndex());

        return saved;
    }

    @Override
    public void updateResearchInfrastructure(Integer researchInfrastructureId,
                                             ResearchInfrastructureDTO researchInfrastructureDTO) {
        var researchInfrastructure = findOne(researchInfrastructureId);
        clearCommonFields(researchInfrastructure);
        setCommonFields(researchInfrastructure, researchInfrastructureDTO);

        var saved = save(researchInfrastructure);
        indexResearchInfrastructure(saved,
            researchInfrastructureIndexRepository
                .findResearchInfrastructureIndexByDatabaseId(researchInfrastructureId)
                .orElse(new ResearchInfrastructureIndex()));
    }

    @Override
    public void deleteResearchInfrastructure(Integer researchInfrastructureId) {
        delete(researchInfrastructureId);
        applicationEventPublisher.publishEvent(
            new ResearchInfrastructureDeletedEvent(researchInfrastructureId));

        researchInfrastructureIndexRepository
            .findResearchInfrastructureIndexByDatabaseId(researchInfrastructureId)
            .ifPresent(researchInfrastructureIndexRepository::delete);
    }

    @Override
    public DocumentFileResponseDTO addFile(Integer researchInfrastructureId,
                                           DocumentFileDTO file) {
        var researchInfrastructure = findOne(researchInfrastructureId);
        var documentFile = documentFileService.saveNewDocument(file, false);
        researchInfrastructure.getFiles().add(documentFile);
        save(researchInfrastructure);

        return DocumentFileConverter.toDTO(documentFile);
    }

    @Override
    public DocumentFileResponseDTO updateFile(Integer researchInfrastructureId,
                                              DocumentFileDTO file) {
        findFile(findOne(researchInfrastructureId), file.getId());
        return documentFileService.editDocumentFile(file, false);
    }

    @Override
    public void deleteFile(Integer researchInfrastructureId, Integer documentFileId) {
        var researchInfrastructure = findOne(researchInfrastructureId);
        var documentFile = findFile(researchInfrastructure, documentFileId);
        researchInfrastructure.getFiles().remove(documentFile);
        save(researchInfrastructure);

        documentFileService.deleteDocumentFile(documentFile.getServerFilename());
    }

    private DocumentFile findFile(ResearchInfrastructure researchInfrastructure,
                                  Integer documentFileId) {
        return researchInfrastructure.getFiles().stream()
            .filter(file -> file.getId().equals(documentFileId))
            .findFirst()
            .orElseThrow(() -> new NotFoundException(
                "Research infrastructure file does not exist."));
    }

    private void clearCommonFields(ResearchInfrastructure researchInfrastructure) {
        researchInfrastructure.getName().clear();
        researchInfrastructure.getNameAbbreviation().clear();
        researchInfrastructure.getDescription().clear();
        researchInfrastructure.getKeywords().clear();
        researchInfrastructure.getResearchAreas().clear();
        researchInfrastructure.getUris().clear();
        researchInfrastructure.getTypes().clear();
        researchInfrastructure.getLocations().clear();
        researchInfrastructure.getAccessInformation().clear();
        researchInfrastructure.getModelDescription().clear();
        researchInfrastructure.getMeasuredVariables().clear();
    }

    private void setCommonFields(ResearchInfrastructure researchInfrastructure,
                                 ResearchInfrastructureDTO dto) {
        var dateCommissioned = FlexibleDateConverter.fromDTO(dto.getDateCommissioned());
        var dateDecommissioned = FlexibleDateConverter.fromDTO(dto.getDateDecommissioned());
        if (isBefore(dateDecommissioned, dateCommissioned)) {
            throw new DateRangeException(
                "researchInfrastructureDecommissionedBeforeCommissionedMessage");
        }

        var types = new HashSet<>(
            researchInfrastructureTypeRepository.findAllById(dto.getTypeIds()));
        if (types.size() != dto.getTypeIds().size()) {
            throw new NotFoundException("Research infrastructure type does not exist.");
        }
        if (types.stream().map(ResearchInfrastructureType::getKind)
            .anyMatch(kind -> !kind.equals(dto.getKind()))) {
            throw new ValidationException("researchInfrastructureTypeKindMismatchMessage");
        }

        researchInfrastructure.setInternalIdentifiers(dto.getInternalIdentifiers());
        researchInfrastructure.setOldIds(dto.getOldIds());
        researchInfrastructure.setMergedIds(dto.getMergedIds());

        researchInfrastructure.setName(
            multilingualContentService.getMultilingualContent(dto.getName()));
        researchInfrastructure.setNameAbbreviation(
            multilingualContentService.getMultilingualContent(dto.getNameAbbreviation()));
        researchInfrastructure.setDescription(
            multilingualContentService.getMultilingualContent(dto.getDescription()));
        researchInfrastructure.setKeywords(
            multilingualContentService.getMultilingualContent(dto.getKeywords()));

        researchInfrastructure.setResearchAreas(new HashSet<>(
            researchAreaService.getResearchAreasByIds(dto.getResearchAreasId().stream().toList())));
        IdentifierUtil.setUris(researchInfrastructure.getUris(), dto.getUris());
        researchInfrastructure.setKind(dto.getKind());
        researchInfrastructure.setTypes(types);

        researchInfrastructure.setLocations(dto.getLocations().stream()
            .map(GeoLocationConverter::fromDTO)
            .collect(Collectors.toSet()));
        researchInfrastructure.setAccessInformation(
            multilingualContentService.getMultilingualContent(dto.getAccessInformation()));

        researchInfrastructure.setManufacturerNames(dto.getManufacturerNames());
        researchInfrastructure.setModelName(dto.getModelName());
        researchInfrastructure.setModelDescription(
            multilingualContentService.getMultilingualContent(dto.getModelDescription()));
        researchInfrastructure.setMeasuredVariables(
            multilingualContentService.getMultilingualContent(dto.getMeasuredVariables()));
        researchInfrastructure.setDateCommissioned(dateCommissioned);
        researchInfrastructure.setDateDecommissioned(dateDecommissioned);
    }

    // Partial dates are compared only to the precision both of them have.
    private boolean isBefore(FlexibleDate date, FlexibleDate other) {
        if (!FlexibleDate.isDatePresentAndValid(date) ||
            !FlexibleDate.isDatePresentAndValid(other)) {
            return false;
        }

        if (!date.getYear().equals(other.getYear())) {
            return date.getYear() < other.getYear();
        }

        if (Objects.isNull(date.getMonth()) || Objects.isNull(other.getMonth()) ||
            !date.getMonth().equals(other.getMonth())) {
            return Objects.nonNull(date.getMonth()) && Objects.nonNull(other.getMonth()) &&
                date.getMonth() < other.getMonth();
        }

        return Objects.nonNull(date.getDay()) && Objects.nonNull(other.getDay()) &&
            date.getDay() < other.getDay();
    }

    private void indexResearchInfrastructure(ResearchInfrastructure researchInfrastructure,
                                             ResearchInfrastructureIndex index) {
        var srName = new StringBuilder();
        var otherName = new StringBuilder();
        multilingualContentService.buildLanguageStrings(srName, otherName,
            researchInfrastructure.getName(), true);
        fillMissingLanguage(srName, otherName);
        multilingualContentService.buildLanguageStrings(srName, otherName,
            researchInfrastructure.getNameAbbreviation(), false);
        StringUtil.removeTrailingDelimiters(srName, otherName);

        index.setDatabaseId(researchInfrastructure.getId());
        index.setNameSr(srName.toString());
        index.setNameSrSortable(index.getNameSr());
        index.setNameOther(otherName.toString());
        index.setNameOtherSortable(index.getNameOther());
        index.setKind(researchInfrastructure.getKind());

        var typeNames = new HashSet<MultiLingualContent>();
        researchInfrastructure.getTypes().forEach(type -> typeNames.addAll(type.getName()));
        var srTypes = new StringBuilder();
        var otherTypes = new StringBuilder();
        multilingualContentService.buildLanguageStrings(srTypes, otherTypes, typeNames, true);
        StringUtil.removeTrailingDelimiters(srTypes, otherTypes);

        index.setTypeIds(researchInfrastructure.getTypes().stream()
            .map(ResearchInfrastructureType::getId).toList());
        index.setTypeNamesSr(srTypes.toString());
        index.setTypeNamesOther(otherTypes.toString());

        index.setPersonIds(researchInfrastructure.getPersons().stream()
            .filter(contribution -> Objects.nonNull(contribution.getPerson()))
            .map(contribution -> contribution.getPerson().getId())
            .distinct().toList());
        index.setOrganisationUnitIds(researchInfrastructure.getOrganisations().stream()
            .filter(contribution -> Objects.nonNull(contribution.getOrganisationUnit()))
            .map(contribution -> contribution.getOrganisationUnit().getId())
            .distinct().toList());

        index.setIsPubliclyVisible(PublicVisibility.isPubliclyVisible(
            researchInfrastructure.getApproveStatus(),
            researchInfrastructure.getPublicationCandidate()));

        researchInfrastructureIndexRepository.save(index);
    }

    private void fillMissingLanguage(StringBuilder srContent, StringBuilder otherContent) {
        if (srContent.isEmpty() && !otherContent.isEmpty()) {
            srContent.append(otherContent);
        } else if (!srContent.isEmpty() && otherContent.isEmpty()) {
            otherContent.append(srContent);
        }
    }
}
