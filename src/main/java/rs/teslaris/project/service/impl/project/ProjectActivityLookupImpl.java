package rs.teslaris.project.service.impl.project;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch._types.ElasticsearchException;
import co.elastic.clients.elasticsearch._types.FieldValue;
import co.elastic.clients.elasticsearch._types.query_dsl.Query;
import co.elastic.clients.elasticsearch.core.search.Hit;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import rs.teslaris.core.dto.project.ProjectParticipationPeriodDTO;
import rs.teslaris.core.service.interfaces.institution.OrganisationUnitService;
import rs.teslaris.core.service.interfaces.project.ProjectActivityLookup;
import rs.teslaris.core.util.search.IndexSourceReader;
import rs.teslaris.core.util.visibility.PublicVisibilityQueries;

@Service
@RequiredArgsConstructor
@Slf4j
public class ProjectActivityLookupImpl implements ProjectActivityLookup {

    private static final int MAX_PROJECTS = 10000;

    private final ElasticsearchClient elasticsearchClient;

    private final OrganisationUnitService organisationUnitService;


    @Override
    public List<ProjectParticipationPeriodDTO> findParticipationPeriodsForPerson(
        Integer personId) {
        return findParticipationPeriods("person_id", new HashSet<>(List.of(personId)));
    }

    @Override
    public List<ProjectParticipationPeriodDTO> findParticipationPeriodsForOrganisationUnit(
        Integer organisationUnitId) {
        return findParticipationPeriods("organisation_unit_id", new HashSet<>(
            organisationUnitService.getOrganisationUnitIdsFromSubHierarchy(organisationUnitId)));
    }

    private List<ProjectParticipationPeriodDTO> findParticipationPeriods(
        String contributorField, Set<Integer> contributorIds) {
        if (contributorIds.isEmpty()) {
            return List.of();
        }

        var contributorValues = contributorIds.stream().map(FieldValue::of).toList();
        var query = PublicVisibilityQueries.restrictForAnonymous(Query.of(q -> q
            .nested(n -> n
                .path("participations")
                .query(nq -> nq.terms(t -> t
                    .field("participations." + contributorField)
                    .terms(v -> v.value(contributorValues)))))));

        try {
            var response = elasticsearchClient.search(s -> s
                    .index("project")
                    .size(MAX_PROJECTS)
                    .query(query)
                    .source(sc -> sc.filter(f -> f.includes("databaseId", "participations"))),
                ObjectNode.class);

            var periods = new ArrayList<ProjectParticipationPeriodDTO>();
            response.hits().hits().stream()
                .map(Hit::source)
                .filter(Objects::nonNull)
                .forEach(source -> {
                    var projectId = IndexSourceReader.readInteger(source, "databaseId");
                    IndexSourceReader.readObjects(source, "participations").stream()
                        .filter(participation -> contributorIds.contains(
                            IndexSourceReader.readInteger(participation, contributorField)))
                        .forEach(participation -> periods.add(new ProjectParticipationPeriodDTO(
                            projectId,
                            IndexSourceReader.readDate(participation, "date_from"),
                            IndexSourceReader.readDate(participation, "date_to"),
                            null, null)));
                });

            return periods;
        } catch (IOException | ElasticsearchException e) {
            log.error("Error while fetching project participation periods. Reason: {}",
                e.getMessage());
            return List.of();
        }
    }
}
