package rs.teslaris.core.service.impl.document;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rs.teslaris.core.annotation.Traceable;
import rs.teslaris.core.applicationevent.ReassessEntityEvent;
import rs.teslaris.core.applicationevent.ReindexExternalIndicatorsEvent;
import rs.teslaris.core.applicationevent.RevisionCreateEvent;
import rs.teslaris.core.applicationevent.RevisionType;
import rs.teslaris.core.converter.commontypes.FlexibleDateConverter;
import rs.teslaris.core.converter.commontypes.MultilingualContentConverter;
import rs.teslaris.core.converter.document.ProceedingsPublicationConverter;
import rs.teslaris.core.dto.document.ProceedingsPublicationDTO;
import rs.teslaris.core.dto.document.ProceedingsPublicationResponseDTO;
import rs.teslaris.core.indexmodel.DocumentPublicationIndex;
import rs.teslaris.core.indexmodel.DocumentPublicationType;
import rs.teslaris.core.indexrepository.DocumentPublicationIndexRepository;
import rs.teslaris.core.indexrepository.JournalIndexRepository;
import rs.teslaris.core.model.commontypes.FlexibleDate;
import rs.teslaris.core.model.document.ProceedingsPublication;
import rs.teslaris.core.model.document.PublicationStatus;
import rs.teslaris.core.repository.document.DocumentRepository;
import rs.teslaris.core.repository.document.JournalPublicationRepository;
import rs.teslaris.core.repository.document.ProceedingsPublicationRepository;
import rs.teslaris.core.repository.institution.CommissionRepository;
import rs.teslaris.core.repository.person.InvolvementRepository;
import rs.teslaris.core.service.impl.document.cruddelegate.ProceedingPublicationJPAServiceImpl;
import rs.teslaris.core.service.interfaces.classification.AssessmentGroupResolver;
import rs.teslaris.core.service.interfaces.commontypes.CountryService;
import rs.teslaris.core.service.interfaces.commontypes.CrisContextInformationService;
import rs.teslaris.core.service.interfaces.commontypes.MultilingualContentService;
import rs.teslaris.core.service.interfaces.commontypes.ResearchAreaService;
import rs.teslaris.core.service.interfaces.commontypes.SearchService;
import rs.teslaris.core.service.interfaces.document.CitationService;
import rs.teslaris.core.service.interfaces.document.ConferenceService;
import rs.teslaris.core.service.interfaces.document.DocumentFileService;
import rs.teslaris.core.service.interfaces.document.DocumentLookupService;
import rs.teslaris.core.service.interfaces.document.EventService;
import rs.teslaris.core.service.interfaces.document.ProceedingsPublicationService;
import rs.teslaris.core.service.interfaces.document.ProceedingsService;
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
public class ProceedingsPublicationServiceImpl extends DocumentPublicationServiceImpl
    implements ProceedingsPublicationService {

    private final ProceedingPublicationJPAServiceImpl proceedingPublicationJPAService;

    private final ProceedingsService proceedingsService;

    private final ProceedingsPublicationRepository proceedingsPublicationRepository;

    private final ConferenceService conferenceService;

    private final JournalPublicationRepository journalPublicationRepository;

    private final JournalIndexRepository journalIndexRepository;


    @Autowired
    public ProceedingsPublicationServiceImpl(MultilingualContentService multilingualContentService,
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
                                             ProceedingPublicationJPAServiceImpl proceedingPublicationJPAService,
                                             ProceedingsService proceedingsService,
                                             ProceedingsPublicationRepository proceedingsPublicationRepository,
                                             ConferenceService conferenceService,
                                             JournalPublicationRepository journalPublicationRepository,
                                             JournalIndexRepository journalIndexRepository) {
        super(multilingualContentService, documentPublicationIndexRepository, searchService,
            organisationUnitService, documentRepository, documentFileService, citationService,
            applicationEventPublisher, crisContextInformationService, personContributionService,
            expressionTransformer, eventService, commissionRepository, searchFieldsLoader,
            organisationUnitTrustConfigurationService, involvementRepository,
            organisationUnitAssociationConfigurationService, documentLookupService, countryService,
            assessmentGroupResolver, researchAreaService);
        this.proceedingPublicationJPAService = proceedingPublicationJPAService;
        this.proceedingsService = proceedingsService;
        this.proceedingsPublicationRepository = proceedingsPublicationRepository;
        this.conferenceService = conferenceService;
        this.journalPublicationRepository = journalPublicationRepository;
        this.journalIndexRepository = journalIndexRepository;
    }

    @Override
    @Transactional
    public ProceedingsPublication findProceedingsPublicationById(Integer publicationId) {
        return proceedingPublicationJPAService.findOne(publicationId);
    }

    @Override
    @Transactional(readOnly = true)
    public ProceedingsPublicationDTO readProceedingsPublicationById(Integer publicationId) {
        ProceedingsPublication publication;
        try {
            publication = proceedingPublicationJPAService.findOne(publicationId);
        } catch (NotFoundException e) {
            this.clearIndexWhenFailedRead(publicationId,
                DocumentPublicationType.PROCEEDINGS_PUBLICATION);
            throw e;
        }

        if (!SessionUtil.isUserLoggedIn() &&
            !PublicVisibility.isPubliclyVisible(publication)) {
            throw new NotFoundException("Document with given id does not exist.");
        }

        return ProceedingsPublicationConverter.toDTO(publication);
    }

    @Override
    @Transactional
    public List<ProceedingsPublicationResponseDTO> findAuthorsProceedingsForEvent(Integer eventId,
                                                                                  Integer authorId) {
        var proceedingsPublications =
            proceedingsPublicationRepository.findProceedingsPublicationsForEventId(eventId,
                authorId);
        return proceedingsPublications.stream().map(publication -> {
            var responseDTO = new ProceedingsPublicationResponseDTO();

            responseDTO.setPublicationId(publication.getId());
            responseDTO.setTitle(
                MultilingualContentConverter.getMultilingualContentDTO(publication.getTitle()));
            responseDTO.setProceedingsTitle(MultilingualContentConverter.getMultilingualContentDTO(
                publication.getProceedings().getTitle()));
            responseDTO.setDocumentDate(FlexibleDateConverter.toDTO(publication.getDocumentDate()));

            return responseDTO;
        }).collect(Collectors.toList());
    }

    @Override
    @Transactional
    public Page<DocumentPublicationIndex> findPublicationsInProceedings(Integer proceedingsId,
                                                                        Pageable pageable) {
        if (!SessionUtil.isUserLoggedIn()) {
            return documentPublicationIndexRepository
                .findByTypeAndProceedingsIdAndIsPubliclyVisibleTrue(
                    DocumentPublicationType.PROCEEDINGS_PUBLICATION.name(), proceedingsId,
                    pageable);
        }

        return documentPublicationIndexRepository.findByTypeAndProceedingsId(
            DocumentPublicationType.PROCEEDINGS_PUBLICATION.name(), proceedingsId, pageable);
    }

    @Override
    @Transactional
    public ProceedingsPublication createProceedingsPublication(
        ProceedingsPublicationDTO proceedingsPublicationDTO, Boolean index) {
        var publication = new ProceedingsPublication();

        setCommonFields(publication, proceedingsPublicationDTO, new HashSet<>());
        setProceedingsPublicationRelatedFields(publication, proceedingsPublicationDTO);

        var savedPublication = proceedingPublicationJPAService.save(publication);

        if (!MigrationContext.isActive()) {
            applicationEventPublisher.publishEvent(
                new RevisionCreateEvent(
                    DocumentPublicationType.PROCEEDINGS_PUBLICATION.name(),
                    savedPublication.getId(),
                    null,
                    ProceedingsPublicationConverter.toDTO(savedPublication),
                    RevisionType.CREATE
                )
            );
        }

        if (index) {
            indexProceedingsPublication(savedPublication, new DocumentPublicationIndex());
        }

        conferenceService.reindexConference(savedPublication.getEvent().getId());

        sendNotifications(savedPublication, Collections.emptySet());

        if (!MigrationContext.isActive()) {
            applicationEventPublisher.publishEvent(
                new ReassessEntityEvent(DocumentPublicationType.PROCEEDINGS_PUBLICATION,
                    savedPublication.getId()));
        }

        return savedPublication;
    }

    @Override
    @Transactional
    public void editProceedingsPublication(Integer publicationId,
                                           ProceedingsPublicationDTO publicationDTO) {
        var publicationToUpdate =
            proceedingPublicationJPAService.findOne(publicationId);

        if (!MigrationContext.isActive()) {
            applicationEventPublisher.publishEvent(
                new RevisionCreateEvent(
                    DocumentPublicationType.PROCEEDINGS_PUBLICATION.name(),
                    publicationId,
                    ProceedingsPublicationConverter.toDTO(publicationToUpdate),
                    publicationDTO,
                    RevisionType.UPDATE
                )
            );
        }

        var oldConferenceId = publicationToUpdate.getEvent().getId();

        var oldContributorIds = clearCommonFields(publicationToUpdate);
        publicationToUpdate.getUris().clear();

        setCommonFields(publicationToUpdate, publicationDTO, oldContributorIds);
        setProceedingsPublicationRelatedFields(publicationToUpdate, publicationDTO);

        var indexToUpdate = findDocumentPublicationIndexByDatabaseId(publicationId);

        indexProceedingsPublication(publicationToUpdate, indexToUpdate);

        proceedingPublicationJPAService.save(publicationToUpdate);

        conferenceService.reindexVolatileConferenceInformation(
            publicationToUpdate.getEvent().getId());
        if (!publicationToUpdate.getEvent().getId().equals(oldConferenceId)) {
            conferenceService.reindexVolatileConferenceInformation(oldConferenceId);

            if (!MigrationContext.isActive()) {
                applicationEventPublisher.publishEvent(
                    new ReassessEntityEvent(DocumentPublicationType.PROCEEDINGS_PUBLICATION,
                        publicationId));
            }
        }

        sendNotifications(publicationToUpdate, oldContributorIds);
    }

    @Override
    @Transactional
    public void deleteProceedingsPublication(Integer proceedingsPublicationId) {
        var publicationToDelete =
            proceedingPublicationJPAService.findOne(proceedingsPublicationId);
        updateIndexedPersonContributions(publicationToDelete);

//        TODO: check if this is needed because of soft delete
//        deleteProofsAndFileItems(publicationToDelete);

        proceedingPublicationJPAService.delete(proceedingsPublicationId);
        documentRepository.deleteDocumentContributions(proceedingsPublicationId);

        documentPublicationIndexRepository.delete(
            findDocumentPublicationIndexByDatabaseId(proceedingsPublicationId));
    }

    @Override
    @Transactional(readOnly = true)
    public DocumentPublicationIndex indexProceedingsPublication(ProceedingsPublication publication,
                                                                DocumentPublicationIndex index) {
        var proceedingsIds = new ArrayList<>(List.of(publication.getProceedings().getId()));
        if (Objects.nonNull(index.getProceedingsId()) &&
            !proceedingsIds.contains(index.getProceedingsId())) {
            proceedingsIds.add(index.getProceedingsId());
        }

        indexCommonFields(publication, index);

        index.setEventId(publication.getProceedings().getEvent().getId());
        index.setType(DocumentPublicationType.PROCEEDINGS_PUBLICATION.name());

        if (Objects.nonNull(publication.getProceedingsPublicationType())) {
            index.setPublicationType(publication.getProceedingsPublicationType().name());
        }

        if (Objects.nonNull(publication.getProceedings())) {
            index.setProceedingsId(publication.getProceedings().getId());
            documentPublicationIndexRepository.findDocumentPublicationIndexByDatabaseId(
                publication.getProceedings().getId()).ifPresent(proceedingsIndex -> {
                if (Objects.nonNull(proceedingsIndex.getJournalId())) {
                    index.setJournalId(proceedingsIndex.getJournalId());
                }
            });
        }

        calculateNumberOfPages(publication, index);
        index.setApa(
            citationService.craftCitationInGivenStyle("apa", index, LanguageAbbreviations.ENGLISH));

        documentPublicationIndexRepository.save(index);

        proceedingsIds.forEach(proceedingsId -> {
            documentPublicationIndexRepository.findDocumentPublicationIndexByDatabaseId(
                proceedingsId).ifPresent(proceedingsIndex -> {
                    proceedingsIndex.setHasPublications(
                        (documentPublicationIndexRepository.countByProceedingsId(proceedingsId) > 0)
                    );
                    documentPublicationIndexRepository.save(proceedingsIndex);
                }
            );
        });

        return index;
    }

    @Override
    @Transactional(readOnly = true)
    public void indexProceedingsPublication(ProceedingsPublication publication) {
        indexProceedingsPublication(publication,
            documentPublicationIndexRepository.findDocumentPublicationIndexByDatabaseId(
                publication.getId()).orElse(new DocumentPublicationIndex()));
    }

    @Override
    @Transactional
    public Integer transferJournalPublicationToProceedings(Integer journalPublicationId,
                                                           Integer proceedingsId) {
        var journalPublication = journalPublicationRepository.findById(journalPublicationId);

        if (journalPublication.isEmpty()) {
            throw new NotFoundException("Journal publication with given ID does not exist.");
        }

        var journalId = journalPublication.get().getJournal().getId();
        var proceedingsPublication = new ProceedingsPublication(journalPublication.get());

        proceedingsPublication.setProceedings(
            proceedingsService.findProceedingsById(proceedingsId));
        proceedingsPublication.setEvent(proceedingsPublication.getProceedings().getEvent());
        proceedingsPublication.setDocumentDate(
            proceedingsPublication.getProceedings().getDocumentDate());

        journalPublicationRepository.delete(journalPublication.get());
        documentPublicationIndexRepository.findDocumentPublicationIndexByDatabaseId(
            journalPublicationId).ifPresent(documentPublicationIndexRepository::delete);

        var saved = proceedingsPublicationRepository.save(proceedingsPublication);
        indexProceedingsPublication(saved, new DocumentPublicationIndex());

        journalIndexRepository.findJournalIndexByDatabaseId(
            journalId).ifPresent(journalIndex -> {
                journalIndex.setHasPublications(
                    (documentPublicationIndexRepository.countByJournalId(journalId) > 0)
                );
                journalIndexRepository.save(journalIndex);
            }
        );

        return saved.getId();
    }

    @Override
    @Transactional
    public Page<DocumentPublicationIndex> findProceedingsPublicationsForEvent(Integer eventId,
                                                                              Pageable pageable) {
        if (!SessionUtil.isUserLoggedIn()) {
            return documentPublicationIndexRepository
                .findByTypeAndEventIdAndIsPubliclyVisibleTrue(
                    DocumentPublicationType.PROCEEDINGS_PUBLICATION.name(), eventId, pageable);
        }

        return documentPublicationIndexRepository.findByTypeAndEventId(
            DocumentPublicationType.PROCEEDINGS_PUBLICATION.name(), eventId, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public void reindexProceedingsPublications(ReindexResumeState resumeState) {
        // Super service does the initial deletion

        FunctionalUtil.processAllPages(
            100,
            Sort.by(Sort.Direction.ASC, "id"),
            proceedingPublicationJPAService::findAll,
            proceedingsPublication -> {
                if (resumeState.isIndexed(proceedingsPublication.getId())) {
                    return;
                }

                var index = indexProceedingsPublication(proceedingsPublication,
                    new DocumentPublicationIndex());
                applicationEventPublisher.publishEvent(new ReindexExternalIndicatorsEvent(index));
            }
        );
    }

    private void setProceedingsPublicationRelatedFields(ProceedingsPublication publication,
                                                        ProceedingsPublicationDTO publicationDTO) {
        publication.setProceedingsPublicationType(publicationDTO.getProceedingsPublicationType());
        publication.setStartPage(publicationDTO.getStartPage());
        publication.setEndPage(publicationDTO.getEndPage());
        publication.setNumberOfPages(publicationDTO.getNumberOfPages());
        publication.setArticleNumber(publicationDTO.getArticleNumber());
        RestorationSupport.requireExists(publicationDTO.getProceedingsId(), proceedingsService,
            "proceedingsId");
        publication.setProceedings(
            proceedingsService.findProceedingsById(publicationDTO.getProceedingsId()));

        if (Objects.nonNull(publication.getProceedings())) {
            publication.setDocumentDate(publication.getProceedings().getDocumentDate());

            if (!FlexibleDate.isDatePresentAndValid(publication.getDocumentDate())) {
                publication.setPublicationStatus(PublicationStatus.IN_PRINT);
            } else {
                publication.setPublicationStatus(PublicationStatus.PUBLISHED);
            }
        }

        publication.setSection(
            multilingualContentService.getMultilingualContent(publicationDTO.getSection()));
    }
}
