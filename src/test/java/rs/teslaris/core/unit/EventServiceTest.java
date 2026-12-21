package rs.teslaris.core.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import rs.teslaris.core.dto.commontypes.FlexibleDateDTO;
import rs.teslaris.core.dto.document.ConferenceDTO;
import rs.teslaris.core.dto.document.EventsRelationDTO;
import rs.teslaris.core.indexmodel.EventIndex;
import rs.teslaris.core.indexmodel.EventType;
import rs.teslaris.core.indexrepository.DocumentPublicationIndexRepository;
import rs.teslaris.core.indexrepository.EventIndexRepository;
import rs.teslaris.core.model.commontypes.Country;
import rs.teslaris.core.model.commontypes.FlexibleDate;
import rs.teslaris.core.model.commontypes.LanguageTag;
import rs.teslaris.core.model.commontypes.MultiLingualContent;
import rs.teslaris.core.model.document.Conference;
import rs.teslaris.core.model.document.EventsRelation;
import rs.teslaris.core.model.document.EventsRelationType;
import rs.teslaris.core.model.document.PersonEventContribution;
import rs.teslaris.core.repository.document.EventRepository;
import rs.teslaris.core.repository.document.EventsRelationRepository;
import rs.teslaris.core.service.impl.document.EventServiceImpl;
import rs.teslaris.core.service.interfaces.commontypes.CountryService;
import rs.teslaris.core.service.interfaces.commontypes.MultilingualContentService;
import rs.teslaris.core.service.interfaces.commontypes.SearchService;
import rs.teslaris.core.service.interfaces.person.PersonContributionService;
import rs.teslaris.core.util.exceptionhandling.exception.ConferenceReferenceConstraintViolationException;
import rs.teslaris.core.util.exceptionhandling.exception.NotFoundException;
import rs.teslaris.core.util.exceptionhandling.exception.SelfRelationException;

@SpringBootTest
public class EventServiceTest {

    @Mock
    private EventRepository eventRepository;

    @Mock
    private PersonContributionService personContributionService;

    @Mock
    private MultilingualContentService multilingualContentService;

    @Mock
    private SearchService<EventIndex> searchService;

    @Mock
    private EventsRelationRepository eventsRelationRepository;

    @Mock
    private CountryService countryService;

    @Mock
    private EventIndexRepository eventIndexRepository;

    @Mock
    private DocumentPublicationIndexRepository documentPublicationIndexRepository;

    @Mock
    private ApplicationEventPublisher applicationEventPublisher;

    @InjectMocks
    private EventServiceImpl eventService;


    static Stream<Arguments> shouldFindConferenceWhenSearchingWithSimpleQuery_arguments() {
        return Stream.of(
            Arguments.of(EventType.CONFERENCE, true, true, null, null, null, null),
            Arguments.of(EventType.CONFERENCE, true, false, 1, null, null, null),
            Arguments.of(EventType.CONFERENCE, false, true, null, 1, true, false),
            Arguments.of(EventType.CONFERENCE, false, false, 1, 1, false, true)
        );
    }

    @Test
    public void shouldReturnEventWhenItExists() {
        // given
        var expected = new Conference();
        when(eventRepository.findById(1)).thenReturn(Optional.of(expected));

        // when
        var result = eventService.findOne(1);

        // then
        assertEquals(expected, result);
    }

    @Test
    public void shouldThrowNotFoundExceptionWhenEventDoesNotExist() {
        // given
        when(eventRepository.findById(1)).thenReturn(Optional.empty());

        // when
        assertThrows(NotFoundException.class, () -> eventService.findOne(1));

        // then (NotFoundException should be thrown)
    }

    @Test
    public void shouldSetCommonEventFieldsWhenProvidedWithValidData() {
        // given
        var conference = new Conference();
        var conferenceDTO = new ConferenceDTO();
        conferenceDTO.setName(new ArrayList<>());
        conferenceDTO.setNameAbbreviation(new ArrayList<>());
        conferenceDTO.setPlace(new ArrayList<>());
        conferenceDTO.setCountryId(1);
        conferenceDTO.setDateFrom(FlexibleDateDTO.of(LocalDate.now()));
        conferenceDTO.setDateTo(FlexibleDateDTO.of(LocalDate.now()));
        conferenceDTO.setContributions(new ArrayList<>());

        // when
        when(countryService.findOne(1)).thenReturn(new Country());
        eventService.setEventCommonFields(conference, EventType.CONFERENCE, conferenceDTO,
            new HashSet<>());

        // then
        verify(personContributionService, times(1))
            .setPersonEventContributionForEvent(conference, EventType.CONFERENCE, conferenceDTO);
        verify(eventRepository, never()).markPresentationsChanged(any());
    }

    @Test
    public void shouldMarkPresentationsChangedWhenContributionsOfSavedEventChange() {
        // given
        var conference = new Conference();
        conference.setId(7);
        var conferenceDTO = new ConferenceDTO();
        conferenceDTO.setName(new ArrayList<>());
        conferenceDTO.setNameAbbreviation(new ArrayList<>());
        conferenceDTO.setPlace(new ArrayList<>());
        conferenceDTO.setCountryId(1);
        conferenceDTO.setDateFrom(FlexibleDateDTO.of(LocalDate.now()));
        conferenceDTO.setDateTo(FlexibleDateDTO.of(LocalDate.now()));
        conferenceDTO.setContributions(new ArrayList<>());

        // when
        when(countryService.findOne(1)).thenReturn(new Country());
        eventService.setEventCommonFields(conference, EventType.CONFERENCE, conferenceDTO,
            new HashSet<>());

        // then
        verify(eventRepository).markPresentationsChanged(7);
    }

    @Test
    public void shouldClearCommonFields() {
        var dummyMC = new MultiLingualContent(new LanguageTag(), "Content", 1);

        var conference = new Conference();
        conference.getName().add(dummyMC);
        conference.getDescription().add(dummyMC);
        conference.getKeywords().add(dummyMC);
        conference.getNameAbbreviation().add(dummyMC);
        conference.setCountry(new Country());
        conference.getPlace().add(dummyMC);
        conference.getContributions().add(new PersonEventContribution());

        eventService.clearEventCommonFields(conference);

        assertEquals(0, conference.getName().size());
        assertEquals(0, conference.getNameAbbreviation().size());
        assertNull(conference.getCountry());
        assertEquals(0, conference.getPlace().size());
        assertEquals(0, conference.getContributions().size());
    }

    @ParameterizedTest
    @CsvSource("true,false")
    public void shouldGetCommonUsageWhenEventExists(Boolean hasProceedings) {
        var eventId = 1;
        when(eventRepository.hasProceedings(eventId)).thenReturn(hasProceedings);

        var result = eventService.hasCommonUsage(eventId);

        assertEquals(hasProceedings, result);
    }

    @ParameterizedTest
    @MethodSource("shouldFindConferenceWhenSearchingWithSimpleQuery_arguments")
    public void shouldFindConferenceWhenSearchingWithSimpleQuery(EventType eventType,
                                                                 boolean returnOnlyNonSerialEvents,
                                                                 boolean returnOnlySerialEvents,
                                                                 Integer commissionInstitutionId,
                                                                 Integer commissionId,
                                                                 Boolean emptyEventsOnly,
                                                                 Boolean noContributionEventsOnly) {
        // Given
        var tokens = Arrays.asList("ključna", "ријеч", "keyword");
        var pageable = PageRequest.of(0, 10);

        when(searchService.runQuery(any(), any(), any(), any())).thenReturn(
            new PageImpl<>(List.of(new EventIndex(), new EventIndex())));

        // When
        var result =
            eventService.searchEvents(tokens, pageable, List.of(eventType),
                returnOnlyNonSerialEvents, returnOnlySerialEvents, commissionInstitutionId,
                commissionId, emptyEventsOnly, noContributionEventsOnly);

        // Then
        assertEquals(2L, result.getTotalElements());
    }

    @Test
    public void shouldFindConferenceWhenSearchingWithImportQuery() {
        // Given
        var names = Arrays.asList("name 1", "name 2");

        when(searchService.runQuery(any(), any(), any(), any())).thenReturn(
            new PageImpl<>(List.of(new EventIndex(), new EventIndex())));

        // When
        var result = eventService.searchEventsImport(
            names, "2000-01-01", "2000-01-12"
        );

        // Then
        assertEquals(2L, result.getTotalElements());
    }

    @Test
    void shouldFindEventByOldId() {
        // Given
        var oldId = 123;
        var expected = new Conference();
        when(eventRepository.findEventByOldIdsContains(oldId)).thenReturn(Optional.of(expected));

        // When
        var actual = eventService.findEventByOldId(oldId);

        // Then
        assertEquals(expected, actual);
        verify(eventRepository, times(1)).findEventByOldIdsContains(oldId);
    }

    @Test
    void shouldReturnNullWhenOldIdDoesNotExist() {
        // Given
        var oldId = 123;
        when(eventRepository.findEventByOldIdsContains(oldId)).thenReturn(Optional.empty());

        // When
        var actual = eventService.findEventByOldId(oldId);

        // Then
        assertNull(actual);
        verify(eventRepository, times(1)).findEventByOldIdsContains(oldId);
    }

    @Test
    public void shouldAddEventsRelationSuccessfully() {
        // Given
        var sourceEvent = new Conference();
        sourceEvent.setId(1);
        var targetEvent = new Conference();
        targetEvent.setId(2);
        targetEvent.setSerialEvent(true);

        var eventsRelationDTO = new EventsRelationDTO();
        eventsRelationDTO.setSourceId(1);
        eventsRelationDTO.setTargetId(2);
        eventsRelationDTO.setEventsRelationType(EventsRelationType.BELONGS_TO_SERIES);

        when(eventRepository.findById(1)).thenReturn(Optional.of(sourceEvent));
        when(eventRepository.findById(2)).thenReturn(Optional.of(targetEvent));

        // When
        eventService.addEventsRelation(eventsRelationDTO);

        // Then
        verify(eventsRelationRepository, times(1)).save(any(EventsRelation.class));
        assertNotNull(sourceEvent.getLastModification());
        verify(eventRepository).save(sourceEvent);
    }

    @Test
    public void shouldThrowExceptionWhenTargetEventIsNotSerialInBelongsToRelation() {
        // Given
        var sourceEvent = new Conference();
        sourceEvent.setId(1);
        var targetEvent = new Conference();
        targetEvent.setId(2);
        targetEvent.setSerialEvent(false);

        var eventsRelationDTO = new EventsRelationDTO();
        eventsRelationDTO.setSourceId(1);
        eventsRelationDTO.setTargetId(2);
        eventsRelationDTO.setEventsRelationType(EventsRelationType.BELONGS_TO_SERIES);

        when(eventRepository.findById(1)).thenReturn(Optional.of(sourceEvent));
        when(eventRepository.findById(2)).thenReturn(Optional.of(targetEvent));

        // When & Then
        var exception =
            assertThrows(ConferenceReferenceConstraintViolationException.class, () -> {
                eventService.addEventsRelation(eventsRelationDTO);
            });

        assertEquals("targetEventNotSerialError", exception.getMessage());
        verify(eventsRelationRepository, times(0)).save(any(EventsRelation.class));
    }

    @Test
    public void shouldThrowExceptionWhenSourceEventIsSerial() {
        // Given
        var sourceEvent = new Conference();
        sourceEvent.setId(1);
        sourceEvent.setSerialEvent(true);

        var eventsRelationDTO = new EventsRelationDTO();
        eventsRelationDTO.setSourceId(1);
        eventsRelationDTO.setTargetId(2);
        eventsRelationDTO.setEventsRelationType(EventsRelationType.BELONGS_TO_SERIES);

        when(eventRepository.findById(1)).thenReturn(Optional.of(sourceEvent));

        // When & Then
        var exception =
            assertThrows(ConferenceReferenceConstraintViolationException.class, () -> {
                eventService.addEventsRelation(eventsRelationDTO);
            });

        assertEquals("Source event cannot be serial.", exception.getMessage());
        verify(eventsRelationRepository, times(0)).save(any(EventsRelation.class));
    }

    @Test
    public void shouldThrowExceptionWhenTargetEventIsSameAsSourceEvent() {
        // Given
        var eventsRelationDTO = new EventsRelationDTO();
        eventsRelationDTO.setSourceId(1);
        eventsRelationDTO.setTargetId(1);
        eventsRelationDTO.setEventsRelationType(EventsRelationType.PART_OF);

        // When & Then
        var exception =
            assertThrows(SelfRelationException.class, () -> {
                eventService.addEventsRelation(eventsRelationDTO);
            });

        assertEquals("selfRelationEventError", exception.getMessage());
        verify(eventsRelationRepository, times(0)).save(any(EventsRelation.class));
    }

    @Test
    public void shouldThrowExceptionWhenRelationExists() {
        // Given
        var eventsRelationDTO = new EventsRelationDTO();
        eventsRelationDTO.setSourceId(1);
        eventsRelationDTO.setTargetId(2);
        eventsRelationDTO.setEventsRelationType(EventsRelationType.PART_OF);

        when(eventsRelationRepository.relationExists(1, 2)).thenReturn(true);

        // When & Then
        var exception =
            assertThrows(ConferenceReferenceConstraintViolationException.class, () -> {
                eventService.addEventsRelation(eventsRelationDTO);
            });

        assertEquals("relationAlreadyExistsError", exception.getMessage());
        verify(eventsRelationRepository, times(0)).save(any(EventsRelation.class));
    }

    @Test
    public void shouldAddEventsRelationForDifferentRelationType() {
        // Given
        var sourceEvent = new Conference();
        sourceEvent.setId(1);
        var targetEvent = new Conference();
        targetEvent.setId(2);

        var eventsRelationDTO = new EventsRelationDTO();
        eventsRelationDTO.setSourceId(1);
        eventsRelationDTO.setTargetId(2);
        eventsRelationDTO.setEventsRelationType(EventsRelationType.COLLOCATED_WITH);

        when(eventRepository.findById(1)).thenReturn(Optional.of(sourceEvent));
        when(eventRepository.findById(2)).thenReturn(Optional.of(targetEvent));

        // When
        eventService.addEventsRelation(eventsRelationDTO);

        // Then
        verify(eventsRelationRepository, times(1)).save(any(EventsRelation.class));
    }

    @Test
    public void shouldDeleteEventRelationSuccessfully() {
        // Given
        var relationId = 1;
        var relation = new EventsRelation();
        relation.setId(relationId);
        var sourceEvent = new Conference();
        sourceEvent.setId(1);
        relation.setSource(sourceEvent);

        when(eventsRelationRepository.findById(relationId)).thenReturn(Optional.of(relation));

        // When
        eventService.deleteEventsRelation(relationId);

        // Then
        verify(eventsRelationRepository, times(1)).delete(relation);
        assertNotNull(sourceEvent.getLastModification());
        verify(eventRepository).save(sourceEvent);
    }

    @Test
    public void shouldThrowNotFoundExceptionWhenRelationDoesNotExist() {
        // Given
        var relationId = 1;

        when(eventsRelationRepository.findById(relationId)).thenReturn(Optional.empty());

        // When
        var exception = assertThrows(NotFoundException.class, () -> {
            eventService.deleteEventsRelation(relationId);
        });

        // Then
        assertEquals("Relation does not exist.", exception.getMessage());
        verify(eventsRelationRepository, times(0)).delete(any());
    }

    @Test
    void shouldReadEventRelations() {
        // Given
        var oneTimeEvent = new Conference();
        oneTimeEvent.setId(2);
        oneTimeEvent.setSerialEvent(false);

        var eventId = oneTimeEvent.getId();
        when(eventRepository.findById(eventId)).thenReturn(Optional.of(oneTimeEvent));
        when(eventsRelationRepository.getRelationsForOneTimeEvent(eventId)).thenReturn(
            Stream.of(
                new EventsRelation(EventsRelationType.PART_OF, oneTimeEvent, new Conference()),
                new EventsRelation(EventsRelationType.COLLOCATED_WITH, oneTimeEvent,
                    new Conference())).collect(Collectors.toList())
        );

        // When
        var result = eventService.readEventRelations(eventId);

        // Then
        assertNotNull(result);
        assertEquals(2, result.size());
        verify(eventsRelationRepository, times(1)).getRelationsForOneTimeEvent(eventId);
    }

    @Test
    void shouldThrowExceptionWhenReadingEventRelationsForSerialEvent() {
        // Given
        var serialEvent = new Conference();
        serialEvent.setId(1);
        serialEvent.setSerialEvent(true);

        var eventId = serialEvent.getId();
        when(eventRepository.findById(eventId)).thenReturn(Optional.of(serialEvent));

        // When
        var exception = assertThrows(NotFoundException.class, () -> {
            eventService.readEventRelations(eventId);
        });

        // Then
        assertEquals("One time event with this ID does not exist.", exception.getMessage());
    }

    @Test
    void shouldReadSerialEventRelations() {
        // Given
        var serialEvent = new Conference();
        serialEvent.setId(1);
        serialEvent.setSerialEvent(true);

        var serialEventId = serialEvent.getId();
        when(eventRepository.findById(serialEventId)).thenReturn(Optional.of(serialEvent));
        when(eventsRelationRepository.getRelationsForEvent(serialEventId)).thenReturn(
            Stream.of(
                new EventsRelation(EventsRelationType.BELONGS_TO_SERIES, new Conference(),
                    serialEvent),
                new EventsRelation(EventsRelationType.BELONGS_TO_SERIES, new Conference(),
                    serialEvent)).collect(Collectors.toList())
        );

        // When
        var result = eventService.readSerialEventRelations(serialEventId);

        // Then
        assertNotNull(result);
        assertEquals(2, result.size());
        verify(eventsRelationRepository, times(1)).getRelationsForEvent(serialEventId);
    }

    @Test
    void shouldThrowExceptionWhenReadingSerialEventRelationsForOneTimeEvent() {
        // Given
        var oneTimeEvent = new Conference();
        oneTimeEvent.setId(2);
        oneTimeEvent.setSerialEvent(false);

        var eventId = oneTimeEvent.getId();
        when(eventRepository.findById(eventId)).thenReturn(Optional.of(oneTimeEvent));

        // When
        var exception = assertThrows(NotFoundException.class, () -> {
            eventService.readSerialEventRelations(eventId);
        });

        // Then
        assertEquals("Serial event with this ID does not exist.", exception.getMessage());
    }

    @Test
    void shouldReturnEventCountsBelongingToInstitution() {
        // given
        var institutionId = 1;
        when(eventIndexRepository.count()).thenReturn(100L);
        when(eventIndexRepository.countByRelatedInstitutionIds(institutionId)).thenReturn(30L);

        // when
        var result = eventService.getEventCountsBelongingToInstitution(institutionId);

        // then
        assertEquals(100L, result.a);
        assertEquals(30L, result.b);
    }

    @Test
    void shouldReturnClassifiedEventCountsForCommission() {
        // given
        var institutionId = 1;
        var commissionId = 2;
        when(eventIndexRepository.countByClassifiedBy(commissionId)).thenReturn(50L);
        when(eventIndexRepository.countByRelatedInstitutionIdsAndClassifiedBy(institutionId,
            commissionId))
            .thenReturn(20L);

        // when
        var result =
            eventService.getClassifiedEventCountsForCommission(institutionId, commissionId);

        // then
        assertEquals(50L, result.a);
        assertEquals(20L, result.b);
    }

    @Test
    void shouldEnrichEventMetadata() {
        // Given
        var oldId = 42;
        var event = new Conference();
        var startDate = LocalDate.of(2025, 1, 1);
        var endDate = LocalDate.of(2025, 1, 10);

        when(eventRepository.findEventByOldIdsContains(oldId)).thenReturn(Optional.of(event));

        // When
        eventService.enrichEventInformationFromExternalSource(oldId, startDate, endDate);

        // Then
        assertEquals(startDate, FlexibleDate.toLocalDate(event.getDateFrom()));
        assertEquals(endDate, FlexibleDate.toLocalDateEnd(event.getDateTo()));
        verify(eventRepository).findEventByOldIdsContains(oldId);
    }

    @Test
    void shouldPerformNoActionWhenGivenNoEvent() {
        // Given
        var oldId = 99;
        var startDate = LocalDate.of(2025, 2, 1);
        var endDate = LocalDate.of(2025, 2, 5);

        when(eventRepository.findEventByOldIdsContains(oldId)).thenReturn(Optional.empty());

        // When
        eventService.enrichEventInformationFromExternalSource(oldId, startDate, endDate);

        // Then
        verify(eventRepository).findEventByOldIdsContains(oldId);
        verifyNoMoreInteractions(eventRepository);
    }

    @Test
    void shouldReindexProceedingsStatusWhenEventIndexExists() {
        // Given
        var eventId = 1;
        var index = new EventIndex();
        when(eventIndexRepository.findByDatabaseId(eventId)).thenReturn(Optional.of(index));
        when(documentPublicationIndexRepository.countByEventId(eventId)).thenReturn(2L);

        // When
        eventService.reindexProceedingsStatus(eventId);

        // Then
        assertTrue(index.getHasProceedings());
        verify(eventIndexRepository, times(1)).save(index);
    }

    @Test
    void shouldSetHasProceedingsFalseWhenNoneExist() {
        // Given
        var eventId = 1;
        var index = new EventIndex();
        when(eventIndexRepository.findByDatabaseId(eventId)).thenReturn(Optional.of(index));
        when(documentPublicationIndexRepository.countByEventId(eventId)).thenReturn(0L);

        // When
        eventService.reindexProceedingsStatus(eventId);

        // Then
        assertFalse(index.getHasProceedings());
        verify(eventIndexRepository, times(1)).save(index);
    }

    @Test
    void shouldNotSaveWhenEventIndexDoesNotExist() {
        // Given
        var eventId = 1;
        when(eventIndexRepository.findByDatabaseId(eventId)).thenReturn(Optional.empty());

        // When
        eventService.reindexProceedingsStatus(eventId);

        // Then
        verify(eventIndexRepository, never()).save(any());
        verify(documentPublicationIndexRepository, never()).countByEventId(any());
    }
}
