package rs.teslaris.reporting.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch._types.aggregations.Aggregate;
import co.elastic.clients.elasticsearch._types.aggregations.Buckets;
import co.elastic.clients.elasticsearch._types.aggregations.LongTermsAggregate;
import co.elastic.clients.elasticsearch._types.aggregations.LongTermsBucket;
import co.elastic.clients.elasticsearch.core.SearchRequest;
import co.elastic.clients.elasticsearch.core.SearchResponse;
import co.elastic.clients.elasticsearch.core.search.Hit;
import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import rs.teslaris.core.indexmodel.DocumentPublicationIndex;
import rs.teslaris.core.indexmodel.PersonIndex;
import rs.teslaris.core.indexrepository.PersonIndexRepository;
import rs.teslaris.core.service.interfaces.commontypes.SearchService;
import rs.teslaris.reporting.dto.CollaborationNetworkDTO;
import rs.teslaris.reporting.service.impl.visualizations.PersonCollaborationNetworkServiceImpl;
import rs.teslaris.reporting.utility.CollaborationType;

@SpringBootTest
class PersonCollaborationNetworkServiceTest {

    @Mock
    private ElasticsearchClient elasticsearchClient;

    @Mock
    private PersonIndexRepository personIndexRepository;

    @Mock
    private SearchService<DocumentPublicationIndex> searchService;

    @InjectMocks
    private PersonCollaborationNetworkServiceImpl collaborationService;

    private static void anonymousRequest() {
        RequestContextHolder.setRequestAttributes(
            new ServletRequestAttributes(new MockHttpServletRequest()));
    }

    @SuppressWarnings("unchecked")
    private static SearchResponse<PersonIndex> visiblePersons(Integer... personIds) {
        SearchResponse<PersonIndex> response = mock(SearchResponse.class, RETURNS_DEEP_STUBS);
        List<Hit<PersonIndex>> hits = Arrays.stream(personIds).map(personId -> {
            var person = new PersonIndex();
            person.setDatabaseId(personId);
            Hit<PersonIndex> hit = mock(Hit.class);
            when(hit.source()).thenReturn(person);
            return hit;
        }).toList();
        when(response.hits().hits()).thenReturn(hits);
        return response;
    }

    @SuppressWarnings("unchecked")
    private static SearchResponse<Void> collaborators(Long... collaboratorIds) {
        var buckets = Arrays.stream(collaboratorIds)
            .map(id -> new LongTermsBucket.Builder().key(id).docCount(2L).build())
            .toList();
        var termsAgg = new LongTermsAggregate.Builder()
            .buckets(new Buckets.Builder<LongTermsBucket>().array(buckets).build())
            .build();

        SearchResponse<Void> response = mock(SearchResponse.class);
        when(response.aggregations()).thenReturn(
            Map.of("collaborators", Aggregate.of(a -> a.lterms(termsAgg))));
        return response;
    }

    private static Set<String> nodeIds(CollaborationNetworkDTO network) {
        return network.nodes().stream().map(node -> node.id()).collect(Collectors.toSet());
    }

    @Test
    void shouldReturnEmptyNetworkWhenDepthIsInvalid() {
        var result =
            collaborationService.findCollaborationNetwork(1, 0, CollaborationType.COAUTHORSHIP,
                2020, 2024);
        assertNotNull(result);
        assertTrue(result.nodes().isEmpty());
        assertTrue(result.links().isEmpty());
    }

    @Test
    void shouldReturnEmptyNetworkWhenEsThrowsException() throws IOException {
        when(elasticsearchClient.search(any(SearchRequest.class), eq(Void.class)))
            .thenThrow(new IOException("ES failure"));

        var result =
            collaborationService.findCollaborationNetwork(1, 1, CollaborationType.COAUTHORSHIP,
                2020, 2024);

        assertNotNull(result);
        assertTrue(result.nodes().isEmpty());
        assertTrue(result.links().isEmpty());
    }

    @Test
    void shouldReturnNetworkWithSingleNodeWhenNoCollaborators() throws IOException {
        var emptyAgg = new LongTermsAggregate.Builder()
            .buckets(new Buckets.Builder<LongTermsBucket>().array(List.of()).build())
            .build();

        var response = mock(SearchResponse.class);
        when(response.aggregations()).thenReturn(
            Map.of("collaborators", Aggregate.of(a -> a.lterms(emptyAgg)))
        );
        when(elasticsearchClient.search(any(SearchRequest.class), eq(Void.class)))
            .thenReturn(response);

        var person = new PersonIndex();
        person.setDatabaseId(1);
        person.setName("Dr. Solo");
        when(personIndexRepository.findByDatabaseIdIn(anyList(), any(Pageable.class)))
            .thenReturn(new PageImpl<>(List.of(person)));

        var result =
            collaborationService.findCollaborationNetwork(1, 1, CollaborationType.COAUTHORSHIP,
                2020, 2024);

        assertNotNull(result.nodes());
        assertTrue(result.links().isEmpty());
    }

    @Test
    void shouldBuildNetworkWhenCollaboratorsExist() throws IOException {
        var bucket = new LongTermsBucket.Builder().key(2L).docCount(3L).build();
        var termsAgg = new LongTermsAggregate.Builder()
            .buckets(new Buckets.Builder<LongTermsBucket>().array(List.of(bucket)).build())
            .build();

        var response = mock(SearchResponse.class);
        when(response.aggregations()).thenReturn(
            Map.of("collaborators", Aggregate.of(a -> a.lterms(termsAgg)))
        );
        when(elasticsearchClient.search(any(SearchRequest.class), eq(Void.class)))
            .thenReturn(response);

        var p1 = new PersonIndex();
        p1.setDatabaseId(1);
        p1.setName("Author A");
        var p2 = new PersonIndex();
        p2.setDatabaseId(2);
        p2.setName("Author B");
        when(personIndexRepository.findByDatabaseIdIn(anyList(), any(Pageable.class)))
            .thenReturn(new PageImpl<>(List.of(p1, p2)));

        var result =
            collaborationService.findCollaborationNetwork(1, 1, CollaborationType.COAUTHORSHIP,
                2020, 2024);

        assertNotNull(result.nodes());
        assertNotNull(result.links());
    }

    @Test
    void shouldRunQueryWithCorrectParamsWhenValidInputGiven() {
        var sourcePersonId = 1;
        var targetPersonId = 2;
        var collaborationType = CollaborationType.COAUTHORSHIP.name();
        var pageable = PageRequest.of(0, 10);
        var expectedPage = new PageImpl<DocumentPublicationIndex>(List.of());

        when(searchService.runQuery(any(), eq(pageable), eq(DocumentPublicationIndex.class),
            eq("document_publication")))
            .thenReturn(expectedPage);

        var result = collaborationService.findPublicationsForCollaboration(sourcePersonId,
            targetPersonId, collaborationType, 2020, 2024, pageable);

        assertEquals(expectedPage, result);
        verify(searchService).runQuery(any(), eq(pageable), eq(DocumentPublicationIndex.class),
            eq("document_publication"));
    }

    @Test
    void shouldThrowIllegalArgumentExceptionWhenSourcePersonIdIsNull() {
        var targetPersonId = 2;
        var collaborationType = CollaborationType.COAUTHORSHIP.name();
        var pageable = PageRequest.of(0, 10);

        assertThrows(IllegalArgumentException.class, () ->
            collaborationService.findPublicationsForCollaboration(null, targetPersonId,
                collaborationType, 2020, 2024, pageable)
        );
    }

    @Test
    void shouldThrowIllegalArgumentExceptionWhenTargetPersonIdIsNull() {
        var sourcePersonId = 1;
        var collaborationType = CollaborationType.COAUTHORSHIP.name();
        var pageable = PageRequest.of(0, 10);

        assertThrows(IllegalArgumentException.class, () ->
            collaborationService.findPublicationsForCollaboration(sourcePersonId, null,
                collaborationType, 2020, 2024, pageable)
        );
    }

    @Test
    void shouldThrowIllegalArgumentExceptionWhenCollaborationTypeIsInvalid() {
        var sourcePersonId = 1;
        var targetPersonId = 2;
        var pageable = PageRequest.of(0, 10);

        assertThrows(IllegalArgumentException.class, () ->
            collaborationService.findPublicationsForCollaboration(sourcePersonId,
                targetPersonId, "INVALID_TYPE", 2020, 2024, pageable)
        );
    }

    @AfterEach
    void resetRequest() {
        RequestContextHolder.resetRequestAttributes();
        SecurityContextHolder.clearContext();
    }

    @Test
    @SuppressWarnings("unchecked")
    void shouldReturnEmptyNetworkForHiddenRootPersonForAnonymousUser() throws IOException {
        anonymousRequest();
        var noVisiblePersons = visiblePersons();
        when(elasticsearchClient.search(any(Function.class), eq(PersonIndex.class)))
            .thenReturn(noVisiblePersons);

        var result =
            collaborationService.findCollaborationNetwork(1, 1, CollaborationType.COAUTHORSHIP,
                2020, 2024);

        assertTrue(result.nodes().isEmpty());
        assertTrue(result.links().isEmpty());
        verify(elasticsearchClient, never()).search(any(Function.class), eq(Void.class));
    }

    @Test
    @SuppressWarnings("unchecked")
    void shouldDropHiddenCollaboratorsAndHiddenPublicationsForAnonymousUser()
        throws IOException {
        anonymousRequest();
        var rootVisible = visiblePersons(1);
        var onlySecondVisible = visiblePersons(2);
        when(elasticsearchClient.search(any(Function.class), eq(PersonIndex.class)))
            .thenReturn(rootVisible, onlySecondVisible);
        var collaboratorResponse = collaborators(2L, 3L);
        when(elasticsearchClient.search(any(Function.class), eq(Void.class)))
            .thenReturn(collaboratorResponse);
        when(personIndexRepository.findByDatabaseIdIn(anyList(), any(Pageable.class)))
            .thenReturn(new PageImpl<>(List.of()));

        var result =
            collaborationService.findCollaborationNetwork(1, 1, CollaborationType.COAUTHORSHIP,
                2020, 2024);

        assertEquals(Set.of("1", "2"), nodeIds(result));
        assertEquals(1, result.links().size());
        assertTrue(SearchRequestCapture.requests(elasticsearchClient, Void.class).getFirst()
            .contains("is_publicly_visible"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void shouldUseApprovedPublicationsAndKeepAllPersonsForLoggedInUser() throws IOException {
        anonymousRequest();
        SecurityContextHolder.getContext().setAuthentication(
            new UsernamePasswordAuthenticationToken("researcher", null, List.of()));
        var collaboratorResponse = collaborators(2L, 3L);
        when(elasticsearchClient.search(any(Function.class), eq(Void.class)))
            .thenReturn(collaboratorResponse);
        when(personIndexRepository.findByDatabaseIdIn(anyList(), any(Pageable.class)))
            .thenReturn(new PageImpl<>(List.of()));

        var result =
            collaborationService.findCollaborationNetwork(1, 1, CollaborationType.COAUTHORSHIP,
                2020, 2024);

        assertEquals(Set.of("1", "2", "3"), nodeIds(result));
        var collaboratorRequest =
            SearchRequestCapture.requests(elasticsearchClient, Void.class).getFirst();
        assertTrue(collaboratorRequest.contains("is_approved"));
        assertFalse(collaboratorRequest.contains("is_publicly_visible"));
        verify(elasticsearchClient, never()).search(any(Function.class), eq(PersonIndex.class));
    }
}
