package rs.teslaris.core.util.project;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import rs.teslaris.core.dto.project.ProjectActivityDTO;
import rs.teslaris.core.dto.project.ProjectParticipationPeriodDTO;

/**
 * Computes in which years a person or organisation unit took part in projects.
 * <p>
 * The effective participation period of a contribution is the intersection of the project's
 * date range and the contribution's date range. A missing contribution date leaves that side
 * bounded only by the project. A project without a start date is skipped. A missing end date
 * on both sides means the participation is ongoing, so it runs to the current year.
 * <p>
 * A project is active in a year when its effective period overlaps that calendar year, and it
 * is counted once per year however many contributions it has.
 */
public final class ProjectActivityCalculator {

    private ProjectActivityCalculator() {
    }

    public static List<ParticipationSpan> toSpans(
        Collection<ProjectParticipationPeriodDTO> periods, int currentYear) {
        var spans = new ArrayList<ParticipationSpan>();

        for (var period : periods) {
            if (Objects.isNull(period.projectId()) || Objects.isNull(period.projectDateFrom())) {
                continue;
            }

            var start = latest(period.projectDateFrom(), period.contributionDateFrom());
            var end = earliest(period.projectDateTo(), period.contributionDateTo());

            if (Objects.isNull(end)) {
                end = LocalDate.of(Math.max(currentYear, start.getYear()), 12, 31);
            }

            if (end.isBefore(start)) {
                continue;
            }

            spans.add(new ParticipationSpan(period.projectId(), start.getYear(), end.getYear()));
        }

        return spans;
    }

    public static ProjectActivityDTO calculate(Collection<ProjectParticipationPeriodDTO> periods,
                                               Integer fromYear, Integer toYear,
                                               int currentYear) {
        var spans = toSpans(periods, currentYear);
        if (spans.isEmpty()) {
            return new ProjectActivityDTO(0L, List.of(), null, null);
        }

        var minYear = spans.stream().mapToInt(ParticipationSpan::startYear).min().getAsInt();
        var maxYear = spans.stream().mapToInt(ParticipationSpan::endYear).max().getAsInt();

        var from = Objects.requireNonNullElse(fromYear, minYear);
        var to = Objects.requireNonNullElse(toYear, maxYear);

        var projectsByYear = projectsByYear(spans, from, to);

        var distinctProjects = new HashSet<Integer>();
        var yearlyCounts = new ArrayList<ProjectActivityDTO.YearlyProjectCount>();
        projectsByYear.forEach((year, projectIds) -> {
            distinctProjects.addAll(projectIds);
            yearlyCounts.add(
                new ProjectActivityDTO.YearlyProjectCount(year, (long) projectIds.size()));
        });

        return new ProjectActivityDTO((long) distinctProjects.size(), yearlyCounts, minYear,
            maxYear);
    }

    public static Set<Integer> projectIdsForYear(
        Collection<ProjectParticipationPeriodDTO> periods, int year, int currentYear) {
        return projectsByYear(toSpans(periods, currentYear), year, year)
            .getOrDefault(year, Set.of());
    }

    /**
     * Every year of the range is present in the result, with an empty set when no project
     * was active in it, so charts get a continuous axis.
     */
    public static Map<Integer, Set<Integer>> projectsByYear(List<ParticipationSpan> spans,
                                                            int fromYear, int toYear) {
        var result = new TreeMap<Integer, Set<Integer>>();
        for (int year = fromYear; year <= toYear; year++) {
            result.put(year, new HashSet<>());
        }

        for (var span : spans) {
            var first = Math.max(span.startYear(), fromYear);
            var last = Math.min(span.endYear(), toYear);

            for (int year = first; year <= last; year++) {
                result.get(year).add(span.projectId());
            }
        }

        return result;
    }

    private static LocalDate latest(LocalDate projectDate, LocalDate contributionDate) {
        if (Objects.isNull(contributionDate)) {
            return projectDate;
        }

        return contributionDate.isAfter(projectDate) ? contributionDate : projectDate;
    }

    private static LocalDate earliest(LocalDate projectDate, LocalDate contributionDate) {
        if (Objects.isNull(projectDate)) {
            return contributionDate;
        }

        if (Objects.isNull(contributionDate)) {
            return projectDate;
        }

        return contributionDate.isBefore(projectDate) ? contributionDate : projectDate;
    }

    public record ParticipationSpan(Integer projectId, int startYear, int endYear) {
    }
}
