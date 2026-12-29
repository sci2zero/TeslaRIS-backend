package rs.teslaris.core.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import rs.teslaris.core.dto.commontypes.SdgGoalScoreDTO;
import rs.teslaris.core.model.commontypes.SDGoal;
import rs.teslaris.core.model.commontypes.SdgGoalScore;
import rs.teslaris.core.util.sdg.SdgGoalScoreUtil;

public class SdgGoalScoreUtilTest {

    @Test
    public void shouldKeepOneEntryPerGoalPreferringManualThenHigherScore() {
        var normalised = SdgGoalScoreUtil.normalise(List.of(
            new SdgGoalScore(SDGoal.CLIMATE_ACTION, 0.5),
            new SdgGoalScore(SDGoal.CLIMATE_ACTION, 0.9),
            new SdgGoalScore(SDGoal.NO_POVERTY, 0.7),
            new SdgGoalScore(SDGoal.NO_POVERTY, null)));

        assertEquals(Set.of(new SdgGoalScore(SDGoal.CLIMATE_ACTION, 0.9),
            new SdgGoalScore(SDGoal.NO_POVERTY, null)), normalised);
    }

    @Test
    public void shouldKeepNullAndEmptyDistinct() {
        assertNull(SdgGoalScoreUtil.normalise(null));
        assertTrue(SdgGoalScoreUtil.normalise(List.of()).isEmpty());
    }

    @Test
    public void shouldLeaveStoredGoalsAloneWhenSelectionIsNotSent() {
        var stored = Set.of(new SdgGoalScore(SDGoal.CLIMATE_ACTION, 0.8));

        assertSame(stored, SdgGoalScoreUtil.applyUserSelection(stored, null));
    }

    @Test
    public void shouldKeepMissingGoalsMissingWhenAnEmptySelectionIsSaved() {
        assertNull(SdgGoalScoreUtil.applyUserSelection(null, List.of()));
    }

    @Test
    public void shouldKeepStoredScoresAndAddNewGoalsAsManual() {
        var stored = Set.of(new SdgGoalScore(SDGoal.CLIMATE_ACTION, 0.8),
            new SdgGoalScore(SDGoal.LIFE_ON_LAND, 0.5));

        var result = SdgGoalScoreUtil.applyUserSelection(stored, List.of(
            new SdgGoalScoreDTO(SDGoal.CLIMATE_ACTION, 0.1),
            new SdgGoalScoreDTO(SDGoal.QUALITY_EDUCATION, 0.99)));

        assertEquals(Set.of(new SdgGoalScore(SDGoal.CLIMATE_ACTION, 0.8),
            new SdgGoalScore(SDGoal.QUALITY_EDUCATION, null)), result);
    }

    @Test
    public void shouldKeepSubmittedScoresForRebuiltEntities() {
        var result = SdgGoalScoreUtil.fromSubmitted(List.of(
            new SdgGoalScoreDTO(SDGoal.CLIMATE_ACTION, 0.8),
            new SdgGoalScoreDTO(SDGoal.NO_POVERTY, null)));

        assertEquals(Set.of(new SdgGoalScore(SDGoal.CLIMATE_ACTION, 0.8),
            new SdgGoalScore(SDGoal.NO_POVERTY, null)), result);
        assertNull(SdgGoalScoreUtil.fromSubmitted(null));
    }

    @Test
    public void shouldKeepManualGoalsAndReplaceAutomaticOnesWhenMerging() {
        var stored = Set.of(new SdgGoalScore(SDGoal.NO_POVERTY, null),
            new SdgGoalScore(SDGoal.CLIMATE_ACTION, 0.6));

        var merged = SdgGoalScoreUtil.mergeClassification(stored, Set.of(
            new SdgGoalScore(SDGoal.NO_POVERTY, 0.9),
            new SdgGoalScore(SDGoal.LIFE_BELOW_WATER, 0.7)));

        assertEquals(Set.of(new SdgGoalScore(SDGoal.NO_POVERTY, null),
            new SdgGoalScore(SDGoal.LIFE_BELOW_WATER, 0.7)), merged);
    }

    @Test
    public void shouldMergeIntoMissingGoals() {
        var merged = SdgGoalScoreUtil.mergeClassification(null, Set.of());

        assertTrue(merged.isEmpty());
    }

    @Test
    public void shouldListGoalNamesByScoreWithManualGoalsLast() {
        var names = SdgGoalScoreUtil.goalNames(Set.of(
            new SdgGoalScore(SDGoal.NO_POVERTY, null),
            new SdgGoalScore(SDGoal.LIFE_ON_LAND, 0.4),
            new SdgGoalScore(SDGoal.CLIMATE_ACTION, 0.9)));

        assertEquals(List.of("CLIMATE_ACTION", "LIFE_ON_LAND", "NO_POVERTY"), names);
        assertTrue(SdgGoalScoreUtil.goalNames(null).isEmpty());
    }
}
