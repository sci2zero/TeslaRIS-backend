package rs.teslaris.core.service.interfaces.document;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import rs.teslaris.core.dto.document.EventDTO;
import rs.teslaris.core.dto.document.EventsRelationDTO;
import rs.teslaris.core.indexmodel.EventIndex;
import rs.teslaris.core.indexmodel.EventType;
import rs.teslaris.core.model.document.Event;
import rs.teslaris.core.service.interfaces.JPAService;
import rs.teslaris.core.util.functional.Pair;
import rs.teslaris.core.util.visibility.VisibilityFilter;

@Service
public interface EventService extends JPAService<Event> {

    Event findEventByOldId(Integer eventId);

    void setEventCommonFields(Event event, EventType eventType, EventDTO eventDTO,
                              HashSet<Integer> oldContributorIds);

    HashSet<Integer> clearEventCommonFields(Event event);

    Boolean hasCommonUsage(Integer eventId);

    default Page<EventIndex> searchEvents(List<String> tokens, Pageable pageable,
                                          List<EventType> eventTypes,
                                          Boolean returnOnlyNonSerialEvents,
                                          Boolean returnOnlySerialEvents,
                                          Integer commissionInstitutionId,
                                          Integer commissionId, Boolean emptyEventsOnly,
                                          Boolean noContributionEventsOnly) {
        return searchEvents(tokens, pageable, eventTypes, returnOnlyNonSerialEvents,
            returnOnlySerialEvents, commissionInstitutionId, commissionId, emptyEventsOnly,
            noContributionEventsOnly, VisibilityFilter.ALL);
    }

    Page<EventIndex> searchEvents(List<String> tokens, Pageable pageable,
                                  List<EventType> eventTypes, Boolean returnOnlyNonSerialEvents,
                                  Boolean returnOnlySerialEvents, Integer commissionInstitutionId,
                                  Integer commissionId, Boolean emptyEventsOnly,
                                  Boolean noContributionEventsOnly,
                                  VisibilityFilter visibilityFilter);

    Page<EventIndex> searchEventsImport(List<String> names, String dateFrom, String dateTo);

    List<EventsRelationDTO> readEventRelations(Integer eventId);

    List<EventsRelationDTO> readSerialEventRelations(Integer serialEventId);

    void addEventsRelation(EventsRelationDTO eventsRelationDTO);

    void deleteEventsRelation(Integer relationId);

    Pair<Long, Long> getEventCountsBelongingToInstitution(Integer institutionId);

    Pair<Long, Long> getClassifiedEventCountsForCommission(Integer institutionId,
                                                           Integer commissionId);

    void enrichEventInformationFromExternalSource(Integer oldId, LocalDate startDate,
                                                  LocalDate endDate);

    void indexActiveEmploymentRelations(EventIndex index, Integer eventId);

    void deleteIndexes();

    void reindexProceedingsStatus(Integer eventId);
}
