package rs.teslaris.reporting.controller.leaderboards;

import java.time.LocalDate;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import rs.teslaris.core.indexmodel.PersonIndex;
import rs.teslaris.core.util.functional.Pair;
import rs.teslaris.reporting.dto.CommissionAssessmentPointsPersonLeaderboard;
import rs.teslaris.reporting.dto.CurrencyLeaderboard;
import rs.teslaris.reporting.service.interfaces.leaderboards.PersonLeaderboardService;

@RestController
@RequestMapping("/api/leaderboard-data/person")
@RequiredArgsConstructor
public class PersonLeaderboardController {

    private final PersonLeaderboardService personLeaderboardService;


    @GetMapping("/publications")
    public List<Pair<PersonIndex, Long>> getTopResearchersByPublicationCount(
        @RequestParam Integer institutionId, @RequestParam Integer yearFrom,
        @RequestParam Integer yearTo) {
        return personLeaderboardService.getTopResearchersByPublicationCount(institutionId, yearFrom,
            yearTo);
    }

    @GetMapping("/citations")
    public List<Pair<PersonIndex, Long>> getResearchersWithMostCitations(
        @RequestParam Integer institutionId, @RequestParam Integer yearFrom,
        @RequestParam Integer yearTo) {
        return personLeaderboardService.getResearchersWithMostCitations(institutionId, yearFrom,
            yearTo);
    }

    @GetMapping("/assessment-points")
    public List<CommissionAssessmentPointsPersonLeaderboard> getResearchersWithMostAssessmentPoints(
        @RequestParam Integer institutionId, @RequestParam Integer yearFrom,
        @RequestParam Integer yearTo) {
        return personLeaderboardService.getResearchersWithMostAssessmentPoints(institutionId,
            yearFrom, yearTo);
    }

    @GetMapping("/views")
    public List<Pair<PersonIndex, Long>> getResearchersWithMostViews(
        @RequestParam Integer institutionId, @RequestParam LocalDate from,
        @RequestParam LocalDate to) {
        return personLeaderboardService.getTopResearchersByViewCount(institutionId, from, to);
    }

    @GetMapping("/projects")
    public List<Pair<PersonIndex, Long>> getTopResearchersByProjectCount(
        @RequestParam Integer institutionId, @RequestParam Integer yearFrom,
        @RequestParam Integer yearTo) {
        return personLeaderboardService.getTopResearchersByProjectCount(institutionId,
            yearFrom, yearTo);
    }

    @GetMapping("/funding")
    public List<CurrencyLeaderboard<PersonIndex>> getTopResearchersByFunding(
        @RequestParam Integer institutionId, @RequestParam Integer yearFrom,
        @RequestParam Integer yearTo) {
        return personLeaderboardService.getTopResearchersByFunding(institutionId,
            yearFrom, yearTo);
    }
}
