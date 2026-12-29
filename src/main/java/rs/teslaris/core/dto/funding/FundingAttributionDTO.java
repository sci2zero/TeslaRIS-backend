package rs.teslaris.core.dto.funding;

import java.util.List;
import java.util.Map;

public record FundingAttributionDTO(
    Map<String, Double> totalByCurrency,
    List<YearlyFunding> yearly,
    Integer minYear,
    Integer maxYear
) {

    public record YearlyFunding(Integer year, Map<String, Double> amountByCurrency) {
    }
}
