package rs.teslaris.reporting.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static rs.teslaris.reporting.unit.ProjectParticipationSources.project;
import static rs.teslaris.reporting.unit.ProjectParticipationSources.unitParticipation;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.IOException;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import rs.teslaris.core.indexmodel.OrganisationUnitIndex;
import rs.teslaris.core.indexrepository.OrganisationUnitIndexRepository;
import rs.teslaris.reporting.dto.OrganisationUnitCollaborationNetworkDTO;
import rs.teslaris.reporting.dto.OrganisationUnitNode;
import rs.teslaris.reporting.service.impl.visualizations.OrganisationUnitCollaborationNetworkServiceImpl;

@SpringBootTest
class OrganisationUnitCollaborationNetworkServiceTest {

    private static final ObjectNode FIRST_PROJECT = project(10,
        unitParticipation(1, "2022-01-01", null),
        unitParticipation(2, "2022-01-01", null));

    private static final ObjectNode SECOND_PROJECT = project(11,
        unitParticipation(11, "2022-01-01", null, 1),
        unitParticipation(2, "2022-01-01", null));

    private static final ObjectNode PARTNER_PROJECT = project(12,
        unitParticipation(2, "2022-01-01", null),
        unitParticipation(3, "2022-01-01", null));

    @Mock
    private ElasticsearchClient elasticsearchClient;

    @Mock
    private OrganisationUnitIndexRepository organisationUnitIndexRepository;

    @InjectMocks
    private OrganisationUnitCollaborationNetworkServiceImpl collaborationNetworkService;


    private static void anonymousRequest() {
        RequestContextHolder.setRequestAttributes(
            new ServletRequestAttributes(new MockHttpServletRequest()));
        SecurityContextHolder.clearContext();
    }

    private static void loggedInUser() {
        anonymousRequest();
        SecurityContextHolder.getContext().setAuthentication(
            new UsernamePasswordAuthenticationToken("user", null, List.of()));
    }

    private static OrganisationUnitIndex unit(Integer id, boolean publiclyVisible) {
        var unit = new OrganisationUnitIndex();
        unit.setDatabaseId(id);
        unit.setNameSr("Jedinica " + id);
        unit.setNameOther("Unit " + id);
        unit.setIsPubliclyVisible(publiclyVisible);
        return unit;
    }

    private static Set<String> nodeIds(OrganisationUnitCollaborationNetworkDTO network) {
        return network.nodes().stream().map(OrganisationUnitNode::id).collect(Collectors.toSet());
    }

    private void givenUnits(OrganisationUnitIndex... units) {
        when(organisationUnitIndexRepository.findByDatabaseIdIn(anyList(), any(Pageable.class)))
            .thenAnswer(invocation -> {
                List<Integer> requestedIds = invocation.getArgument(0);
                return new PageImpl<>(Arrays.stream(units)
                    .filter(unit -> requestedIds.contains(unit.getDatabaseId()))
                    .toList());
            });
    }

    @SuppressWarnings("unchecked")
    private void givenProjects(ObjectNode[] first, ObjectNode[]... following)
        throws IOException {
        var firstResponse = ProjectParticipationSources.response(first);
        var followingResponses = Arrays.stream(following)
            .map(ProjectParticipationSources::response)
            .toList();

        var stubbing = when(
            elasticsearchClient.search(any(Function.class), eq(ObjectNode.class)))
            .thenReturn(firstResponse);
        for (var response : followingResponses) {
            stubbing = stubbing.thenReturn(response);
        }
    }

    @AfterEach
    void resetRequest() {
        RequestContextHolder.resetRequestAttributes();
        SecurityContextHolder.clearContext();
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 3})
    void shouldRejectInvalidDepth(int depth) {
        // when & then
        assertThrows(IllegalArgumentException.class,
            () -> collaborationNetworkService.findCollaborationNetwork(1, depth, 2020, 2024));
    }

    @Test
    void shouldUseDistinctSharedProjectsOfSubHierarchyAsWeight() throws IOException {
        // given
        loggedInUser();
        givenUnits(unit(1, true), unit(2, true));
        givenProjects(new ObjectNode[] {FIRST_PROJECT, SECOND_PROJECT});

        // when
        var result = collaborationNetworkService.findCollaborationNetwork(1, 1, 2020, 2024);

        // then
        assertEquals(Set.of("1", "2"), nodeIds(result));
        assertEquals(1, result.links().size());
        assertEquals(2L, result.links().getFirst().value());
    }

    @Test
    void shouldExpandPartnersOnSecondLevel() throws IOException {
        // given
        loggedInUser();
        givenUnits(unit(1, true), unit(2, true), unit(3, true));
        givenProjects(new ObjectNode[] {FIRST_PROJECT},
            new ObjectNode[] {FIRST_PROJECT, PARTNER_PROJECT});

        // when
        var result = collaborationNetworkService.findCollaborationNetwork(1, 2, 2020, 2024);

        // then
        assertEquals(Set.of("1", "2", "3"), nodeIds(result));
        assertEquals(2, result.links().size());
        assertEquals("2", result.links().getLast().source());
        assertEquals("3", result.links().getLast().target());
        assertEquals(2, result.nodes().stream()
            .filter(node -> node.id().equals("3")).findFirst().orElseThrow().category());
    }

    @Test
    @SuppressWarnings("unchecked")
    void shouldReturnEmptyNetworkForHiddenUnitWhenAnonymous() throws IOException {
        // given
        anonymousRequest();
        givenUnits(unit(1, false));

        // when
        var result = collaborationNetworkService.findCollaborationNetwork(1, 1, 2020, 2024);

        // then
        assertTrue(result.nodes().isEmpty());
        assertTrue(result.links().isEmpty());
        verify(elasticsearchClient, never()).search(any(Function.class), eq(ObjectNode.class));
    }

    @Test
    void shouldLeaveOutHiddenPartnersAndProjectsWhenAnonymous() throws IOException {
        // given
        anonymousRequest();
        givenUnits(unit(1, true), unit(2, false));
        givenProjects(new ObjectNode[] {FIRST_PROJECT});

        // when
        var result = collaborationNetworkService.findCollaborationNetwork(1, 1, 2020, 2024);

        // then
        assertEquals(Set.of("1"), nodeIds(result));
        assertTrue(result.links().isEmpty());
        assertTrue(SearchRequestCapture.requests(elasticsearchClient, ObjectNode.class).getFirst()
            .contains("is_publicly_visible"));
    }

    @Test
    void shouldShowHiddenPartnersToLoggedInUser() throws IOException {
        // given
        loggedInUser();
        givenUnits(unit(1, false), unit(2, false));
        givenProjects(new ObjectNode[] {FIRST_PROJECT});

        // when
        var result = collaborationNetworkService.findCollaborationNetwork(1, 1, 2020, 2024);

        // then
        assertEquals(Set.of("1", "2"), nodeIds(result));
    }

    @Test
    @SuppressWarnings("unchecked")
    void shouldReturnOnlyRootWhenSearchFails() throws IOException {
        // given
        loggedInUser();
        givenUnits(unit(1, true));
        when(elasticsearchClient.search(any(Function.class), eq(ObjectNode.class)))
            .thenThrow(new IOException("ES failure"));

        // when
        var result = collaborationNetworkService.findCollaborationNetwork(1, 1, 2020, 2024);

        // then
        assertEquals(Set.of("1"), nodeIds(result));
        assertTrue(result.links().isEmpty());
    }

    @Test
    void shouldFindSharedProjectIdsMatchingEdge() throws IOException {
        // given
        loggedInUser();
        givenProjects(new ObjectNode[] {FIRST_PROJECT, SECOND_PROJECT});

        // when
        var shared = collaborationNetworkService.findSharedProjectIds(1, 2, 2020, 2024);
        var notShared = collaborationNetworkService.findSharedProjectIds(1, 3, 2020, 2024);

        // then
        assertEquals(Set.of(10, 11), shared);
        assertTrue(notShared.isEmpty());
    }
}
