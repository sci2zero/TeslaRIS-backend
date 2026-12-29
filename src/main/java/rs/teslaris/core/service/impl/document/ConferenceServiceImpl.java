package rs.teslaris.core.service.impl.document;

import jakarta.annotation.Nullable;
import java.util.HashSet;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rs.teslaris.core.annotation.Traceable;
import rs.teslaris.core.applicationevent.RevisionCreateEvent;
import rs.teslaris.core.applicationevent.RevisionType;
import rs.teslaris.core.converter.commontypes.FlexibleDateConverter;
import rs.teslaris.core.converter.document.ConferenceConverter;
import rs.teslaris.core.dto.document.ConferenceBasicAdditionDTO;
import rs.teslaris.core.dto.document.ConferenceDTO;
import rs.teslaris.core.indexmodel.EntityType;
import rs.teslaris.core.indexmodel.EventIndex;
import rs.teslaris.core.indexmodel.EventType;
import rs.teslaris.core.indexrepository.DocumentPublicationIndexRepository;
import rs.teslaris.core.indexrepository.EventIndexRepository;
import rs.teslaris.core.model.document.Conference;
import rs.teslaris.core.repository.document.ConferenceRepository;
import rs.teslaris.core.repository.document.EventRepository;
import rs.teslaris.core.repository.document.EventsRelationRepository;
import rs.teslaris.core.repository.institution.CommissionRepository;
import rs.teslaris.core.service.impl.document.cruddelegate.ConferenceJPAServiceImpl;
import rs.teslaris.core.service.interfaces.commontypes.CountryService;
import rs.teslaris.core.service.interfaces.commontypes.IndexBulkUpdateService;
import rs.teslaris.core.service.interfaces.commontypes.MultilingualContentService;
import rs.teslaris.core.service.interfaces.commontypes.ResearchAreaService;
import rs.teslaris.core.service.interfaces.commontypes.SearchService;
import rs.teslaris.core.service.interfaces.document.ConferenceService;
import rs.teslaris.core.service.interfaces.institution.OrganisationUnitService;
import rs.teslaris.core.service.interfaces.person.PersonContributionService;
import rs.teslaris.core.util.exceptionhandling.exception.ConferenceReferenceConstraintViolationException;
import rs.teslaris.core.util.exceptionhandling.exception.NotFoundException;
import rs.teslaris.core.util.functional.FunctionalUtil;
import rs.teslaris.core.util.migration.MigrationContext;
import rs.teslaris.core.util.persistence.IdentifierUtil;
import rs.teslaris.core.util.reindex.ReindexResumeState;
import rs.teslaris.core.util.visibility.PublicVisibility;

@Service
@Traceable
@Slf4j
public class ConferenceServiceImpl extends EventServiceImpl implements ConferenceService {

    private final ConferenceJPAServiceImpl conferenceJPAService;

    private final DocumentPublicationIndexRepository documentPublicationIndexRepository;

    private final ConferenceRepository conferenceRepository;


    @Autowired
    public ConferenceServiceImpl(EventIndexRepository eventIndexRepository,
                                 MultilingualContentService multilingualContentService,
                                 PersonContributionService personContributionService,
                                 EventRepository eventRepository,
                                 IndexBulkUpdateService indexBulkUpdateService,
                                 CommissionRepository commissionRepository,
                                 DocumentPublicationIndexRepository documentPublicationIndexRepository,
                                 ApplicationEventPublisher applicationEventPublisher,
                                 EventsRelationRepository eventsRelationRepository,
                                 SearchService<EventIndex> searchService,
                                 CountryService countryService,
                                 OrganisationUnitService organisationUnitService,
                                 ResearchAreaService researchAreaService,
                                 ConferenceJPAServiceImpl conferenceJPAService,
                                 DocumentPublicationIndexRepository documentPublicationIndexRepository1,
                                 ConferenceRepository conferenceRepository) {
        super(eventIndexRepository, multilingualContentService, personContributionService,
            eventRepository, indexBulkUpdateService, commissionRepository,
            documentPublicationIndexRepository, applicationEventPublisher, eventsRelationRepository,
            searchService, countryService, organisationUnitService, researchAreaService);
        this.conferenceJPAService = conferenceJPAService;
        this.documentPublicationIndexRepository = documentPublicationIndexRepository1;
        this.conferenceRepository = conferenceRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ConferenceDTO> readAllConferences(Pageable pageable) {
        return conferenceJPAService.findAll(pageable).map(ConferenceConverter::toDTO);
    }

    @Override
    @Transactional(readOnly = true)
    public ConferenceDTO readConferenceByOldId(Integer oldId) {
        return ConferenceConverter.toDTO(conferenceRepository.findConferenceByOldIdsContains(oldId)
            .orElseThrow(() -> new NotFoundException(
                "Conference with old ID " + oldId + " does not exist.")));
    }

    @Override
    public Page<EventIndex> searchConferences(List<String> tokens, Pageable pageable,
                                              Boolean returnOnlyNonSerialEvents,
                                              Boolean returnOnlySerialEvents,
                                              Integer commissionInstitutionId,
                                              Integer commissionId,
                                              Boolean emptyEventsOnly,
                                              Boolean noContributionEventsOnly) {
        return searchEvents(tokens, pageable, List.of(EventType.CONFERENCE),
            returnOnlyNonSerialEvents, returnOnlySerialEvents,
            commissionInstitutionId, commissionId, emptyEventsOnly, noContributionEventsOnly);
    }

    @Override
    public Page<EventIndex> searchConferencesForImport(List<String> names, String dateFrom,
                                                       String dateTo) {
        return searchEventsImport(names, dateFrom, dateTo);
    }

    @Override
    @Transactional(readOnly = true)
    public ConferenceDTO readConference(Integer conferenceId) {
        Conference conference;
        try {
            conference = findConferenceById(conferenceId);
        } catch (NotFoundException e) {
            eventIndexRepository.findByEventTypeAndDatabaseId(EventType.CONFERENCE, conferenceId)
                .ifPresent(eventIndexRepository::delete);
            throw e;
        }

        if (PublicVisibility.isHiddenFromCurrentUser(conference.getPublicationCandidate())) {
            throw new NotFoundException("Conference with given ID does not exist.");
        }

        return ConferenceConverter.toDTO(conference);
    }

    @Override
    @Transactional
    public Conference findConferenceById(Integer conferenceId) {
        return conferenceJPAService.findOne(conferenceId);
    }

    @Override
    @Transactional
    public Conference findRaw(Integer conferenceId) {
        return conferenceRepository.findRaw(conferenceId)
            .orElseThrow(() -> new NotFoundException("Conference with given ID does not exist."));
    }

    @Override
    @Transactional
    @Nullable
    public Conference findConferenceByConfId(String confId) {
        return conferenceRepository.findConferenceByConfId(confId).orElse(null);
    }

    @Override
    @Transactional
    public Conference createConference(ConferenceDTO conferenceDTO, Boolean index) {
        var conference = new Conference();

        setEventCommonFields(conference, EventType.CONFERENCE, conferenceDTO,
            new HashSet<>());
        setConferenceRelatedFields(conference, conferenceDTO);

        var savedConference = conferenceJPAService.save(conference);

        if (index) {
            indexConference(savedConference, new EventIndex());
        }

        return savedConference;
    }

    @Override
    @Transactional
    public Conference createConference(ConferenceBasicAdditionDTO conferenceDTO) {
        var conference = new Conference();

        conference.setName(
            multilingualContentService.getMultilingualContent(conferenceDTO.getName()));
        conference.setDateFrom(FlexibleDateConverter.fromDTONullable(conferenceDTO.getDateFrom()));
        conference.setDateTo(FlexibleDateConverter.fromDTONullable(conferenceDTO.getDateTo()));
        conference.setSerialEvent(false);

        var savedConference = conferenceJPAService.save(conference);

        indexConference(savedConference, new EventIndex());

        return savedConference;
    }

    @Override
    @Transactional
    public void updateConference(Integer conferenceId, ConferenceDTO conferenceDTO) {
        var conferenceToUpdate = findConferenceById(conferenceId);

        if (!MigrationContext.isActive()) {
            applicationEventPublisher.publishEvent(
                new RevisionCreateEvent(
                    EntityType.CONFERENCE.name(),
                    conferenceId,
                    ConferenceConverter.toDTO(conferenceToUpdate),
                    conferenceDTO,
                    RevisionType.UPDATE
                )
            );
        }

        var oldContributorIds = clearEventCommonFields(conferenceToUpdate);
        setEventCommonFields(conferenceToUpdate, EventType.CONFERENCE, conferenceDTO,
            oldContributorIds);
        setConferenceRelatedFields(conferenceToUpdate, conferenceDTO);

        conferenceJPAService.save(conferenceToUpdate);

        var indexToUpdate =
            eventIndexRepository.findByDatabaseId(conferenceId).orElse(new EventIndex());

        clearEventIndexCommonFields(indexToUpdate);
        indexConference(conferenceToUpdate, indexToUpdate);
    }

    @Override
    @Transactional
    public void deleteConference(Integer conferenceId) {
        if (hasCommonUsage(conferenceId)) {
            throw new ConferenceReferenceConstraintViolationException(
                "Conference with given ID is in use and cannot be deleted.");
        }

        var conference = conferenceJPAService.findOne(conferenceId);
        conference.getContributions().forEach(contribution -> {
            contribution.setDeleted(true);
            personContributionService.save(contribution);
        });

        conferenceJPAService.delete(conferenceId);

        var index = eventIndexRepository.findByDatabaseId(conferenceId);
        index.ifPresent(eventIndexRepository::delete);
    }

    @Override
    @Transactional
    public void forceDeleteConference(Integer conferenceId) {
        eventRepository.deleteAllPublicationsInEvent(conferenceId);
        eventRepository.deleteAllProceedingsInEvent(conferenceId);

        conferenceJPAService.delete(conferenceId);

        completeForceDeletion(conferenceId);
    }

    @Override
    @Async("reindexExecutor")
    @Transactional(readOnly = true)
    public CompletableFuture<Void> reindexConferences(ReindexResumeState resumeState) {
        // Super service does the initial deletion

        FunctionalUtil.performBulkOperation(
            conferenceJPAService::findAll,
            Sort.by(Sort.Direction.ASC, "id"),
            (conference) -> {
                if (resumeState.isIndexed(conference.getId())) {
                    return;
                }

                indexConference(conference, new EventIndex());
            }
        );

        return null;
    }

    private void setConferenceRelatedFields(Conference conference, ConferenceDTO conferenceDTO) {
        if (!conference.getSerialEvent()) {
            conference.setNumber(conferenceDTO.getNumber());
        }

        conference.setFee(conferenceDTO.getFee());

        IdentifierUtil.validateAndSetIdentifier(
            conferenceDTO.getConfId(),
            conference.getId(),
            "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$",
            conferenceRepository::existsByConfId,
            conference::setConfId,
            "confIdFormatError",
            "confIdExistsError"
        );

        IdentifierUtil.validateAndSetIdentifier(
            conferenceDTO.getOpenAlexId(),
            conference.getId(),
            "^S\\d{4,10}$",
            conferenceRepository::existsByOpenAlexId,
            conference::setOpenAlexId,
            "openAlexIdFormatError",
            "openAlexIdExistsError"
        );
    }

    @Override
    @Transactional
    public boolean isIdentifierInUse(String identifier, Integer conferenceId) {
        return conferenceRepository.existsByConfId(identifier, conferenceId) ||
            conferenceRepository.existsByOpenAlexId(identifier, conferenceId);
    }

    @Override
    @Transactional(readOnly = true)
    public void indexConference(Conference conference) {
        eventIndexRepository.findByDatabaseId(conference.getId()).ifPresent(index -> {
            indexConference(conference, index);
        });
    }

    @Override
    @Transactional
    public void save(Conference conference) {
        conferenceRepository.save(conference);
    }

    private void indexConference(Conference conference, EventIndex index) {
        index.setDatabaseId(conference.getId());
        index.setIsPubliclyVisible(
            PublicVisibility.isPubliclyVisible(conference.getPublicationCandidate()));
        index.setEventType(EventType.CONFERENCE);

        indexEventCommonFields(index, conference);
        index.setOpenAlexId(conference.getOpenAlexId());
        eventIndexRepository.save(index);
    }

    @Override
    @Transactional
    public void reindexConference(Integer conferenceId) {
        var conferenceToIndex = conferenceJPAService.findOne(conferenceId);
        var indexToUpdate =
            eventIndexRepository.findByDatabaseId(conferenceId).orElse(new EventIndex());
        indexConference(conferenceToIndex, indexToUpdate);
        reindexVolatileConferenceInformation(conferenceId);
    }

    @Override
    @Transactional
    public void reindexVolatileConferenceInformation(Integer conferenceId) {
        eventIndexRepository.findByDatabaseId(conferenceId).ifPresent(eventIndex -> {
            eventIndex.getRelatedInstitutionIds().addAll(
                eventRepository.findInstitutionIdsByEventIdAndEventContribution(
                    eventIndex.getDatabaseId())
            );

            setEventCommonVolatileFields(eventIndex);
        });
    }

    @Override
    @Transactional
    public void reorderConferenceContributions(Integer conferenceId, Integer contributionId,
                                               Integer oldContributionOrderNumber,
                                               Integer newContributionOrderNumber) {
        reorderEventContributions(
            conferenceId,
            contributionId,
            oldContributionOrderNumber,
            newContributionOrderNumber
        );
    }
}
