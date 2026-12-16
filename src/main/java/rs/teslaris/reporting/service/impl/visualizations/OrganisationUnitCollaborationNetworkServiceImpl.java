package rs.teslaris.reporting.service.impl.visualizations;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch._types.ElasticsearchException;
import co.elastic.clients.elasticsearch.core.search.Hit;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Primary;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import rs.teslaris.core.indexmodel.OrganisationUnitIndex;
import rs.teslaris.core.indexrepository.OrganisationUnitIndexRepository;
import rs.teslaris.core.util.functional.Pair;
import rs.teslaris.core.util.visibility.PublicVisibility;
import rs.teslaris.reporting.dto.CollaborationLink;
import rs.teslaris.reporting.dto.OrganisationUnitCollaborationNetworkDTO;
import rs.teslaris.reporting.dto.OrganisationUnitNode;
import rs.teslaris.reporting.service.interfaces.visualizations.OrganisationUnitCollaborationNetworkService;
import rs.teslaris.reporting.utility.CollaborationType;
import rs.teslaris.reporting.utility.NetworkStructure;
import rs.teslaris.reporting.utility.ProjectCollaborationQueries;
import rs.teslaris.reporting.utility.ProjectParticipationQueries;

@Service
@RequiredArgsConstructor
@Primary
@Slf4j
public class OrganisationUnitCollaborationNetworkServiceImpl
    implements OrganisationUnitCollaborationNetworkService {

    private static final int MAX_DEPTH = 2;

    private static final int MAX_COLLABORATORS = 100;

    private final ElasticsearchClient elasticsearchClient;

    private final OrganisationUnitIndexRepository organisationUnitIndexRepository;


    @Override
    public OrganisationUnitCollaborationNetworkDTO findCollaborationNetwork(
        Integer organisationUnitId, Integer depth, Integer yearFrom, Integer yearTo) {
        if (Objects.isNull(depth) || depth < 1 || depth > MAX_DEPTH) {
            throw new IllegalArgumentException("Depth must be between 1 and " + MAX_DEPTH + ".");
        }

        var units = new HashMap<>(findVisibleUnits(Set.of(organisationUnitId)));
        if (!units.containsKey(organisationUnitId)) {
            return new OrganisationUnitCollaborationNetworkDTO(List.of(), List.of());
        }

        var structure = new NetworkStructure(organisationUnitId);
        structure.addAuthor(organisationUnitId, 0);

        var currentLevel = List.of(organisationUnitId);
        for (int level = 1; level <= depth; level++) {
            currentLevel = expandLevel(structure, units, currentLevel, level, yearFrom, yearTo);
        }

        return new OrganisationUnitCollaborationNetworkDTO(buildNodes(structure, units),
            buildLinks(structure));
    }

    @Override
    public Set<Integer> findSharedProjectIds(Integer sourceOrganisationUnitId,
                                             Integer targetOrganisationUnitId,
                                             Integer yearFrom, Integer yearTo) {
        return findSharedProjects(sourceOrganisationUnitId, yearFrom, yearTo)
            .getOrDefault(targetOrganisationUnitId, Set.of());
    }

    private List<Integer> expandLevel(NetworkStructure structure,
                                      Map<Integer, OrganisationUnitIndex> units,
                                      List<Integer> currentLevel, int level,
                                      Integer yearFrom, Integer yearTo) {
        var nextLevel = new ArrayList<Integer>();

        for (var unitId : currentLevel) {
            var collaborators = findTopCollaborators(unitId, yearFrom, yearTo);
            units.putAll(findVisibleUnits(collaborators.stream()
                .map(collaborator -> collaborator.a)
                .filter(collaboratorId -> !units.containsKey(collaboratorId))
                .toList()));

            for (var collaborator : collaborators) {
                if (!units.containsKey(collaborator.a)) {
                    continue;
                }

                if (!structure.getAllAuthorIds().contains(collaborator.a)) {
                    structure.addAuthor(collaborator.a, level);
                    nextLevel.add(collaborator.a);
                }
                structure.addConnection(unitId, collaborator.a, collaborator.b,
                    CollaborationType.PROJECT_COLLABORATION);
            }
        }

        return nextLevel;
    }

    private List<Pair<Integer, Long>> findTopCollaborators(Integer organisationUnitId,
                                                           Integer yearFrom, Integer yearTo) {
        return findSharedProjects(organisationUnitId, yearFrom, yearTo).entrySet().stream()
            .map(entry -> new Pair<>(entry.getKey(), (long) entry.getValue().size()))
            .sorted(Comparator.comparing((Pair<Integer, Long> collaborator) -> collaborator.b)
                .reversed()
                .thenComparing(collaborator -> collaborator.a))
            .limit(MAX_COLLABORATORS)
            .toList();
    }

    private Map<Integer, Set<Integer>> findSharedProjects(Integer organisationUnitId,
                                                          Integer yearFrom, Integer yearTo) {
        try {
            var response = elasticsearchClient.search(s -> s
                    .index(ProjectParticipationQueries.PROJECT_INDEX)
                    .size(ProjectCollaborationQueries.MAX_PROJECTS)
                    .query(ProjectCollaborationQueries.projectsWithOrganisationUnitInYears(
                        organisationUnitId, yearFrom, yearTo))
                    .source(sc -> sc.filter(f -> f.includes("databaseId", "participations"))),
                ObjectNode.class);

            var projects = response.hits().hits().stream()
                .map(Hit::source)
                .filter(Objects::nonNull)
                .toList();

            return ProjectCollaborationQueries.sharedProjectsByOrganisationUnit(
                organisationUnitId, projects, yearFrom, yearTo);
        } catch (IOException | ElasticsearchException e) {
            log.error("Failed to fetch project collaborators for organisation unit {}. Reason: {}",
                organisationUnitId, e.getMessage());
            return Map.of();
        }
    }

    private Map<Integer, OrganisationUnitIndex> findVisibleUnits(
        Collection<Integer> organisationUnitIds) {
        if (organisationUnitIds.isEmpty()) {
            return Map.of();
        }

        var onlyPubliclyVisible = PublicVisibility.isAnonymousRequest();
        var units = new HashMap<Integer, OrganisationUnitIndex>();
        organisationUnitIndexRepository.findByDatabaseIdIn(List.copyOf(organisationUnitIds),
                Pageable.unpaged())
            .forEach(unit -> {
                if (!onlyPubliclyVisible || Boolean.TRUE.equals(unit.getIsPubliclyVisible())) {
                    units.put(unit.getDatabaseId(), unit);
                }
            });

        return units;
    }

    private List<OrganisationUnitNode> buildNodes(NetworkStructure structure,
                                                  Map<Integer, OrganisationUnitIndex> units) {
        return structure.getAllAuthorIds().stream()
            .map(unitId -> {
                var unit = units.get(unitId);
                var degree = structure.getDegree(unitId);

                return new OrganisationUnitNode(String.valueOf(unitId), unit.getNameSr(),
                    unit.getNameOther(), Math.min(50, degree * 10), degree,
                    structure.getDepth(unitId));
            })
            .toList();
    }

    private List<CollaborationLink> buildLinks(NetworkStructure structure) {
        return structure.getConnections().stream()
            .map(connection -> new CollaborationLink(
                String.valueOf(connection.getSourceAuthorId()),
                String.valueOf(connection.getTargetAuthorId()),
                connection.getPublicationCount(),
                (int) Math.max(1, Math.min(8, connection.getPublicationCount() / 2))))
            .toList();
    }
}
