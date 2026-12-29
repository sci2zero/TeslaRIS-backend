package rs.teslaris.project.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch.core.SearchResponse;
import co.elastic.clients.elasticsearch.core.search.Hit;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.IOException;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.List;
import java.util.function.Function;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.springframework.boot.test.context.SpringBootTest;
import rs.teslaris.core.service.interfaces.institution.OrganisationUnitService;
import rs.teslaris.project.service.impl.project.ProjectActivityLookupImpl;

@SpringBootTest
public class ProjectActivityLookupTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    @Mock
    private ElasticsearchClient elasticsearchClient;

    @Mock
    private OrganisationUnitService organisationUnitService;

    @InjectMocks
    private ProjectActivityLookupImpl projectActivityLookup;


    private static ObjectNode participation(Integer personId, Integer unitId, String dateFrom,
                                            String dateTo) {
        var node = MAPPER.createObjectNode();
        if (personId != null) {
            node.put("person_id", personId);
        }
        if (unitId != null) {
            node.put("organisation_unit_id", unitId);
        }
        if (dateFrom != null) {
            node.put("date_from", dateFrom);
        }
        if (dateTo != null) {
            node.put("date_to", dateTo);
        }
        return node;
    }

    private static ObjectNode project(Integer projectId, ObjectNode... participations) {
        var node = MAPPER.createObjectNode();
        node.put("databaseId", projectId);
        var array = node.putArray("participations");
        Arrays.stream(participations).forEach(array::add);
        return node;
    }

    @SuppressWarnings("unchecked")
    private static SearchResponse<ObjectNode> response(ObjectNode... sources) {
        SearchResponse<ObjectNode> response = mock(SearchResponse.class, RETURNS_DEEP_STUBS);
        List<Hit<ObjectNode>> hits = Arrays.stream(sources).map(source -> {
            Hit<ObjectNode> hit = mock(Hit.class);
            when(hit.source()).thenReturn(source);
            return hit;
        }).toList();
        when(response.hits().hits()).thenReturn(hits);
        return response;
    }

    @Test
    @SuppressWarnings("unchecked")
    public void shouldReturnOnlyParticipationsOfPerson() throws IOException {
        // given
        var response = response(project(10,
            participation(1, null, "2022-01-01", "2023-12-31"),
            participation(2, null, "2020-01-01", null),
            participation(null, 5, "2022-01-01", null)));
        when(elasticsearchClient.search(any(Function.class), eq(ObjectNode.class)))
            .thenReturn(response);

        // when
        var result = projectActivityLookup.findParticipationPeriodsForPerson(1);

        // then
        assertEquals(1, result.size());
        assertEquals(10, result.getFirst().projectId());
        assertEquals(LocalDate.of(2022, 1, 1), result.getFirst().projectDateFrom());
        assertEquals(LocalDate.of(2023, 12, 31), result.getFirst().projectDateTo());
        assertNull(result.getFirst().contributionDateFrom());
        assertNull(result.getFirst().contributionDateTo());
    }

    @Test
    @SuppressWarnings("unchecked")
    public void shouldReturnParticipationsOfOrganisationUnitSubHierarchy() throws IOException {
        // given
        when(organisationUnitService.getOrganisationUnitIdsFromSubHierarchy(1))
            .thenReturn(List.of(1, 2));
        var response = response(project(10,
            participation(null, 2, "2022-01-01", null),
            participation(null, 9, "2022-01-01", null),
            participation(1, null, "2022-01-01", null)));
        when(elasticsearchClient.search(any(Function.class), eq(ObjectNode.class)))
            .thenReturn(response);

        // when
        var result = projectActivityLookup.findParticipationPeriodsForOrganisationUnit(1);

        // then
        assertEquals(1, result.size());
        assertEquals(10, result.getFirst().projectId());
        assertNull(result.getFirst().projectDateTo());
    }

    @Test
    @SuppressWarnings("unchecked")
    public void shouldReadDatesStoredAsEpochMillis() throws IOException {
        // given
        var node = participation(1, null, null, null);
        node.put("date_from",
            LocalDate.of(2021, 3, 1).atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli());
        var response = response(project(10, node));
        when(elasticsearchClient.search(any(Function.class), eq(ObjectNode.class)))
            .thenReturn(response);

        // when
        var result = projectActivityLookup.findParticipationPeriodsForPerson(1);

        // then
        assertEquals(LocalDate.of(2021, 3, 1), result.getFirst().projectDateFrom());
    }

    @Test
    @SuppressWarnings("unchecked")
    public void shouldReturnNothingWhenSearchFails() throws IOException {
        // given
        when(elasticsearchClient.search(any(Function.class), eq(ObjectNode.class)))
            .thenThrow(new IOException("down"));

        // when
        var result = projectActivityLookup.findParticipationPeriodsForPerson(1);

        // then
        assertTrue(result.isEmpty());
    }

    @Test
    @SuppressWarnings("unchecked")
    public void shouldNotSearchForOrganisationUnitWithoutHierarchy() throws IOException {
        // given
        when(organisationUnitService.getOrganisationUnitIdsFromSubHierarchy(1))
            .thenReturn(List.of());

        // when
        var result = projectActivityLookup.findParticipationPeriodsForOrganisationUnit(1);

        // then
        assertTrue(result.isEmpty());
        verify(elasticsearchClient, never()).search(any(Function.class), eq(ObjectNode.class));
    }
}
