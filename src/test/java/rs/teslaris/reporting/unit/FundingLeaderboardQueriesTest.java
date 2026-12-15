package rs.teslaris.reporting.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import co.elastic.clients.elasticsearch.core.SearchResponse;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import rs.teslaris.reporting.utility.FundingLeaderboardQueries;

class FundingLeaderboardQueriesTest {

    @Test
    void shouldReadAmountsForEachCurrencyInLeaderboardOrder() {
        var euro = new LinkedHashMap<Integer, Double>();
        euro.put(1, 150000.0);
        euro.put(2, 20000.0);
        var dollar = new LinkedHashMap<Integer, Double>();
        dollar.put(3, 75000.0);
        var totals = new LinkedHashMap<String, LinkedHashMap<Integer, Double>>();
        totals.put("EUR", euro);
        totals.put("USD", dollar);

        var result =
            FundingLeaderboardQueries.readAmounts(FundingAmountAggregationMocks.response(totals));

        assertEquals(2, result.size());
        assertEquals("EUR", result.get(0).a);
        assertEquals(1, result.get(0).b.get(0).a);
        assertEquals(150000.0, result.get(0).b.get(0).b);
        assertEquals(2, result.get(0).b.get(1).a);
        assertEquals("USD", result.get(1).a);
        assertEquals(75000.0, result.get(1).b.getFirst().b);
    }

    @Test
    @SuppressWarnings("unchecked")
    void shouldReadNothingWhenAggregationIsMissing() {
        SearchResponse<Void> response = mock(SearchResponse.class);
        when(response.aggregations()).thenReturn(Map.of());

        assertTrue(FundingLeaderboardQueries.readAmounts(response).isEmpty());
        assertTrue(FundingLeaderboardQueries.readAmounts(null).isEmpty());
    }

    @Test
    void shouldFilterFundingsByStartYearAndHiddenProjects() {
        var query = FundingLeaderboardQueries.fundingsStartingIn(2022, 2024,
            List.of(7)).toString();

        assertTrue(query.contains("date_from"));
        assertTrue(query.contains("2022-01-01"));
        assertTrue(query.contains("2024-12-31"));
        assertTrue(query.contains("project_id"));
    }
}
