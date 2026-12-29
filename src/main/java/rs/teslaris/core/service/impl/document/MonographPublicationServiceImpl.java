package rs.teslaris.core.service.impl.document;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rs.teslaris.core.annotation.Traceable;
import rs.teslaris.core.applicationevent.ReindexExternalIndicatorsEvent;
import rs.teslaris.core.applicationevent.RevisionCreateEvent;
import rs.teslaris.core.applicationevent.RevisionType;
import rs.teslaris.core.converter.commontypes.FlexibleDateConverter;
import rs.teslaris.core.converter.document.MonographPublicationConverter;
import rs.teslaris.core.dto.document.MonographPublicationDTO;
import rs.teslaris.core.indexmodel.DocumentPublicationIndex;
import rs.teslaris.core.indexmodel.DocumentPublicationType;
import rs.teslaris.core.indexrepository.DocumentPublicationIndexRepository;
import rs.teslaris.core.model.commontypes.ApproveStatus;
import rs.teslaris.core.model.document.MonographPublication;
import rs.teslaris.core.model.document.MonographType;
import rs.teslaris.core.repository.document.DocumentRepository;
import rs.teslaris.core.repository.document.MonographPublicationRepository;
import rs.teslaris.core.repository.institution.CommissionRepository;
import rs.teslaris.core.repository.person.InvolvementRepository;
import rs.teslaris.core.service.impl.document.cruddelegate.MonographPublicationJPAServiceImpl;
import rs.teslaris.core.service.interfaces.classification.AssessmentGroupResolver;
import rs.teslaris.core.service.interfaces.commontypes.CountryService;
import rs.teslaris.core.service.interfaces.commontypes.CrisContextInformationService;
import rs.teslaris.core.service.interfaces.commontypes.MultilingualContentService;
import rs.teslaris.core.service.interfaces.commontypes.ResearchAreaService;
import rs.teslaris.core.service.interfaces.commontypes.SearchService;
import rs.teslaris.core.service.interfaces.document.CitationService;
import rs.teslaris.core.service.interfaces.document.DocumentFileService;
import rs.teslaris.core.service.interfaces.document.DocumentLookupService;
import rs.teslaris.core.service.interfaces.document.EventService;
import rs.teslaris.core.service.interfaces.document.MonographPublicationService;
import rs.teslaris.core.service.interfaces.document.MonographService;
import rs.teslaris.core.service.interfaces.institution.OrganisationUnitAssociationConfigurationService;
import rs.teslaris.core.service.interfaces.institution.OrganisationUnitService;
import rs.teslaris.core.service.interfaces.institution.OrganisationUnitTrustConfigurationService;
import rs.teslaris.core.service.interfaces.person.PersonContributionService;
import rs.teslaris.core.util.exceptionhandling.exception.NotFoundException;
import rs.teslaris.core.util.functional.FunctionalUtil;
import rs.teslaris.core.util.language.LanguageAbbreviations;
import rs.teslaris.core.util.migration.MigrationContext;
import rs.teslaris.core.util.reindex.ReindexResumeState;
import rs.teslaris.core.util.restoration.RestorationSupport;
import rs.teslaris.core.util.search.ExpressionTransformer;
import rs.teslaris.core.util.search.SearchFieldsLoader;
import rs.teslaris.core.util.session.SessionUtil;
import rs.teslaris.core.util.visibility.PublicVisibility;

@Service
@Traceable
@Slf4j
public class MonographPublicationServiceImpl extends DocumentPublicationServiceImpl implements
    MonographPublicationService {

    private final MonographPublicationJPAServiceImpl monographPublicationJPAService;

    private final MonographService monographService;

    private final MonographPublicationRepository monographPublicationRepository;


    @Autowired
    public MonographPublicationServiceImpl(MultilingualContentService multilingualContentService,
                                           DocumentPublicationIndexRepository documentPublicationIndexRepository,
                                           SearchService<DocumentPublicationIndex> searchService,
                                           OrganisationUnitService organisationUnitService,
                                           DocumentRepository documentRepository,
                                           DocumentFileService documentFileService,
                                           CitationService citationService,
                                           ApplicationEventPublisher applicationEventPublisher,
                                           CrisContextInformationService crisContextInformationService,
                                           PersonContributionService personContributionService,
                                           ExpressionTransformer expressionTransformer,
                                           EventService eventService,
                                           CommissionRepository commissionRepository,
                                           SearchFieldsLoader searchFieldsLoader,
                                           OrganisationUnitTrustConfigurationService organisationUnitTrustConfigurationService,
                                           InvolvementRepository involvementRepository,
                                           OrganisationUnitAssociationConfigurationService organisationUnitAssociationConfigurationService,
                                           DocumentLookupService documentLookupService,
                                           CountryService countryService,
                                           AssessmentGroupResolver assessmentGroupResolver,
                                           ResearchAreaService researchAreaService,
                                           MonographPublicationJPAServiceImpl monographPublicationJPAService,
                                           MonographService monographService,
                                           MonographPublicationRepository monographPublicationRepository) {
        super(multilingualContentService, documentPublicationIndexRepository, searchService,
            organisationUnitService, documentRepository, documentFileService, citationService,
            applicationEventPublisher, crisContextInformationService, personContributionService,
            expressionTransformer, eventService, commissionRepository, searchFieldsLoader,
            organisationUnitTrustConfigurationService, involvementRepository,
            organisationUnitAssociationConfigurationService, documentLookupService, countryService,
            assessmentGroupResolver, researchAreaService);
        this.monographPublicationJPAService = monographPublicationJPAService;
        this.monographService = monographService;
        this.monographPublicationRepository = monographPublicationRepository;
    }

    @Override
    @Transactional
    public MonographPublication findMonographPublicationById(Integer monographPublicationId) {
        return monographPublicationJPAService.findOne(monographPublicationId);
    }

    @Override
    @Transactional
    public MonographPublicationDTO readMonographPublicationByOldId(Integer oldId) {
        var monographPublication =
            monographPublicationRepository.findMonographPublicationByOldIdsContains(oldId);
        if (monographPublication.isEmpty() || (!SessionUtil.isUserLoggedIn() &&
            !PublicVisibility.isPubliclyVisible(monographPublication.get()))) {
            throw new NotFoundException("Document with given id does not exist.");
        }

        return MonographPublicationConverter.toDTO(monographPublication.get());
    }

    @Override
    @Transactional(readOnly = true)
    public MonographPublicationDTO readMonographPublicationById(Integer monographPublicationId) {
        MonographPublication monographPublication;
        try {
            monographPublication = monographPublicationJPAService.findOne(monographPublicationId);
        } catch (NotFoundException e) {
            log.info(
                "Trying to read non-existent MONOGRAPH_PUBLICATION with ID {}. Clearing index.",
                monographPublicationId);
            this.clearIndexWhenFailedRead(monographPublicationId,
                DocumentPublicationType.MONOGRAPH_PUBLICATION);
            throw e;
        }

        if (!SessionUtil.isUserLoggedIn() &&
            !PublicVisibility.isPubliclyVisible(monographPublication)) {
            throw new NotFoundException(
                "Monograph with ID " + monographPublicationId + " does not exist.");
        }

        return MonographPublicationConverter.toDTO(monographPublication);
    }

    @Override
    @Transactional
    public MonographPublication createMonographPublication(
        MonographPublicationDTO monographPublicationDTO, Boolean index) {
        var newMonographPublication = new MonographPublication();

        setCommonFields(newMonographPublication, monographPublicationDTO, new HashSet<>());
        setMonographPublicationRelatedFields(newMonographPublication, monographPublicationDTO);

        newMonographPublication.setApproveStatus((newMonographPublication.getIsMetadataValid() &&
            newMonographPublication.getAreFilesValid()) ? ApproveStatus.APPROVED :
            ApproveStatus.REQUESTED);

        var savedMonographPublication =
            monographPublicationJPAService.save(newMonographPublication);

        if (!MigrationContext.isActive()) {
            applicationEventPublisher.publishEvent(
                new RevisionCreateEvent(
                    DocumentPublicationType.MONOGRAPH_PUBLICATION.name(),
                    savedMonographPublication.getId(),
                    null,
                    MonographPublicationConverter.toDTO(savedMonographPublication),
                    RevisionType.CREATE
                )
            );
        }

        if (index) {
            indexMonographPublication(savedMonographPublication, new DocumentPublicationIndex());
        }

        sendNotifications(savedMonographPublication, Collections.emptySet());

        return savedMonographPublication;
    }

    @Override
    @Transactional
    public List<DocumentPublicationIndex> findAuthorsPublicationsForMonograph(Integer monographId,
                                                                              Integer authorId) {
        return documentPublicationIndexRepository.findByTypeAndMonographIdAndAuthorIds(
            DocumentPublicationType.MONOGRAPH_PUBLICATION.name(), monographId, authorId);
    }

    @Override
    @Transactional
    public Page<DocumentPublicationIndex> findAllPublicationsForMonograph(Integer monographId,
                                                                          Pageable pageable) {
        if (!SessionUtil.isUserLoggedIn()) {
            return documentPublicationIndexRepository
                .findByTypeAndMonographIdAndIsPubliclyVisibleTrue(
                    DocumentPublicationType.MONOGRAPH_PUBLICATION.name(), monographId, pageable);
        }

        return documentPublicationIndexRepository.findByTypeAndMonographId(
            DocumentPublicationType.MONOGRAPH_PUBLICATION.name(), monographId, pageable);
    }

    @Override
    @Transactional
    public void editMonographPublication(Integer monographPublicationId,
                                         MonographPublicationDTO monographPublicationDTO) {
        var monographPublicationToUpdate =
            monographPublicationJPAService.findOne(monographPublicationId);

        if (!MigrationContext.isActive()) {
            applicationEventPublisher.publishEvent(
                new RevisionCreateEvent(
                    DocumentPublicationType.MONOGRAPH_PUBLICATION.name(),
                    monographPublicationId,
                    MonographPublicationConverter.toDTO(monographPublicationToUpdate),
                    monographPublicationDTO,
                    RevisionType.UPDATE
                )
            );
        }

        var oldContributorIds = clearCommonFields(monographPublicationToUpdate);
        setCommonFields(monographPublicationToUpdate, monographPublicationDTO, oldContributorIds);
        setMonographPublicationRelatedFields(monographPublicationToUpdate, monographPublicationDTO);

        var monographPublicationIndex =
            findDocumentPublicationIndexByDatabaseId(monographPublicationId);
        indexMonographPublication(monographPublicationToUpdate, monographPublicationIndex);

        monographPublicationJPAService.save(monographPublicationToUpdate);

        sendNotifications(monographPublicationToUpdate, oldContributorIds);
    }

    @Override
    @Transactional
    public void deleteMonographPublication(Integer monographPublicationId) {
        var publicationToDelete = monographPublicationJPAService.findOne(monographPublicationId);

        updateIndexedPersonContributions(publicationToDelete);

        monographPublicationJPAService.delete(publicationToDelete.getId());
        documentRepository.deleteDocumentContributions(monographPublicationId);

        documentPublicationIndexRepository.delete(
            findDocumentPublicationIndexByDatabaseId(monographPublicationId));
    }

    @Override
    @Transactional(readOnly = true)
    public void reindexMonographPublications(ReindexResumeState resumeState) {
        // Super service does the initial deletion

        FunctionalUtil.processAllPages(
            100,
            Sort.by(Sort.Direction.ASC, "id"),
            monographPublicationJPAService::findAll,
            monographPublication -> {
                if (resumeState.isIndexed(monographPublication.getId())) {
                    return;
                }

                var index =
                    indexMonographPublication(monographPublication, new DocumentPublicationIndex());
                applicationEventPublisher.publishEvent(new ReindexExternalIndicatorsEvent(index));
            }
        );
    }

    private void setMonographPublicationRelatedFields(MonographPublication monographPublication,
                                                      MonographPublicationDTO monographPublicationDTO) {
        monographPublication.setMonographPublicationType(
            monographPublicationDTO.getMonographPublicationType());
        monographPublication.setStartPage(monographPublicationDTO.getStartPage());
        monographPublication.setEndPage(monographPublicationDTO.getEndPage());
        monographPublication.setNumberOfPages(monographPublicationDTO.getNumberOfPages());
        monographPublication.setArticleNumber(monographPublicationDTO.getArticleNumber());

        RestorationSupport.requireExists(monographPublicationDTO.getMonographId(),
            monographService, "monographId");

        var monograph =
            monographService.findMonographById(monographPublicationDTO.getMonographId());

        if (!monograph.getMonographType().equals(MonographType.EDITED_BOOK)) {
            throw new NotFoundException("Edited Book monograph with given ID does not exist.");
        }

        monographPublication.setMonograph(monograph);
        monographPublication.setDocumentDate(
            Objects.nonNull(monograph.getDocumentDate()) ? monograph.getDocumentDate() :
                FlexibleDateConverter.fromDTO(monographPublicationDTO.getDocumentDate()));

        monographPublication.setSection(multilingualContentService.getMultilingualContent(
            monographPublicationDTO.getSection()));
    }

    @Override
    @Transactional(readOnly = true)
    public DocumentPublicationIndex indexMonographPublication(
        MonographPublication monographPublication,
        DocumentPublicationIndex index) {
        var monographIds = new ArrayList<>(List.of(monographPublication.getMonograph().getId()));
        if (Objects.nonNull(index.getMonographId()) &&
            !monographIds.contains(index.getMonographId())) {
            monographIds.add(index.getMonographId());
        }

        indexCommonFields(monographPublication, index);

        index.setType(DocumentPublicationType.MONOGRAPH_PUBLICATION.name());

        if (Objects.nonNull(monographPublication.getMonographPublicationType())) {
            index.setPublicationType(monographPublication.getMonographPublicationType().name());
        }

        index.setMonographId(monographPublication.getMonograph().getId());
        index.setNumberOfPages(monographPublication.getNumberOfPages());
        calculateNumberOfPages(monographPublication, index);

        index.setApa(
            citationService.craftCitationInGivenStyle("apa", index, LanguageAbbreviations.ENGLISH));
        documentPublicationIndexRepository.save(index);

        monographIds.forEach(
            monographId ->
                documentPublicationIndexRepository.findDocumentPublicationIndexByDatabaseId(
                        monographId)
                    .ifPresent(monographIndex -> {
                        monographIndex.setHasPublications(Objects.nonNull(monographId) &&
                            (documentPublicationIndexRepository
                                .countByMonographId(monographId) > 0));

                        documentPublicationIndexRepository.save(monographIndex);
                    }));

        return index;
    }

    @Override
    @Transactional
    public void indexMonographPublication(MonographPublication monographPublication) {
        indexMonographPublication(monographPublication,
            documentPublicationIndexRepository.findDocumentPublicationIndexByDatabaseId(
                monographPublication.getId()).orElse(new DocumentPublicationIndex()));
    }
}
