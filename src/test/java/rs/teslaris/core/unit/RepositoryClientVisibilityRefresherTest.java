package rs.teslaris.core.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Date;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageImpl;
import org.springframework.transaction.support.TransactionOperations;
import rs.teslaris.core.applicationevent.PublicVisibilityChangedEvent;
import rs.teslaris.core.indexmodel.PersonIndex;
import rs.teslaris.core.indexrepository.PersonIndexRepository;
import rs.teslaris.core.model.person.Person;
import rs.teslaris.core.repository.person.PersonRepository;
import rs.teslaris.core.revision.RepositoryClientVisibilityRefresher;
import rs.teslaris.core.service.interfaces.commontypes.SearchService;

public class RepositoryClientVisibilityRefresherTest {

    private static final Date OLD_DATE = new Date(0);

    private SearchService<PersonIndex> searchService;

    private PersonRepository personRepository;

    private PersonIndexRepository personIndexRepository;

    private ApplicationEventPublisher applicationEventPublisher;

    private static PersonIndex index(int id) {
        var index = new PersonIndex();
        index.setDatabaseId(id);
        return index;
    }

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        searchService = mock(SearchService.class);
        personRepository = mock(PersonRepository.class);
        personIndexRepository = mock(PersonIndexRepository.class);
        applicationEventPublisher = mock(ApplicationEventPublisher.class);
    }

    private RepositoryClientVisibilityRefresher<Person, PersonIndex> refresher(
        BiConsumer<Person, PersonIndex> scopeIndexer) {
        return RepositoryClientVisibilityRefresher.<Person, PersonIndex>builder()
            .indexName("person")
            .indexClass(PersonIndex.class)
            .organisationUnitFields(List.of("employment_institutions_id_hierarchy"))
            .searchService(searchService)
            .entityRepository(personRepository)
            .indexRepository(personIndexRepository)
            .indexLookup(personIndexRepository::findByDatabaseId)
            .entityLookup(index -> personRepository.findById(index.getDatabaseId()))
            .databaseIdExtractor(PersonIndex::getDatabaseId)
            .scopeIndexer(scopeIndexer)
            .entityTypeExtractor(person -> "PERSON")
            .transactionOperations(TransactionOperations.withoutTransaction())
            .applicationEventPublisher(applicationEventPublisher)
            .build();
    }

    private Person storedPerson(int id) {
        var person = new Person();
        person.setId(id);
        person.setLastModification(OLD_DATE);
        when(personRepository.findById(id)).thenReturn(Optional.of(person));
        when(personIndexRepository.findByDatabaseId(id)).thenReturn(Optional.of(index(id)));
        return person;
    }

    @SafeVarargs
    private void stubScan(List<PersonIndex> first, List<PersonIndex>... next) {
        var stubbing = when(searchService.runQueryWithoutTotal(any(), any(),
            eq(PersonIndex.class), eq("person"), anyList())).thenReturn(new PageImpl<>(first));
        for (var page : next) {
            stubbing = stubbing.thenReturn(new PageImpl<>(page));
        }
    }

    @Test
    void shouldPublishAndTouchRecordWhoseVisibilityChanged() {
        // Given
        var person = storedPerson(1);
        stubScan(List.of(index(1)));

        // When
        refresher((record, index) -> index.setIsPubliclyVisible(false)).refresh(Set.of(5));

        // Then
        assertNotEquals(OLD_DATE, person.getLastModification());
        verify(personRepository).save(person);
        verify(applicationEventPublisher).publishEvent(
            new PublicVisibilityChangedEvent("PERSON", 1, false));
    }

    @Test
    void shouldOnlySaveIndexWhenVisibilityIsUnchanged() {
        // Given
        var person = storedPerson(1);
        stubScan(List.of(index(1)));

        // When
        refresher((record, index) -> {
        }).refresh(Set.of(5));

        // Then
        assertEquals(OLD_DATE, person.getLastModification());
        verify(personIndexRepository).save(any());
        verify(personRepository, never()).save(any());
        verify(applicationEventPublisher, never()).publishEvent(any(Object.class));
    }

    @Test
    void shouldContinueWhenOneRecordFails() {
        // Given
        storedPerson(1);
        storedPerson(2);
        stubScan(List.of(index(1), index(2)));

        // When
        refresher((record, index) -> {
            if (record.getId() == 1) {
                throw new IllegalStateException("broken");
            }
            index.setIsPubliclyVisible(false);
        }).refresh(Set.of(5));

        // Then
        verify(applicationEventPublisher).publishEvent(
            new PublicVisibilityChangedEvent("PERSON", 2, false));
    }

    @Test
    void shouldScanUntilChunkIsNotFull() {
        // Given
        stubScan(IntStream.rangeClosed(1, 500).mapToObj(
            RepositoryClientVisibilityRefresherTest::index).toList(), List.of(index(501)));

        // When
        refresher((record, index) -> {
        }).refresh(Set.of(5));

        // Then
        verify(searchService, times(2)).runQueryWithoutTotal(any(), any(), any(), any(),
            anyList());
        verify(personIndexRepository).findByDatabaseId(501);
    }
}
