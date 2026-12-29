package rs.teslaris.core.service.impl.document;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;
import org.hibernate.Hibernate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Sort;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rs.teslaris.core.annotation.Traceable;
import rs.teslaris.core.applicationevent.ReindexExternalIndicatorsEvent;
import rs.teslaris.core.applicationevent.RevisionCreateEvent;
import rs.teslaris.core.applicationevent.RevisionType;
import rs.teslaris.core.converter.document.ProceedingsConverter;
import rs.teslaris.core.dto.document.ProceedingsDTO;
import rs.teslaris.core.dto.document.ProceedingsResponseDTO;
import rs.teslaris.core.indexmodel.DocumentPublicationIndex;
import rs.teslaris.core.indexmodel.DocumentPublicationType;
import rs.teslaris.core.indexrepository.DocumentPublicationIndexRepository;
import rs.teslaris.core.indexrepository.EventIndexRepository;
import rs.teslaris.core.model.commontypes.ApproveStatus;
import rs.teslaris.core.model.commontypes.FlexibleDate;
import rs.teslaris.core.model.document.Journal;
import rs.teslaris.core.model.document.Proceedings;
import rs.teslaris.core.repository.document.DocumentRepository;
import rs.teslaris.core.repository.document.ProceedingsPublicationRepository;
import rs.teslaris.core.repository.document.ProceedingsRepository;
import rs.teslaris.core.repository.institution.CommissionRepository;
import rs.teslaris.core.repository.person.InvolvementRepository;
import rs.teslaris.core.service.impl.document.cruddelegate.ProceedingsJPAServiceImpl;
import rs.teslaris.core.service.interfaces.classification.AssessmentGroupResolver;
import rs.teslaris.core.service.interfaces.commontypes.CountryService;
import rs.teslaris.core.service.interfaces.commontypes.CrisContextInformationService;
import rs.teslaris.core.service.interfaces.commontypes.IndexBulkUpdateService;
import rs.teslaris.core.service.interfaces.commontypes.LanguageService;
import rs.teslaris.core.service.interfaces.commontypes.MultilingualContentService;
import rs.teslaris.core.service.interfaces.commontypes.ResearchAreaService;
import rs.teslaris.core.service.interfaces.commontypes.SearchService;
import rs.teslaris.core.service.interfaces.document.BookSeriesService;
import rs.teslaris.core.service.interfaces.document.CitationService;
import rs.teslaris.core.service.interfaces.document.DocumentFileService;
import rs.teslaris.core.service.interfaces.document.DocumentLookupService;
import rs.teslaris.core.service.interfaces.document.EventService;
import rs.teslaris.core.service.interfaces.document.JournalService;
import rs.teslaris.core.service.interfaces.document.ProceedingsService;
import rs.teslaris.core.service.interfaces.document.PublisherService;
import rs.teslaris.core.service.interfaces.institution.OrganisationUnitAssociationConfigurationService;
import rs.teslaris.core.service.interfaces.institution.OrganisationUnitService;
import rs.teslaris.core.service.interfaces.institution.OrganisationUnitTrustConfigurationService;
import rs.teslaris.core.service.interfaces.person.PersonContributionService;
import rs.teslaris.core.util.exceptionhandling.exception.NotFoundException;
import rs.teslaris.core.util.exceptionhandling.exception.ProceedingsReferenceConstraintViolationException;
import rs.teslaris.core.util.functional.FunctionalUtil;
import rs.teslaris.core.util.language.LanguageAbbreviations;
import rs.teslaris.core.util.migration.MigrationContext;
import rs.teslaris.core.util.persistence.IdentifierUtil;
import rs.teslaris.core.util.reindex.ReindexResumeState;
import rs.teslaris.core.util.restoration.RestorationSupport;
import rs.teslaris.core.util.search.ExpressionTransformer;
import rs.teslaris.core.util.search.SearchFieldsLoader;
import rs.teslaris.core.util.session.SessionUtil;
import rs.teslaris.core.util.visibility.PublicVisibility;

@Service
@Traceable
@Slf4j
public class ProceedingsServiceImpl extends DocumentPublicationServiceImpl
    implements ProceedingsService {

    private final ProceedingsJPAServiceImpl proceedingsJPAService;

    private final ProceedingsRepository proceedingsRepository;

    private final LanguageService languageService;

    private final JournalService journalService;

    private final BookSeriesService bookSeriesService;

    private final EventService eventService;

    private final PublisherService publisherService;

    private final DocumentPublicationIndexRepository documentPublicationIndexRepository;

    private final IndexBulkUpdateService indexBulkUpdateService;

    private final ProceedingsPublicationRepository proceedingsPublicationRepository;

    private final EventIndexRepository eventIndexRepository;


    @Autowired
    public ProceedingsServiceImpl(MultilingualContentService multilingualContentService,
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
                                  ProceedingsJPAServiceImpl proceedingsJPAService,
                                  ProceedingsRepository proceedingsRepository,
                                  LanguageService languageService, JournalService journalService,
                                  BookSeriesService bookSeriesService, EventService eventService1,
                                  PublisherService publisherService,
                                  DocumentPublicationIndexRepository documentPublicationIndexRepository1,
                                  IndexBulkUpdateService indexBulkUpdateService,
                                  ProceedingsPublicationRepository proceedingsPublicationRepository,
                                  EventIndexRepository eventIndexRepository) {
        super(multilingualContentService, documentPublicationIndexRepository, searchService,
            organisationUnitService, documentRepository, documentFileService, citationService,
            applicationEventPublisher, crisContextInformationService, personContributionService,
            expressionTransformer, eventService, commissionRepository, searchFieldsLoader,
            organisationUnitTrustConfigurationService, involvementRepository,
            organisationUnitAssociationConfigurationService, documentLookupService, countryService,
            assessmentGroupResolver, researchAreaService);
        this.proceedingsJPAService = proceedingsJPAService;
        this.proceedingsRepository = proceedingsRepository;
        this.languageService = languageService;
        this.journalService = journalService;
        this.bookSeriesService = bookSeriesService;
        this.eventService = eventService1;
        this.publisherService = publisherService;
        this.documentPublicationIndexRepository = documentPublicationIndexRepository1;
        this.indexBulkUpdateService = indexBulkUpdateService;
        this.proceedingsPublicationRepository = proceedingsPublicationRepository;
        this.eventIndexRepository = eventIndexRepository;
    }

    @Override
    public boolean exists(Integer id) {
        return proceedingsJPAService.exists(id);
    }

    @Override
    @Transactional(readOnly = true)
    public ProceedingsResponseDTO readProceedingsById(Integer proceedingsId) {
        Proceedings proceedings;
        try {
            proceedings = findProceedingsById(proceedingsId);
        } catch (NotFoundException e) {
            log.info("Trying to read non-existent PROCEEDINGS with ID {}. Clearing index.",
                proceedingsId);
            this.clearIndexWhenFailedRead(proceedingsId, DocumentPublicationType.PROCEEDINGS);
            throw e;
        }

        if (!SessionUtil.isUserLoggedIn() &&
            Objects.nonNull(SecurityContextHolder.getContext().getAuthentication()) &&
            !PublicVisibility.isPubliclyVisible(proceedings)) {
            throw new NotFoundException("Proceedings with given ID does not exist.");
        }

        return ProceedingsConverter.toDTO(proceedings);
    }

    @Override
    @Transactional
    public List<ProceedingsResponseDTO> readProceedingsForEventId(Integer eventId) {
        return proceedingsRepository.findProceedingsForEventId(eventId).stream()
            .map(ProceedingsConverter::toDTO).collect(Collectors.toList());
    }

    @Override
    @Transactional
    public Proceedings findProceedingsById(Integer proceedingsId) {
        return proceedingsJPAService.findOne(proceedingsId);
    }

    @Override
    @Transactional
    public Proceedings findRaw(Integer proceedingsId) {
        return proceedingsRepository.findRaw(proceedingsId)
            .orElseThrow(() -> new NotFoundException("Proceedings with given ID does not exist."));
    }

    @Override
    @Transactional
    public Proceedings createProceedings(ProceedingsDTO proceedingsDTO, boolean index) {
        var proceedings = new Proceedings();

        setCommonFields(proceedings, proceedingsDTO, new HashSet<>());
        setProceedingsRelatedFields(proceedings, proceedingsDTO);

        var savedProceedings = proceedingsJPAService.save(proceedings);

        if (!MigrationContext.isActive()) {
            applicationEventPublisher.publishEvent(
                new RevisionCreateEvent(
                    DocumentPublicationType.PROCEEDINGS.name(),
                    savedProceedings.getId(),
                    null,
                    ProceedingsConverter.toDTO(savedProceedings),
                    RevisionType.CREATE
                )
            );
        }

        indexProceedings(savedProceedings, new DocumentPublicationIndex());

        sendNotifications(savedProceedings, Collections.emptySet());

        return savedProceedings;
    }

    @Override
    @Transactional
    public void updateProceedings(Integer proceedingsId, ProceedingsDTO proceedingsDTO) {
        var proceedingsToUpdate = findProceedingsById(proceedingsId);

        if (!MigrationContext.isActive()) {
            applicationEventPublisher.publishEvent(
                new RevisionCreateEvent(
                    DocumentPublicationType.PROCEEDINGS.name(),
                    proceedingsId,
                    ProceedingsConverter.toDTO(proceedingsToUpdate),
                    proceedingsDTO,
                    RevisionType.UPDATE
                )
            );
        }

        var updatePublicationDates =
            !proceedingsDTO.getDocumentDate().equals(proceedingsToUpdate.getDocumentDate());

        proceedingsToUpdate.getLanguages().clear();
        var oldContributorIds = clearCommonFields(proceedingsToUpdate);

        setCommonFields(proceedingsToUpdate, proceedingsDTO, oldContributorIds);
        setProceedingsRelatedFields(proceedingsToUpdate, proceedingsDTO);

        var proceedingsIndex = findDocumentPublicationIndexByDatabaseId(proceedingsId);
        indexProceedings(proceedingsToUpdate, proceedingsIndex);

        proceedingsJPAService.save(proceedingsToUpdate);

        if (updatePublicationDates) {
            proceedingsPublicationRepository.setDateToAggregatedPublications(
                proceedingsToUpdate.getId(),
                proceedingsToUpdate.getDocumentDate()
            );
            indexBulkUpdateService.setYearForAggregatedRecord("proceedings_id",
                proceedingsToUpdate.getId(),
                FlexibleDate.getYearNumber(proceedingsToUpdate.getDocumentDate())
            );
        }

        sendNotifications(proceedingsToUpdate, oldContributorIds);
    }

    @Override
    @Transactional
    public void deleteProceedings(Integer proceedingsId) {
        var proceedingsToDelete = findProceedingsById(proceedingsId);

        if (proceedingsRepository.hasPublications(proceedingsToDelete.getId())) {
            throw new ProceedingsReferenceConstraintViolationException("proceedingsInUse");
        }

        updateIndexedPersonContributions(proceedingsToDelete);

//        TODO: Should we delete files if we have soft delete
//        deleteProofsAndFileItems(proceedingsToDelete);
        proceedingsJPAService.delete(proceedingsToDelete.getId());
        documentRepository.deleteDocumentContributions(proceedingsToDelete.getId());

        documentPublicationIndexRepository.delete(
            findDocumentPublicationIndexByDatabaseId(proceedingsId));
    }

    @Override
    @Transactional
    public void forceDeleteProceedings(Integer proceedingsId) {
        proceedingsRepository.deleteAllPublicationsInProceedings(proceedingsId);

        proceedingsJPAService.delete(proceedingsId);

        var index = documentPublicationIndexRepository.findDocumentPublicationIndexByDatabaseId(
            proceedingsId);
        index.ifPresent(documentPublicationIndexRepository::delete);

        documentPublicationIndexRepository.deleteByProceedingsId(proceedingsId);
    }

    @Override
    @Transactional(readOnly = true)
    public DocumentPublicationIndex indexProceedings(Proceedings proceedings,
                                                     DocumentPublicationIndex index) {
        var eventIds = new ArrayList<>(List.of(proceedings.getEvent().getId()));
        if (Objects.nonNull(index.getEventId()) && !eventIds.contains(index.getEventId())) {
            eventIds.add(index.getEventId());
        }

        indexCommonFields(proceedings, index);

        index.setType(DocumentPublicationType.PROCEEDINGS.name());

        if (Objects.nonNull(proceedings.getPublisher())) {
            index.setPublisherId(proceedings.getPublisher().getId());
        } else {
            index.setPublisherId(null);
        }
        index.setAuthorReprint(proceedings.getAuthorReprint());

        index.setNumberOfPages(proceedings.getNumberOfPages());

        if (Objects.nonNull(proceedings.getPublicationSeries())) {
            index.setPublicationSeriesId(proceedings.getPublicationSeries().getId());
            if (Hibernate.getClass(proceedings.getPublicationSeries()) == Journal.class) {
                index.setJournalId(proceedings.getPublicationSeries().getId());

                indexBulkUpdateService.setIdFieldForRecord("document_publication",
                    "proceedings_id", proceedings.getId(),
                    "journal_id", proceedings.getPublicationSeries().getId());
            }
        } else {
            index.setPublicationSeriesId(null);
            index.setJournalId(null);
            indexBulkUpdateService.setIdFieldForRecord("document_publication",
                "proceedings_id", proceedings.getId(),
                "journal_id", null);
        }

        index.setHasPublications(Objects.nonNull(proceedings.getId()) &&
            (documentPublicationIndexRepository.countByProceedingsId(proceedings.getId()) > 0));

        index.setApa(
            citationService.craftCitationInGivenStyle("apa", index, LanguageAbbreviations.ENGLISH));

        documentPublicationIndexRepository.save(index);

        eventIds.forEach(eventId -> eventIndexRepository.findByDatabaseId(eventId)
            .ifPresent(eventIndex -> {
                eventIndex.setHasProceedings(Objects.nonNull(eventId) &&
                    (documentPublicationIndexRepository.countByEventId(eventId) > 0));

                eventIndexRepository.save(eventIndex);
            }));

        return index;
    }

    @Override
    @Transactional
    public void indexProceedings(Proceedings proceedings) {
        indexProceedings(proceedings,
            documentPublicationIndexRepository.findDocumentPublicationIndexByDatabaseId(
                proceedings.getId()).orElse(new DocumentPublicationIndex()));
    }

    @Override
    @Transactional(readOnly = true)
    public void reindexProceedings(ReindexResumeState resumeState) {
        // Super service does the initial deletion

        FunctionalUtil.processAllPages(
            100,
            Sort.by(Sort.Direction.ASC, "id"),
            proceedingsJPAService::findAll,
            proceedings -> {
                if (resumeState.isIndexed(proceedings.getId())) {
                    return;
                }

                var index = indexProceedings(proceedings, new DocumentPublicationIndex());
                applicationEventPublisher.publishEvent(new ReindexExternalIndicatorsEvent(index));
            }
        );
    }

    private void setProceedingsRelatedFields(Proceedings proceedings,
                                             ProceedingsDTO proceedingsDTO) {
        setCommonIdentifiers(proceedings, proceedingsDTO);

        proceedings.setNumberOfPages(proceedingsDTO.getNumberOfPages());
        proceedings.setPublicationSeriesVolume(proceedingsDTO.getPublicationSeriesVolume());
        proceedings.setPublicationSeriesIssue(proceedingsDTO.getPublicationSeriesIssue());

        proceedings.setNameAbbreviation(
            multilingualContentService.getMultilingualContent(proceedingsDTO.getAcronym()));

        proceedingsDTO.getLanguageIds().forEach(languageId -> {
            var language = RestorationSupport.resolveOptional(languageId, languageService,
                languageService::findLanguageById, "languageIds",
                "restoreLanguageMissingMessage");

            if (Objects.nonNull(language)) {
                proceedings.getLanguages().add(language);
            }
        });

        // Proceedings without their event would be orphaned, so this one is not degradable.
        RestorationSupport.requireExists(proceedingsDTO.getEventId(), eventService, "eventId");
        proceedings.setEvent(eventService.findOne(proceedingsDTO.getEventId()));

        if (Objects.nonNull(proceedingsDTO.getPublicationSeriesId())) {
            var optionalJournal =
                journalService.tryToFindById(proceedingsDTO.getPublicationSeriesId());

            if (optionalJournal.isPresent()) {
                proceedings.setPublicationSeries(optionalJournal.get());
            } else {
                var bookSeries = RestorationSupport.resolveOptional(
                    proceedingsDTO.getPublicationSeriesId(), bookSeriesService,
                    bookSeriesService::findBookSeriesById, "publicationSeriesId",
                    "restorePublicationSeriesMissingMessage");
                proceedings.setPublicationSeries(bookSeries);
            }
        }

        proceedings.setAuthorReprint(false);
        proceedings.setPublisher(null);

        if (Objects.nonNull(proceedingsDTO.getAuthorReprint()) &&
            proceedingsDTO.getAuthorReprint()) {
            proceedings.setAuthorReprint(true);
        } else {
            proceedings.setPublisher(RestorationSupport.resolveOptional(
                proceedingsDTO.getPublisherId(), publisherService, publisherService::findOne,
                "publisherId",
                "restorePublisherMissingMessage"));
        }

        // Always valid
        proceedings.setApproveStatus(ApproveStatus.APPROVED);
        proceedings.setIsMetadataValid(true);
        proceedings.setAreFilesValid(true);
    }

    private void setCommonIdentifiers(Proceedings proceedings, ProceedingsDTO proceedingsDTO) {
        IdentifierUtil.validateAndSetIdentifier(
            proceedingsDTO.getEISBN(),
            proceedings.getId(),
            "^(?:(?:\\d[\\ |-]?){9}[\\dX]|(?:\\d[\\ |-]?){13})$",
            proceedingsRepository::existsByeISBN,
            proceedings::setEISBN,
            "eisbnFormatError",
            "eisbnExistsError"
        );

        IdentifierUtil.validateAndSetIdentifier(
            proceedingsDTO.getPrintISBN(),
            proceedings.getId(),
            "^(?:(?:\\d[\\ |-]?){9}[\\dX]|(?:\\d[\\ |-]?){13})$",
            proceedingsRepository::existsByPrintISBN,
            proceedings::setPrintISBN,
            "printIsbnFormatError",
            "printIsbnExistsError"
        );
    }

    @Override
    @Transactional
    public boolean isIdentifierInUse(String identifier, Integer proceedingsId) {
        return proceedingsRepository.existsByeISBN(identifier, proceedingsId) ||
            proceedingsRepository.existsByPrintISBN(identifier, proceedingsId) ||
            super.isIdentifierInUse(identifier, proceedingsId);
    }

    @Override
    @Transactional
    public Proceedings findProceedingsByIsbn(String eIsbn, String printIsbn) {
        boolean isEisbnBlank = (Objects.isNull(eIsbn) || eIsbn.isBlank());
        boolean isPrintIsbnBlank = (Objects.isNull(printIsbn) || printIsbn.isBlank());

        if (isEisbnBlank && isPrintIsbnBlank) {
            return null;
        }

        if (isEisbnBlank) {
            eIsbn = printIsbn;
        } else if (isPrintIsbnBlank) {
            printIsbn = eIsbn;
        }

        var results = proceedingsRepository.findByISBN(eIsbn, printIsbn);
        if (results.isEmpty()) {
            return null;
        }

        return results.getFirst();
    }

    @Override
    @Transactional
    public void addOldId(Integer id, Integer oldId) {
        var proceedings = findOne(id);
        proceedings.getOldIds().add(oldId);
        save(proceedings);
    }
}
