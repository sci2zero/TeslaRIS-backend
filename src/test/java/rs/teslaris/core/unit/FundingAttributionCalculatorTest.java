package rs.teslaris.core.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import rs.teslaris.core.dto.funding.FundingAttributionDTO;
import rs.teslaris.core.dto.funding.FundingPartAttributionDTO;
import rs.teslaris.core.util.funding.FundingAttributionCalculator;

class FundingAttributionCalculatorTest {

    private static FundingPartAttributionDTO part(Integer partId, String dateFrom, Double amount,
                                                  String currencyCode) {
        return new FundingPartAttributionDTO(partId, 10, 100,
            dateFrom == null ? null : LocalDate.parse(dateFrom), amount, currencyCode);
    }

    private static List<Map<String, Double>> yearlyAmounts(FundingAttributionDTO attribution) {
        return attribution.yearly().stream()
            .map(FundingAttributionDTO.YearlyFunding::amountByCurrency)
            .toList();
    }

    @Test
    void shouldPutWholeAmountIntoFundingStartYear() {
        var parts = List.of(part(1, "2023-09-01", 100000.0, "EUR"));

        var attribution = FundingAttributionCalculator.calculate(parts, 2022, 2025);

        assertEquals(List.of(Map.of(), Map.of("EUR", 100000.0), Map.of(), Map.of()),
            yearlyAmounts(attribution));
        assertEquals(Map.of("EUR", 100000.0), attribution.totalByCurrency());
    }

    @Test
    void shouldFilterByFundingStartYear() {
        var parts = List.of(
            part(1, "2020-01-01", 10.0, "EUR"),
            part(2, "2022-05-01", 20.0, "EUR"),
            part(3, "2024-05-01", 40.0, "EUR"));

        var attribution = FundingAttributionCalculator.calculate(parts, 2021, 2023);

        assertEquals(Map.of("EUR", 20.0), attribution.totalByCurrency());
        assertEquals(2020, attribution.minYear());
        assertEquals(2024, attribution.maxYear());
    }

    @Test
    void shouldUseFundingYearsWhenRangeIsMissing() {
        var parts = List.of(
            part(1, "2020-01-01", 10.0, "EUR"),
            part(2, "2022-05-01", 20.0, "EUR"));

        var attribution = FundingAttributionCalculator.calculate(parts, null, null);

        assertEquals(3, attribution.yearly().size());
        assertEquals(2020, attribution.yearly().getFirst().year());
        assertEquals(Map.of("EUR", 30.0), attribution.totalByCurrency());
    }

    @Test
    void shouldKeepCurrenciesApart() {
        var parts = List.of(
            part(1, "2023-01-01", 100.0, "EUR"),
            part(2, "2023-02-01", 50.0, "EUR"),
            part(3, "2023-03-01", 1000.0, "RSD"));

        var attribution = FundingAttributionCalculator.calculate(parts, 2023, 2023);

        assertEquals(Map.of("EUR", 150.0, "RSD", 1000.0), attribution.totalByCurrency());
        assertEquals(List.of(Map.of("EUR", 150.0, "RSD", 1000.0)), yearlyAmounts(attribution));
    }

    @Test
    void shouldCountEachPartOnce() {
        var parts = List.of(
            part(1, "2023-01-01", 100.0, "EUR"),
            part(1, "2023-01-01", 100.0, "EUR"));

        var attribution = FundingAttributionCalculator.calculate(parts, 2023, 2023);

        assertEquals(Map.of("EUR", 100.0), attribution.totalByCurrency());
    }

    @Test
    void shouldSkipPartsWithoutStartDateOrCurrency() {
        var parts = List.of(
            part(1, null, 100.0, "EUR"),
            part(2, "2023-01-01", 100.0, null),
            part(3, "2023-01-01", 100.0, " "));

        var attribution = FundingAttributionCalculator.calculate(parts, 2023, 2023);

        assertTrue(attribution.totalByCurrency().isEmpty());
        assertTrue(attribution.yearly().isEmpty());
        assertNull(attribution.minYear());
        assertNull(attribution.maxYear());
    }

    @Test
    void shouldReturnPartsOfOneYear() {
        var parts = List.of(
            part(1, "2023-01-01", 100.0, "EUR"),
            part(2, "2022-01-01", 100.0, "EUR"),
            part(1, "2023-01-01", 100.0, "EUR"));

        var result = FundingAttributionCalculator.partsForYear(parts, 2023);

        assertEquals(1, result.size());
        assertEquals(1, result.getFirst().fundingPartId());
    }
}
