package rs.teslaris.reporting.utility;

import co.elastic.clients.elasticsearch._types.query_dsl.Query;
import com.fasterxml.jackson.databind.JsonNode;
import java.time.LocalDate;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import rs.teslaris.core.util.search.IndexSourceReader;

public final class ProjectCollaborationQueries {

    public static final int MAX_PROJECTS = 10000;

    private ProjectCollaborationQueries() {
    }

    public static Query projectsWithPersonsInYears(Collection<Integer> personIds, int fromYear,
                                                   int toYear) {
        return Query.of(q -> q.bool(b -> {
            b.must(ProjectParticipationQueries.visibleProjects());
            personIds.forEach(personId -> b.must(m -> m.nested(n -> n
                .path("participations")
                .query(nq -> nq.bool(nb -> nb
                    .must(t -> t.term(tt -> tt
                        .field("participations.person_id")
                        .value(personId)))
                    .must(ProjectParticipationQueries.overlapsYears(fromYear, toYear)))))));
            return b;
        }));
    }

    public static Query projectsWithOrganisationUnitInYears(Integer organisationUnitId,
                                                            int fromYear, int toYear) {
        return Query.of(q -> q.bool(b -> b
            .must(ProjectParticipationQueries.visibleProjects())
            .must(m -> m.nested(n -> n
                .path("participations")
                .query(nq -> nq.bool(nb -> nb
                    .must(t -> t.term(tt -> tt
                        .field("participations.organisation_unit_hierarchy_ids")
                        .value(organisationUnitId)))
                    .must(e -> e.exists(ex -> ex
                        .field("participations.organisation_unit_id")))
                    .must(ProjectParticipationQueries.overlapsYears(fromYear, toYear))))))));
    }

    public static Map<Integer, Set<Integer>> sharedProjectsByCollaborator(Integer personId,
                                                                          List<? extends JsonNode> projects,
                                                                          int fromYear,
                                                                          int toYear) {
        return sharedProjects(personId, "person_id",
            participation -> personId.equals(
                IndexSourceReader.readInteger(participation, "person_id")),
            projects, fromYear, toYear);
    }

    public static Map<Integer, Set<Integer>> sharedProjectsByOrganisationUnit(
        Integer organisationUnitId, List<? extends JsonNode> projects, int fromYear, int toYear) {
        return sharedProjects(organisationUnitId, "organisation_unit_id",
            participation -> IndexSourceReader.readIntegers(participation,
                "organisation_unit_hierarchy_ids").contains(organisationUnitId),
            projects, fromYear, toYear);
    }

    private static Map<Integer, Set<Integer>> sharedProjects(Integer contributorId,
                                                             String contributorField,
                                                             Predicate<JsonNode> isOwnParticipation,
                                                             List<? extends JsonNode> projects,
                                                             int fromYear, int toYear) {
        var window = new ParticipationPeriod(null, LocalDate.of(fromYear, 1, 1),
            LocalDate.of(toYear, 12, 31));
        var sharedProjects = new HashMap<Integer, Set<Integer>>();

        projects.forEach(project -> {
            var projectId = IndexSourceReader.readInteger(project, "databaseId");
            if (Objects.isNull(projectId)) {
                return;
            }

            var participations = IndexSourceReader.readObjects(project, "participations");
            var ownPeriods = participations.stream()
                .filter(isOwnParticipation)
                .flatMap(participation -> readPeriod(participation, contributorField).stream())
                .flatMap(period -> period.clippedTo(window).stream())
                .toList();

            participations.stream()
                .flatMap(participation -> readPeriod(participation, contributorField).stream())
                .filter(period -> !contributorId.equals(period.contributorId()))
                .filter(period -> ownPeriods.stream()
                    .anyMatch(ownPeriod ->
                        !ownPeriod.contributorId().equals(period.contributorId()) &&
                            ownPeriod.overlaps(period)))
                .forEach(period -> sharedProjects
                    .computeIfAbsent(period.contributorId(), id -> new HashSet<>())
                    .add(projectId));
        });

        return sharedProjects;
    }

    private static Optional<ParticipationPeriod> readPeriod(JsonNode participation,
                                                            String contributorField) {
        var contributorId = IndexSourceReader.readInteger(participation, contributorField);
        var start = IndexSourceReader.readDate(participation, "date_from");
        if (Objects.isNull(contributorId) || Objects.isNull(start)) {
            return Optional.empty();
        }

        return Optional.of(new ParticipationPeriod(contributorId, start,
            IndexSourceReader.readDate(participation, "date_to")));
    }

    public record ParticipationPeriod(Integer contributorId, LocalDate start, LocalDate end) {

        public boolean overlaps(ParticipationPeriod other) {
            return !start.isAfter(other.endOrMax()) && !other.start().isAfter(endOrMax());
        }

        public Optional<ParticipationPeriod> clippedTo(ParticipationPeriod window) {
            var clippedStart = start.isBefore(window.start()) ? window.start() : start;
            var clippedEnd = endOrMax().isAfter(window.endOrMax()) ? window.endOrMax() : endOrMax();
            if (clippedEnd.isBefore(clippedStart)) {
                return Optional.empty();
            }

            return Optional.of(new ParticipationPeriod(contributorId, clippedStart, clippedEnd));
        }

        private LocalDate endOrMax() {
            return Objects.nonNull(end) ? end : LocalDate.MAX;
        }
    }
}
