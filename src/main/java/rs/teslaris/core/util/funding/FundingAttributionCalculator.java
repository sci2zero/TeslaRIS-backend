package rs.teslaris.core.util.funding;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import rs.teslaris.core.dto.funding.FundingAttributionDTO;
import rs.teslaris.core.dto.funding.FundingPartAttributionDTO;

/**
 * Puts the full amount of each part in the start year of its funding, for each currency.
 */
public final class FundingAttributionCalculator {

    private FundingAttributionCalculator() {
    }

    public static FundingAttributionDTO calculate(Collection<FundingPartAttributionDTO> parts,
                                                  Integer fromYear, Integer toYear) {
        var validParts = validDistinctParts(parts);
        if (validParts.isEmpty()) {
            return new FundingAttributionDTO(Map.of(), List.of(), null, null);
        }

        var minYear = validParts.stream().mapToInt(FundingAttributionCalculator::year).min()
            .getAsInt();
        var maxYear = validParts.stream().mapToInt(FundingAttributionCalculator::year).max()
            .getAsInt();

        var from = Objects.requireNonNullElse(fromYear, minYear);
        var to = Objects.requireNonNullElse(toYear, maxYear);

        var amountsByYear = new TreeMap<Integer, Map<String, Double>>();
        for (int year = from; year <= to; year++) {
            amountsByYear.put(year, new TreeMap<>());
        }

        var totals = new TreeMap<String, Double>();
        for (var part : validParts) {
            var yearAmounts = amountsByYear.get(year(part));
            if (Objects.isNull(yearAmounts)) {
                continue;
            }

            yearAmounts.merge(part.currencyCode(), part.amount(), Double::sum);
            totals.merge(part.currencyCode(), part.amount(), Double::sum);
        }

        var yearly = new ArrayList<FundingAttributionDTO.YearlyFunding>();
        amountsByYear.forEach((year, amounts) ->
            yearly.add(new FundingAttributionDTO.YearlyFunding(year, amounts)));

        return new FundingAttributionDTO(totals, yearly, minYear, maxYear);
    }

    public static List<FundingPartAttributionDTO> partsForYear(
        Collection<FundingPartAttributionDTO> parts, int year) {
        return validDistinctParts(parts).stream()
            .filter(part -> year(part) == year)
            .toList();
    }

    private static List<FundingPartAttributionDTO> validDistinctParts(
        Collection<FundingPartAttributionDTO> parts) {
        var distinctParts = new LinkedHashMap<Integer, FundingPartAttributionDTO>();
        for (var part : parts) {
            if (Objects.isNull(part.fundingPartId()) || Objects.isNull(part.fundingDateFrom()) ||
                Objects.isNull(part.amount()) || Objects.isNull(part.currencyCode()) ||
                part.currencyCode().isBlank()) {
                continue;
            }

            distinctParts.putIfAbsent(part.fundingPartId(), part);
        }

        return new ArrayList<>(distinctParts.values());
    }

    private static int year(FundingPartAttributionDTO part) {
        return part.fundingDateFrom().getYear();
    }
}
