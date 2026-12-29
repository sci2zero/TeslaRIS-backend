package rs.teslaris.reporting.service.impl.visualizations;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch._types.ElasticsearchException;
import co.elastic.clients.elasticsearch._types.FieldValue;
import co.elastic.clients.elasticsearch._types.query_dsl.BoolQuery;
import co.elastic.clients.elasticsearch._types.query_dsl.Query;
import co.elastic.clients.elasticsearch.core.search.Hit;
import co.elastic.clients.json.JsonData;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Primary;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import rs.teslaris.core.indexmodel.DocumentPublicationIndex;
import rs.teslaris.core.indexmodel.PersonIndex;
import rs.teslaris.core.indexrepository.PersonIndexRepository;
import rs.teslaris.core.service.interfaces.commontypes.SearchService;
import rs.teslaris.core.service.interfaces.document.DocumentCollaborationService;
import rs.teslaris.core.service.interfaces.project.ProjectCollaborationLookup;
import rs.teslaris.core.util.functional.Pair;
import rs.teslaris.core.util.visibility.PublicVisibility;
import rs.teslaris.core.util.visibility.PublicVisibilityQueries;
import rs.teslaris.reporting.dto.CollaborationLink;
import rs.teslaris.reporting.dto.CollaborationNetworkDTO;
import rs.teslaris.reporting.dto.PersonNode;
import rs.teslaris.reporting.service.interfaces.visualizations.PersonCollaborationNetworkService;
import rs.teslaris.reporting.utility.CollaborationType;
import rs.teslaris.reporting.utility.NetworkStructure;
import rs.teslaris.reporting.utility.ProjectCollaborationQueries;
import rs.teslaris.reporting.utility.ProjectParticipationQueries;

@Service
@RequiredArgsConstructor
@Primary
@Slf4j
public class PersonCollaborationNetworkServiceImpl implements PersonCollaborationNetworkService,
    DocumentCollaborationService, ProjectCollaborationLookup {

    private final ElasticsearchClient elasticsearchClient;

    private final PersonIndexRepository personIndexRepository;

    private final SearchService<DocumentPublicationIndex> searchService;


    @Override
    public CollaborationNetworkDTO findCollaborationNetwork(Integer authorId, Integer depth,
                                                            CollaborationType collaborationType,
                                                            Integer yearFrom, Integer yearTo) {
        try {
            if (Objects.isNull(collaborationType)) {
                throw new IllegalArgumentException("Collaboration type cannot be null.");
            }

            var maxDepth = collaborationType.equals(CollaborationType.COAUTHORSHIP) ? 2 : 3;
            if (Objects.isNull(depth) || depth < 1 || depth > maxDepth) {
                throw new IllegalArgumentException("Depth must be between 1 and " + maxDepth + ".");
            }

            if (PublicVisibility.isAnonymousRequest() &&
                !findVisiblePersonIds(Set.of(authorId)).contains(authorId)) {
                return new CollaborationNetworkDTO(List.of(), List.of());
            }

            var networkStructure =
                buildNetworkStructure(authorId, depth, collaborationType, yearFrom, yearTo);

            Map<Integer, PersonIndex> personMap =
                fetchPersonDetails(networkStructure.getAllAuthorIds());

            var nodes = buildNodes(networkStructure, personMap);
            var links = buildLinksWithPublicationCounts(networkStructure);

            return new CollaborationNetworkDTO(nodes, links);
        } catch (Exception e) {
            log.error(
                "Failed to build collaboration network for author {} with depth {}. Reason: {}",
                authorId, depth, e.getMessage());

            return new CollaborationNetworkDTO(List.of(), List.of());
        }
    }

    @Override
    public Page<DocumentPublicationIndex> findPublicationsForCollaboration(Integer sourcePersonId,
                                                                           Integer targetPersonId,
                                                                           String collaborationType,
                                                                           Integer yearFrom,
                                                                           Integer yearTo,
                                                                           Pageable pageable) {
        var searchQuery = BoolQuery.of(q -> q.must(mb -> mb.bool(b -> {
            b.must(buildCollaborationQuery(sourcePersonId, targetPersonId,
                CollaborationType.valueOf(collaborationType), yearFrom, yearTo));
            b.must(PublicVisibilityQueries.documentVisibilityForCurrentUser());
            return b;
        })))._toQuery();

        return searchService.runQuery(searchQuery, pageable, DocumentPublicationIndex.class,
            "document_publication");
    }

    @Override
    public Set<Integer> findSharedProjectIds(Integer sourcePersonId, Integer targetPersonId,
                                             Integer yearFrom, Integer yearTo) {
        if (Objects.isNull(sourcePersonId) || Objects.isNull(targetPersonId)) {
            throw new IllegalArgumentException("Source and target person IDs cannot be null.");
        }

        return findSharedProjects(sourcePersonId, List.of(sourcePersonId, targetPersonId),
            yearFrom, yearTo).getOrDefault(targetPersonId, Set.of());
    }

    private NetworkStructure buildNetworkStructure(Integer authorId, int depth,
                                                   CollaborationType collaborationType,
                                                   Integer yearFrom, Integer yearTo) {
        var structure = new NetworkStructure(authorId);

        structure.addAuthor(authorId, 0);
        buildNetworkLevel(structure, authorId, 1, depth, collaborationType, yearFrom, yearTo,
            new HashMap<>());

        return structure;
    }

    private void buildNetworkLevel(NetworkStructure structure, Integer authorId, int currentDepth,
                                   int maxDepth, CollaborationType collaborationType,
                                   Integer yearFrom, Integer yearTo,
                                   Map<Integer, Integer> shallowestExpansionDepths) {
        if (currentDepth > maxDepth) {
            return;
        }

        // A shallower arrival still needs expanding because it can reach further.
        var previousDepth = shallowestExpansionDepths.get(authorId);
        if (Objects.nonNull(previousDepth) && previousDepth <= currentDepth) {
            return;
        }
        shallowestExpansionDepths.put(authorId, currentDepth);

        List<Pair<Integer, Long>> collaborators;
        if (collaborationType.equals(CollaborationType.PROJECT_COLLABORATION)) {
            collaborators = findTopProjectCollaborators(authorId, yearFrom, yearTo);
        } else {
            var queryAndAggregationFields = getQueryAndAggregationFields(collaborationType);
            collaborators = findTopCollaborators(authorId, queryAndAggregationFields.a,
                queryAndAggregationFields.b, yearFrom, yearTo);

            if (collaborationType.equals(CollaborationType.MENTORSHIP)) {
                collaborators.addAll(findTopCollaborators(authorId, queryAndAggregationFields.b,
                    queryAndAggregationFields.a, yearFrom, yearTo));
            }
        }

        collaborators = withoutHiddenPersons(collaborators);

        for (Pair<Integer, Long> collaborator : collaborators) {
            var collaboratorId = collaborator.a;
            var publicationCount = collaborator.b;

            structure.addAuthor(collaboratorId, currentDepth);
            structure.addConnection(authorId, collaboratorId, publicationCount, collaborationType);
        }

        for (Pair<Integer, Long> collaborator : collaborators) {
            if (currentDepth < maxDepth) {
                var collaboratorId = collaborator.a;
                buildNetworkLevel(structure, collaboratorId, currentDepth + 1, maxDepth,
                    collaborationType, yearFrom, yearTo, shallowestExpansionDepths);
            }
        }
    }

    private List<Pair<Integer, Long>> findTopCollaborators(Integer authorId, String queryField,
                                                           String aggregationField,
                                                           Integer yearFrom, Integer yearTo) {
        try {
            var response = elasticsearchClient.search(s -> s
                    .index("document_publication")
                    .size(0)
                    .query(q -> q
                        .bool(b -> b
                            .must(PublicVisibilityQueries.documentVisibilityForCurrentUser())
                            .must(m -> m.term(t -> t
                                .field(queryField)
                                .value(authorId)
                            ))
                            .must(m -> m.range(
                                    r -> r.field("year")
                                        .gte(JsonData.of(yearFrom))
                                        .lte(JsonData.of(yearTo))
                                )
                            )
                        )
                    )
                    .aggregations("collaborators", a -> a
                        .terms(t -> t
                            .field(aggregationField)
                            .size(100)
                            .minDocCount(1)
                        )
                    ),
                Void.class
            );

            var termsAgg = response.aggregations()
                .get("collaborators")
                .lterms();

            if (Objects.isNull(termsAgg)) {
                return Collections.emptyList();
            }

            return termsAgg.buckets().array().stream()
                .map(b -> new Pair<>((int) b.key(), b.docCount()))
                .filter(p -> p.a > 0)
                .filter(p -> !p.a.equals(authorId))
                .limit(100) // Limit to prevent explosion
                .collect(Collectors.toList());

        } catch (IOException e) {
            log.error("Failed to fetch coauthors for author {}", authorId, e);
            return Collections.emptyList();
        }
    }

    private List<Pair<Integer, Long>> findTopProjectCollaborators(Integer personId,
                                                                  Integer yearFrom,
                                                                  Integer yearTo) {
        return findSharedProjects(personId, List.of(personId), yearFrom, yearTo).entrySet()
            .stream()
            .map(entry -> new Pair<>(entry.getKey(), (long) entry.getValue().size()))
            .sorted(Comparator.comparing((Pair<Integer, Long> collaborator) -> collaborator.b)
                .reversed()
                .thenComparing(collaborator -> collaborator.a))
            .limit(100)
            .collect(Collectors.toCollection(ArrayList::new));
    }

    private Map<Integer, Set<Integer>> findSharedProjects(Integer personId,
                                                          List<Integer> requiredPersonIds,
                                                          Integer yearFrom, Integer yearTo) {
        try {
            var response = elasticsearchClient.search(s -> s
                    .index(ProjectParticipationQueries.PROJECT_INDEX)
                    .size(ProjectCollaborationQueries.MAX_PROJECTS)
                    .query(ProjectCollaborationQueries.projectsWithPersonsInYears(
                        requiredPersonIds, yearFrom, yearTo))
                    .source(sc -> sc.filter(f -> f.includes("databaseId", "participations"))),
                ObjectNode.class);

            var projects = response.hits().hits().stream()
                .map(Hit::source)
                .filter(Objects::nonNull)
                .toList();

            return ProjectCollaborationQueries.sharedProjectsByCollaborator(personId, projects,
                yearFrom, yearTo);
        } catch (IOException | ElasticsearchException e) {
            log.error("Failed to fetch project collaborators for person {}. Reason: {}",
                personId, e.getMessage());
            return Map.of();
        }
    }

    private List<Pair<Integer, Long>> withoutHiddenPersons(
        List<Pair<Integer, Long>> collaborators) {
        if (collaborators.isEmpty() || !PublicVisibility.isAnonymousRequest()) {
            return collaborators;
        }

        var visiblePersonIds = findVisiblePersonIds(
            collaborators.stream().map(collaborator -> collaborator.a)
                .collect(Collectors.toSet()));

        return collaborators.stream()
            .filter(collaborator -> visiblePersonIds.contains(collaborator.a))
            .collect(Collectors.toCollection(ArrayList::new));
    }

    private Set<Integer> findVisiblePersonIds(Set<Integer> personIds) {
        try {
            var response = elasticsearchClient.search(s -> s
                    .index("person")
                    .size(personIds.size())
                    .query(q -> q.bool(b -> b
                        .must(m -> m.terms(t -> t
                            .field("databaseId")
                            .terms(v -> v.value(personIds.stream()
                                .map(FieldValue::of)
                                .toList()))))
                        .filter(PublicVisibilityQueries.publiclyVisible())))
                    .source(sc -> sc.filter(f -> f.includes("databaseId"))),
                PersonIndex.class);

            return response.hits().hits().stream()
                .map(Hit::source)
                .filter(Objects::nonNull)
                .map(PersonIndex::getDatabaseId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        } catch (IOException | ElasticsearchException e) {
            log.error("Failed to check visibility of collaborators. Reason: {}", e.getMessage());
            return Set.of();
        }
    }

    private Map<Integer, PersonIndex> fetchPersonDetails(Set<Integer> authorIds) {
        if (authorIds.isEmpty()) {
            return Collections.emptyMap();
        }

        try {
            Iterable<PersonIndex> persons =
                personIndexRepository.findByDatabaseIdIn(authorIds.stream().toList(),
                    Pageable.unpaged());

            Map<Integer, PersonIndex> personMap = new HashMap<>();
            for (PersonIndex person : persons) {
                if (Objects.nonNull(person.getDatabaseId())) {
                    personMap.put(person.getDatabaseId(), person);
                }
            }

            return personMap;
        } catch (Exception e) {
            log.error("Failed to fetch person details for authors: {}", authorIds, e);
            return Collections.emptyMap();
        }
    }

    private List<PersonNode> buildNodes(NetworkStructure structure,
                                        Map<Integer, PersonIndex> personMap) {

        var nodes = new ArrayList<PersonNode>();

        for (Integer authorId : structure.getAllAuthorIds()) {
            var person = personMap.get(authorId);
            var name =
                (Objects.nonNull(person) && Objects.nonNull(person.getName())) ? person.getName() :
                    "Researcher " + authorId; // should never return this

            int degree = structure.getDegree(authorId);
            int symbolSize = calculateSymbolSize(degree);
            int depth = structure.getDepth(authorId);

            var node = new PersonNode(
                String.valueOf(authorId),
                name,
                symbolSize,
                degree,
                depth // Use depth as category
            );

            nodes.add(node);
        }

        return nodes;
    }

    private List<CollaborationLink> buildLinksWithPublicationCounts(NetworkStructure structure) {
        var links = new ArrayList<CollaborationLink>();

        for (var connection : structure.getConnections()) {
            var link = new CollaborationLink(
                String.valueOf(connection.getSourceAuthorId()),
                String.valueOf(connection.getTargetAuthorId()),
                connection.getPublicationCount(),
                calculateEdgeWidth(connection.getPublicationCount())
            );

            links.add(link);
        }

        return links;
    }

    private int calculateSymbolSize(int degree) {
        return Math.min(50, degree * 10);
    }

    private int calculateEdgeWidth(long publicationCount) {
        return Math.max(1, Math.min(8, (int) (publicationCount / 2)));
    }

    private Pair<String, String> getQueryAndAggregationFields(CollaborationType collaborationType) {
        return switch (collaborationType) {
            case COAUTHORSHIP -> new Pair<>("author_ids", "author_ids");
            case MENTORSHIP -> new Pair<>("author_ids", "advisor_ids");
            case CO_MENTORSHIP -> new Pair<>("advisor_ids", "advisor_ids");
            case CO_EDITORSHIP -> new Pair<>("editor_ids", "editor_ids");
            case CO_MEMBERSHIP_COMMISSION -> new Pair<>("board_member_ids", "board_member_ids");
            case PROJECT_COLLABORATION -> throw new IllegalArgumentException(
                "Project collaboration is not based on publications.");
        };
    }

    private Query buildCollaborationQuery(Integer sourcePersonId,
                                          Integer targetPersonId,
                                          CollaborationType collaborationType,
                                          Integer yearFrom, Integer yearTo) {
        if (Objects.isNull(sourcePersonId) || Objects.isNull(targetPersonId)) {
            throw new IllegalArgumentException("Source and target parson IDs cannot be null.");
        }

        var sourceAndTargetFields = getQueryAndAggregationFields(collaborationType);
        return BoolQuery.of(b -> {
            if (collaborationType.equals(CollaborationType.MENTORSHIP)) {
                b.should(sh -> sh.bool(bb -> bb
                    .must(q -> q.term(t -> t.field(sourceAndTargetFields.a).value(sourcePersonId)))
                    .must(q -> q.term(t -> t.field(sourceAndTargetFields.b).value(targetPersonId)))
                ));
                b.should(sh -> sh.bool(bb -> bb
                    .must(q -> q.term(t -> t.field(sourceAndTargetFields.a).value(targetPersonId)))
                    .must(q -> q.term(t -> t.field(sourceAndTargetFields.b).value(sourcePersonId)))
                ));
                b.minimumShouldMatch("1");
            } else {
                b.must(q -> q.term(t -> t.field(sourceAndTargetFields.a).value(sourcePersonId)));
                b.must(q -> q.term(t -> t.field(sourceAndTargetFields.b).value(targetPersonId)));
            }

            b.must(m -> m.range(
                r -> r.field("year")
                    .gte(JsonData.of(yearFrom))
                    .lte(JsonData.of(yearTo))
            ));

            return b;
        })._toQuery();
    }
}
