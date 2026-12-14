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

    public static Map<Integer, Set<Integer>> sharedProjectsByCollaborator(Integer personId,
                                                                          List<? extends JsonNode> projects,
                                                                          int fromYear,
                                                                          int toYear) {
        var window = new ParticipationPeriod(null, LocalDate.of(fromYear, 1, 1),
            LocalDate.of(toYear, 12, 31));
        var sharedProjects = new HashMap<Integer, Set<Integer>>();

        projects.forEach(project -> {
            var projectId = IndexSourceReader.readInteger(project, "databaseId");
            if (Objects.isNull(projectId)) {
                return;
            }

            var participations = readParticipations(project);
            var personPeriods = participations.stream()
                .filter(participation -> personId.equals(participation.personId()))
                .map(participation -> participation.clippedTo(window))
                .flatMap(Optional::stream)
                .toList();

            participations.stream()
                .filter(participation -> !personId.equals(participation.personId()))
                .filter(participation -> personPeriods.stream()
                    .anyMatch(period -> period.overlaps(participation)))
                .forEach(participation -> sharedProjects
                    .computeIfAbsent(participation.personId(), id -> new HashSet<>())
                    .add(projectId));
        });

        return sharedProjects;
    }

    public static List<ParticipationPeriod> readParticipations(JsonNode project) {
        return IndexSourceReader.readObjects(project, "participations").stream()
            .map(participation -> new ParticipationPeriod(
                IndexSourceReader.readInteger(participation, "person_id"),
                IndexSourceReader.readDate(participation, "date_from"),
                IndexSourceReader.readDate(participation, "date_to")))
            .filter(period -> Objects.nonNull(period.personId()) &&
                Objects.nonNull(period.start()))
            .toList();
    }

    public record ParticipationPeriod(Integer personId, LocalDate start, LocalDate end) {

        public boolean overlaps(ParticipationPeriod other) {
            return !start.isAfter(other.endOrMax()) && !other.start().isAfter(endOrMax());
        }

        public Optional<ParticipationPeriod> clippedTo(ParticipationPeriod window) {
            var clippedStart = start.isBefore(window.start()) ? window.start() : start;
            var clippedEnd = endOrMax().isAfter(window.endOrMax()) ? window.endOrMax() : endOrMax();
            if (clippedEnd.isBefore(clippedStart)) {
                return Optional.empty();
            }

            return Optional.of(new ParticipationPeriod(personId, clippedStart, clippedEnd));
        }

        private LocalDate endOrMax() {
            return Objects.nonNull(end) ? end : LocalDate.MAX;
        }
    }
}
