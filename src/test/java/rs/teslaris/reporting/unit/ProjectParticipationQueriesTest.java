package rs.teslaris.reporting.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import co.elastic.clients.elasticsearch.core.SearchResponse;
import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import rs.teslaris.reporting.utility.ProjectParticipationQueries;

class ProjectParticipationQueriesTest {

    @Test
    void shouldReadProjectCountsInLeaderboardOrder() {
        var counts = new LinkedHashMap<Integer, Long>();
        counts.put(7, 5L);
        counts.put(3, 2L);

        var result =
            ProjectParticipationQueries.readProjectCounts(ProjectCountAggregationMocks.response(
                counts));

        assertEquals(2, result.size());
        assertEquals(7, result.get(0).a);
        assertEquals(5L, result.get(0).b);
        assertEquals(3, result.get(1).a);
        assertEquals(2L, result.get(1).b);
    }

    @Test
    @SuppressWarnings("unchecked")
    void shouldReadNoCountsWhenAggregationIsMissing() {
        SearchResponse<Void> response = mock(SearchResponse.class);
        when(response.aggregations()).thenReturn(Map.of());

        var result = ProjectParticipationQueries.readProjectCounts(response);

        assertTrue(result.isEmpty());
    }

    @Test
    void shouldReadNoCountsWithoutResponse() {
        assertTrue(ProjectParticipationQueries.readProjectCounts(null).isEmpty());
    }
}
