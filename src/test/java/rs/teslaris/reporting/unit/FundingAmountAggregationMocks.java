package rs.teslaris.reporting.unit;

import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import co.elastic.clients.elasticsearch._types.FieldValue;
import co.elastic.clients.elasticsearch._types.aggregations.Aggregate;
import co.elastic.clients.elasticsearch._types.aggregations.LongTermsBucket;
import co.elastic.clients.elasticsearch._types.aggregations.StringTermsBucket;
import co.elastic.clients.elasticsearch.core.SearchResponse;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;

final class FundingAmountAggregationMocks {

    private FundingAmountAggregationMocks() {
    }

    @SuppressWarnings("unchecked")
    static SearchResponse<Void> response(
        LinkedHashMap<String, LinkedHashMap<Integer, Double>> totalsByCurrency) {
        var currencyBuckets = new ArrayList<StringTermsBucket>();
        totalsByCurrency.forEach((currencyCode, totals) -> {
            var contributorBuckets = new ArrayList<LongTermsBucket>();
            totals.forEach((contributorId, total) -> {
                var sum = mock(Aggregate.class, RETURNS_DEEP_STUBS);
                when(sum.sum().value()).thenReturn(total);

                var bucket = mock(LongTermsBucket.class);
                when(bucket.key()).thenReturn((long) contributorId);
                when(bucket.aggregations()).thenReturn(Map.of("total", sum));
                contributorBuckets.add(bucket);
            });

            var byContributor = mock(Aggregate.class, RETURNS_DEEP_STUBS);
            when(byContributor.isLterms()).thenReturn(true);
            when(byContributor.lterms().buckets().array()).thenReturn(contributorBuckets);

            var currencyBucket = mock(StringTermsBucket.class);
            when(currencyBucket.key()).thenReturn(FieldValue.of(currencyCode));
            when(currencyBucket.aggregations())
                .thenReturn(Map.of("by_contributor", byContributor));
            currencyBuckets.add(currencyBucket);
        });

        var byCurrency = mock(Aggregate.class, RETURNS_DEEP_STUBS);
        when(byCurrency.isSterms()).thenReturn(true);
        when(byCurrency.sterms().buckets().array()).thenReturn(currencyBuckets);

        var inScope = mock(Aggregate.class, RETURNS_DEEP_STUBS);
        when(inScope.isFilter()).thenReturn(true);
        when(inScope.filter().aggregations()).thenReturn(Map.of("by_currency", byCurrency));

        var amounts = mock(Aggregate.class, RETURNS_DEEP_STUBS);
        when(amounts.isNested()).thenReturn(true);
        when(amounts.nested().aggregations()).thenReturn(Map.of("in_scope", inScope));

        SearchResponse<Void> response = mock(SearchResponse.class);
        when(response.aggregations()).thenReturn(Map.of("amounts", amounts));
        return response;
    }
}
