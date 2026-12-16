package rs.teslaris.reporting.unit;

import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import co.elastic.clients.elasticsearch.core.SearchResponse;
import co.elastic.clients.elasticsearch.core.search.Hit;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.Arrays;
import java.util.List;

final class ProjectParticipationSources {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private ProjectParticipationSources() {
    }

    static ObjectNode participation(Integer personId, String dateFrom, String dateTo) {
        var node = MAPPER.createObjectNode();
        if (personId != null) {
            node.put("person_id", personId);
        }
        node.put("date_from", dateFrom);
        if (dateTo != null) {
            node.put("date_to", dateTo);
        }
        return node;
    }

    static ObjectNode unitParticipation(Integer organisationUnitId, String dateFrom,
                                        String dateTo, Integer... superUnitIds) {
        var node = participation(null, dateFrom, dateTo);
        node.put("organisation_unit_id", organisationUnitId);
        var hierarchyIds = node.putArray("organisation_unit_hierarchy_ids");
        hierarchyIds.add(organisationUnitId);
        Arrays.stream(superUnitIds).forEach(hierarchyIds::add);
        return node;
    }

    static ObjectNode project(Integer projectId, ObjectNode... participations) {
        var node = MAPPER.createObjectNode();
        node.put("databaseId", projectId);
        var participationArray = node.putArray("participations");
        Arrays.stream(participations).forEach(participationArray::add);
        return node;
    }

    @SuppressWarnings("unchecked")
    static SearchResponse<ObjectNode> response(ObjectNode... projects) {
        SearchResponse<ObjectNode> response = mock(SearchResponse.class, RETURNS_DEEP_STUBS);
        List<Hit<ObjectNode>> hits = Arrays.stream(projects).map(project -> {
            Hit<ObjectNode> hit = mock(Hit.class);
            when(hit.source()).thenReturn(project);
            return hit;
        }).toList();
        when(response.hits().hits()).thenReturn(hits);
        return response;
    }
}
