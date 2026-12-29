package rs.teslaris.reporting.dto;

import java.util.List;
import rs.teslaris.core.util.functional.Pair;

public record CurrencyLeaderboard<T>(
    String currencyCode,
    List<Pair<T, Double>> leaderboardData
) {
}
