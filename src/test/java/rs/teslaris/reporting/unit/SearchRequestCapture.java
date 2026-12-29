package rs.teslaris.reporting.unit;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.verify;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch.core.SearchRequest;
import co.elastic.clients.util.ObjectBuilder;
import java.io.IOException;
import java.util.List;
import java.util.function.Function;
import org.mockito.ArgumentCaptor;

final class SearchRequestCapture {

    private SearchRequestCapture() {
    }

    @SuppressWarnings("unchecked")
    static List<String> requests(ElasticsearchClient client, Class<?> resultType)
        throws IOException {
        ArgumentCaptor<Function<SearchRequest.Builder, ObjectBuilder<SearchRequest>>> captor =
            ArgumentCaptor.forClass(Function.class);
        verify(client, atLeastOnce()).search(captor.capture(), eq((Class<Object>) resultType));

        return captor.getAllValues().stream()
            .map(request -> request.apply(new SearchRequest.Builder()).build().toString())
            .toList();
    }
}
