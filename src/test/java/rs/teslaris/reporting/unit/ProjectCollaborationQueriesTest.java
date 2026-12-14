package rs.teslaris.reporting.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static rs.teslaris.reporting.unit.ProjectParticipationSources.participation;
import static rs.teslaris.reporting.unit.ProjectParticipationSources.project;

import com.fasterxml.jackson.databind.node.ObjectNode;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import rs.teslaris.reporting.utility.ProjectCollaborationQueries;
import rs.teslaris.reporting.utility.ProjectCollaborationQueries.ParticipationPeriod;

class ProjectCollaborationQueriesTest {

    private static final List<ObjectNode> TICKET_EXAMPLE =
        List.of(project(10,
            participation(1, "2022-01-01", "2023-12-31"),
            participation(2, "2023-01-01", "2024-12-31")));

    @AfterEach
    void resetRequest() {
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    void shouldCountProjectWhenParticipationsOverlapInReportingPeriod() {
        // when
        var result = ProjectCollaborationQueries.sharedProjectsByCollaborator(1, TICKET_EXAMPLE,
            2023, 2023);

        // then
        assertEquals(Map.of(2, Set.of(10)), result);
    }

    @Test
    void shouldNotCountProjectWhenParticipationsDoNotOverlapInReportingPeriod() {
        // when
        var onlyFirstYear = ProjectCollaborationQueries.sharedProjectsByCollaborator(1,
            TICKET_EXAMPLE, 2022, 2022);
        var onlyLastYear = ProjectCollaborationQueries.sharedProjectsByCollaborator(1,
            TICKET_EXAMPLE, 2024, 2024);

        // then
        assertTrue(onlyFirstYear.isEmpty());
        assertTrue(onlyLastYear.isEmpty());
    }

    @Test
    void shouldCountSharedProjectOnceWhenPersonsHaveSeveralContributions() {
        // given
        var projects = List.of(
            project(10,
                participation(1, "2020-01-01", "2020-12-31"),
                participation(1, "2022-01-01", "2022-12-31"),
                participation(2, "2020-06-01", "2020-07-01"),
                participation(2, "2022-06-01", "2022-07-01")),
            project(11,
                participation(1, "2021-01-01", null),
                participation(2, "2024-01-01", null)));

        // when
        var result =
            ProjectCollaborationQueries.sharedProjectsByCollaborator(1, projects, 2020, 2024);

        // then
        assertEquals(Map.of(2, Set.of(10, 11)), result);
    }

    @Test
    void shouldIgnoreParticipationsWithoutPerson() {
        // given
        var projects = List.of(project(10,
            participation(1, "2022-01-01", null),
            participation(null, "2022-01-01", null)));

        // when
        var result =
            ProjectCollaborationQueries.sharedProjectsByCollaborator(1, projects, 2022, 2024);

        // then
        assertTrue(result.isEmpty());
    }

    @Test
    void shouldClipPeriodToReportingWindow() {
        // given
        var period = new ParticipationPeriod(1, LocalDate.of(2020, 1, 1), null);
        var window =
            new ParticipationPeriod(null, LocalDate.of(2022, 1, 1), LocalDate.of(2022, 12, 31));

        // when
        var clipped = period.clippedTo(window);

        // then
        assertEquals(new ParticipationPeriod(1, LocalDate.of(2022, 1, 1),
            LocalDate.of(2022, 12, 31)), clipped.orElseThrow());
    }

    @Test
    void shouldReturnNoPeriodWhenOutsideReportingWindow() {
        // given
        var period =
            new ParticipationPeriod(1, LocalDate.of(2020, 1, 1), LocalDate.of(2020, 12, 31));
        var window =
            new ParticipationPeriod(null, LocalDate.of(2022, 1, 1), LocalDate.of(2022, 12, 31));

        // when
        var clipped = period.clippedTo(window);

        // then
        assertTrue(clipped.isEmpty());
    }

    @Test
    void shouldRestrictProjectsToVisibleOnesForAnonymousUser() {
        // given
        RequestContextHolder.setRequestAttributes(
            new ServletRequestAttributes(new MockHttpServletRequest()));

        // when
        var query =
            ProjectCollaborationQueries.projectsWithPersonsInYears(List.of(1, 2), 2020, 2024)
                .toString();

        // then
        assertTrue(query.contains("is_publicly_visible"));
        assertTrue(query.contains("participations.person_id"));
    }

    @Test
    void shouldNotRestrictProjectsWhenRequestIsNotAnonymous() {
        // when
        var query = ProjectCollaborationQueries.projectsWithPersonsInYears(List.of(1), 2020, 2024)
            .toString();

        // then
        assertFalse(query.contains("is_publicly_visible"));
    }
}
