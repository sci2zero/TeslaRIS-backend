package rs.teslaris.core.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import rs.teslaris.core.dto.project.ProjectActivityDTO;
import rs.teslaris.core.dto.project.ProjectParticipationPeriodDTO;
import rs.teslaris.core.util.project.ProjectActivityCalculator;

class ProjectActivityCalculatorTest {

    private static final int CURRENT_YEAR = 2026;


    private static ProjectParticipationPeriodDTO period(Integer projectId,
                                                        String projectFrom, String projectTo,
                                                        String contributionFrom,
                                                        String contributionTo) {
        return new ProjectParticipationPeriodDTO(projectId, date(projectFrom), date(projectTo),
            date(contributionFrom), date(contributionTo));
    }

    private static LocalDate date(String value) {
        return value == null ? null : LocalDate.parse(value);
    }

    private static List<Long> counts(ProjectActivityDTO activity) {
        return activity.yearlyCounts().stream()
            .map(ProjectActivityDTO.YearlyProjectCount::count)
            .toList();
    }

    @Test
    void shouldNotCountYearsAfterContributionEnded() {
        // Project runs 2022-2024, researcher takes part only in 2022-2023
        var periods = List.of(period(1, "2022-01-01", "2024-12-31", "2022-01-01", "2023-12-31"));

        var activity = ProjectActivityCalculator.calculate(periods, 2022, 2024, CURRENT_YEAR);

        assertEquals(List.of(1L, 1L, 0L), counts(activity));
        assertEquals(1L, activity.total());
        assertEquals(2022, activity.minYear());
        assertEquals(2023, activity.maxYear());
    }

    @Test
    void shouldUseProjectDatesWhenContributionDatesAreMissing() {
        var periods = List.of(period(1, "2020-03-01", "2022-06-30", null, null));

        var activity = ProjectActivityCalculator.calculate(periods, 2019, 2023, CURRENT_YEAR);

        assertEquals(List.of(0L, 1L, 1L, 1L, 0L), counts(activity));
    }

    @Test
    void shouldBoundOpenContributionSideByProject() {
        var periods = List.of(
            period(1, "2020-01-01", "2024-12-31", "2022-05-01", null),
            period(2, "2020-01-01", "2024-12-31", null, "2021-02-01"));

        var activity = ProjectActivityCalculator.calculate(periods, 2020, 2024, CURRENT_YEAR);

        assertEquals(List.of(1L, 1L, 1L, 1L, 1L), counts(activity));
        assertEquals(2L, activity.total());
    }

    @Test
    void shouldSkipProjectWithoutStartDate() {
        var periods = List.of(period(1, null, "2024-12-31", "2022-01-01", null));

        var activity = ProjectActivityCalculator.calculate(periods, 2020, 2024, CURRENT_YEAR);

        assertEquals(0L, activity.total());
        assertTrue(activity.yearlyCounts().isEmpty());
        assertNull(activity.minYear());
        assertNull(activity.maxYear());
    }

    @Test
    void shouldTreatOngoingParticipationAsRunningToCurrentYear() {
        var periods = List.of(period(1, "2024-01-01", null, null, null));

        var activity = ProjectActivityCalculator.calculate(periods, null, null, CURRENT_YEAR);

        assertEquals(2024, activity.minYear());
        assertEquals(CURRENT_YEAR, activity.maxYear());
        assertEquals(List.of(1L, 1L, 1L), counts(activity));
    }

    @Test
    void shouldCountProjectOncePerYearForMultipleContributions() {
        var periods = List.of(
            period(1, "2020-01-01", "2023-12-31", "2020-01-01", "2021-12-31"),
            period(1, "2020-01-01", "2023-12-31", "2021-01-01", "2023-12-31"));

        var activity = ProjectActivityCalculator.calculate(periods, 2020, 2023, CURRENT_YEAR);

        assertEquals(List.of(1L, 1L, 1L, 1L), counts(activity));
        assertEquals(1L, activity.total());
    }

    @Test
    void shouldSkipContributionOutsideProjectPeriod() {
        var periods = List.of(period(1, "2020-01-01", "2021-03-31", "2021-06-01", "2022-12-31"));

        var activity = ProjectActivityCalculator.calculate(periods, 2020, 2022, CURRENT_YEAR);

        assertEquals(0L, activity.total());
        assertTrue(activity.yearlyCounts().isEmpty());
    }

    @Test
    void shouldCountDistinctProjectsInTotalInsteadOfSummingYears() {
        var periods = List.of(
            period(1, "2020-01-01", "2022-12-31", null, null),
            period(2, "2021-01-01", "2021-12-31", null, null));

        var activity = ProjectActivityCalculator.calculate(periods, 2020, 2022, CURRENT_YEAR);

        assertEquals(List.of(1L, 2L, 1L), counts(activity));
        assertEquals(2L, activity.total());
    }

    @Test
    void shouldCountOnlyProjectsActiveInsideSelectedRangeInTotal() {
        var periods = List.of(
            period(1, "2018-01-01", "2019-12-31", null, null),
            period(2, "2021-01-01", "2022-12-31", null, null));

        var activity = ProjectActivityCalculator.calculate(periods, 2021, 2022, CURRENT_YEAR);

        assertEquals(1L, activity.total());
        assertEquals(2018, activity.minYear());
        assertEquals(2022, activity.maxYear());
    }

    @Test
    void shouldReturnProjectIdsActiveInGivenYear() {
        var periods = List.of(
            period(1, "2020-01-01", "2022-12-31", null, null),
            period(2, "2021-01-01", "2021-12-31", null, null),
            period(3, "2023-01-01", "2024-12-31", null, null));

        assertEquals(Set.of(1, 2),
            ProjectActivityCalculator.projectIdsForYear(periods, 2021, CURRENT_YEAR));
        assertEquals(Set.of(),
            ProjectActivityCalculator.projectIdsForYear(periods, 2019, CURRENT_YEAR));
    }
}
