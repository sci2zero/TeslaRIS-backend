package rs.teslaris.reporting.unit;

import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import co.elastic.clients.elasticsearch._types.aggregations.Aggregate;
import co.elastic.clients.elasticsearch._types.aggregations.LongTermsBucket;
import co.elastic.clients.elasticsearch.core.SearchResponse;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;

final class ProjectCountAggregationMocks {

    private ProjectCountAggregationMocks() {
    }

    @SuppressWarnings("unchecked")
    static SearchResponse<Void> response(LinkedHashMap<Integer, Long> projectCounts) {
        var buckets = new ArrayList<LongTermsBucket>();
        projectCounts.forEach((contributorId, count) -> {
            var projectCount = mock(Aggregate.class, RETURNS_DEEP_STUBS);
            when(projectCount.cardinality().value()).thenReturn(count);

            var projects = mock(Aggregate.class, RETURNS_DEEP_STUBS);
            when(projects.reverseNested().aggregations())
                .thenReturn(Map.of("project_count", projectCount));

            var bucket = mock(LongTermsBucket.class);
            when(bucket.key()).thenReturn((long) contributorId);
            when(bucket.aggregations()).thenReturn(Map.of("projects", projects));
            buckets.add(bucket);
        });

        var byContributor = mock(Aggregate.class, RETURNS_DEEP_STUBS);
        when(byContributor.isLterms()).thenReturn(true);
        when(byContributor.lterms().buckets().array()).thenReturn(buckets);

        var inScope = mock(Aggregate.class, RETURNS_DEEP_STUBS);
        when(inScope.isFilter()).thenReturn(true);
        when(inScope.filter().aggregations()).thenReturn(Map.of("by_contributor", byContributor));

        var participations = mock(Aggregate.class, RETURNS_DEEP_STUBS);
        when(participations.isNested()).thenReturn(true);
        when(participations.nested().aggregations()).thenReturn(Map.of("in_scope", inScope));

        SearchResponse<Void> response = mock(SearchResponse.class);
        when(response.aggregations()).thenReturn(Map.of("participations", participations));
        return response;
    }
}
