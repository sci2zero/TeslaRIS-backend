package rs.teslaris.core.util.reindex;

import java.util.HashSet;
import java.util.Objects;
import java.util.function.Function;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.elasticsearch.client.elc.NativeQuery;
import org.springframework.data.elasticsearch.core.ElasticsearchOperations;
import org.springframework.data.elasticsearch.core.query.FetchSourceFilter;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class ReindexResumeSupport {

    private static final int SCROLL_SIZE = 5000;

    private final ElasticsearchOperations elasticsearchOperations;


    public <T> ReindexResumeState resolveState(boolean resume, Class<T> indexClass,
                                               Function<T, Integer> databaseIdGetter) {
        return resolveState(resume, indexClass, "databaseId", databaseIdGetter);
    }

    public <T> ReindexResumeState resolveState(boolean resume, Class<T> indexClass,
                                               String databaseIdField,
                                               Function<T, Integer> databaseIdGetter) {
        if (!resume) {
            return ReindexResumeState.fresh();
        }

        var query = NativeQuery.builder()
            .withQuery(q -> q.matchAll(m -> m))
            .withSourceFilter(new FetchSourceFilter(new String[] {databaseIdField}, null))
            .withPageable(PageRequest.of(0, SCROLL_SIZE))
            .build();

        var indexedIds = new HashSet<Integer>();
        try (var hits = elasticsearchOperations.searchForStream(query, indexClass)) {
            hits.forEachRemaining(hit -> {
                var databaseId = databaseIdGetter.apply(hit.getContent());
                if (Objects.nonNull(databaseId)) {
                    indexedIds.add(databaseId);
                }
            });
        }

        log.info("Resuming reindex of {}: {} records already indexed will be skipped.",
            indexClass.getSimpleName(), indexedIds.size());

        return new ReindexResumeState(true, indexedIds);
    }
}
