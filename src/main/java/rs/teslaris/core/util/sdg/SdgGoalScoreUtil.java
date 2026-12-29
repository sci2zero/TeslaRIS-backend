package rs.teslaris.core.util.sdg;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import rs.teslaris.core.dto.commontypes.SdgGoalScoreDTO;
import rs.teslaris.core.model.commontypes.SDGoal;
import rs.teslaris.core.model.commontypes.SdgGoalScore;

public final class SdgGoalScoreUtil {

    public static final Comparator<SdgGoalScore> DISPLAY_ORDER =
        Comparator.comparing(SdgGoalScore::score,
                Comparator.nullsLast(Comparator.reverseOrder()))
            .thenComparing(SdgGoalScore::goal);


    private SdgGoalScoreUtil() {
    }

    public static boolean isManual(SdgGoalScore sdgGoalScore) {
        return Objects.isNull(sdgGoalScore.score());
    }

    public static Set<SdgGoalScore> normalise(Collection<SdgGoalScore> sdgs) {
        if (Objects.isNull(sdgs)) {
            return null;
        }

        return new HashSet<>(byGoal(sdgs).values());
    }

    public static List<SdgGoalScore> sortedForDisplay(Collection<SdgGoalScore> sdgs) {
        if (Objects.isNull(sdgs)) {
            return null;
        }

        return byGoal(sdgs).values().stream().sorted(DISPLAY_ORDER).toList();
    }

    public static List<String> goalNames(Collection<SdgGoalScore> sdgs) {
        if (Objects.isNull(sdgs)) {
            return new ArrayList<>();
        }

        return new ArrayList<>(sortedForDisplay(sdgs).stream()
            .map(sdg -> sdg.goal().name())
            .toList());
    }

    public static Set<SdgGoalScore> applyUserSelection(Set<SdgGoalScore> stored,
                                                       List<SdgGoalScoreDTO> selection) {
        if (Objects.isNull(selection)) {
            return stored;
        }

        if (selection.isEmpty() && Objects.isNull(stored)) {
            return null;
        }

        var storedByGoal = byGoal(stored);
        var result = new HashSet<SdgGoalScore>();
        selection.stream()
            .filter(Objects::nonNull)
            .map(SdgGoalScoreDTO::goal)
            .filter(Objects::nonNull)
            .distinct()
            .forEach(goal -> result.add(
                storedByGoal.getOrDefault(goal, new SdgGoalScore(goal, null))));

        return result;
    }

    public static Set<SdgGoalScore> fromSubmitted(List<SdgGoalScoreDTO> submitted) {
        if (Objects.isNull(submitted)) {
            return null;
        }

        return normalise(submitted.stream()
            .filter(Objects::nonNull)
            .map(sdg -> new SdgGoalScore(sdg.goal(), sdg.score()))
            .toList());
    }

    public static Set<SdgGoalScore> mergeClassification(Set<SdgGoalScore> stored,
                                                        Collection<SdgGoalScore> classified) {
        var result = new EnumMap<SDGoal, SdgGoalScore>(SDGoal.class);
        byGoal(stored).values().stream()
            .filter(SdgGoalScoreUtil::isManual)
            .forEach(manual -> result.put(manual.goal(), manual));

        byGoal(classified).values().stream()
            .filter(automatic -> !isManual(automatic))
            .forEach(automatic -> result.putIfAbsent(automatic.goal(), automatic));

        return new HashSet<>(result.values());
    }

    private static Map<SDGoal, SdgGoalScore> byGoal(Collection<SdgGoalScore> sdgs) {
        var byGoal = new EnumMap<SDGoal, SdgGoalScore>(SDGoal.class);
        if (Objects.isNull(sdgs)) {
            return byGoal;
        }

        sdgs.stream()
            .filter(sdg -> Objects.nonNull(sdg) && Objects.nonNull(sdg.goal()))
            .forEach(sdg -> byGoal.merge(sdg.goal(), sdg, SdgGoalScoreUtil::preferred));

        return byGoal;
    }

    private static SdgGoalScore preferred(SdgGoalScore first, SdgGoalScore second) {
        if (isManual(first)) {
            return first;
        }

        if (isManual(second)) {
            return second;
        }

        return first.score() >= second.score() ? first : second;
    }
}
