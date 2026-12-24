package rs.teslaris.exporter.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.data.mongodb.core.query.Query;
import rs.teslaris.exporter.util.skgif.GrantFilteringUtil;
import rs.teslaris.exporter.util.skgif.SKGIFFilterCriteria;

public class GrantFilteringUtilTest {

    private static Document filter(String filterQuery) {
        var query = new Query();
        GrantFilteringUtil.addQueryFilters(new SKGIFFilterCriteria(filterQuery), query);
        return query.getQueryObject();
    }

    @Test
    public void shouldSupportSpecDurationFiltersOnly() {
        assertTrue(GrantFilteringUtil.SUPPORTED_FILTERS.contains("cf.duration.start.from"));
        assertTrue(GrantFilteringUtil.SUPPORTED_FILTERS.contains("cf.duration.start.to"));
        assertTrue(GrantFilteringUtil.SUPPORTED_FILTERS.contains("cf.duration.end.from"));
        assertFalse(GrantFilteringUtil.SUPPORTED_FILTERS.contains("duration.start"));
        assertFalse(GrantFilteringUtil.SUPPORTED_FILTERS.contains("duration.end"));
    }

    @Test
    public void shouldMatchStartFromByEndOfPartialStart() {
        // When
        var json = filter("cf.duration.start.from:2023-06-15").toJson();

        // Then
        assertTrue(json.contains("{\"date_from.year\": {\"$gt\": 2023}}"));
        assertTrue(json.contains("{\"date_from.month\": {\"$gt\": 6}}"));
        assertTrue(json.contains("{\"date_from.day\": {\"$gte\": 15}}"));
        assertTrue(json.contains("{\"date_from.month\": null}"));
        assertTrue(json.contains("{\"date_from.day\": null}"));
    }

    @Test
    public void shouldMatchStartToByStartOfPartialStart() {
        // When
        var json = filter("cf.duration.start.to:2023").toJson();

        // Then
        assertTrue(json.contains("{\"date_from.year\": {\"$lt\": 2023}}"));
        assertTrue(json.contains("{\"date_from.month\": {\"$lt\": 12}}"));
        assertTrue(json.contains("{\"date_from.day\": {\"$lte\": 31}}"));
    }

    @Test
    public void shouldMatchEndFromOnEndDate() {
        // When
        var json = filter("cf.duration.end.from:2025-12-31T23:59:59Z").toJson();

        // Then
        assertTrue(json.contains("{\"date_to.year\": {\"$gt\": 2025}}"));
        assertTrue(json.contains("{\"date_to.day\": {\"$gte\": 31}}"));
        assertFalse(json.contains("date_from"));
    }

    @Test
    public void shouldFallBackToProjectDatesWhenFundingHasNone() {
        // When
        var json = filter("cf.duration.start.from:2023").toJson();

        // Then
        assertTrue(json.contains("{\"date_from.year\": null}"));
        assertTrue(json.contains("{\"project.date_from.year\": {\"$gt\": 2023}}"));
    }

    @Test
    public void shouldCombineDurationFilters() {
        // When
        var query = filter("cf.duration.start.from:2020,cf.duration.start.to:2022");

        // Then
        assertEquals(1, query.size());
        assertTrue(query.toJson().contains("{\"date_from.year\": {\"$gt\": 2020}}"));
        assertTrue(query.toJson().contains("{\"date_from.year\": {\"$lt\": 2022}}"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"2023-13", "2023-02-30", "23-01-01", "yesterday", "2023-1-1"})
    public void shouldRejectInvalidDurationDate(String value) {
        assertThrows(IllegalArgumentException.class,
            () -> filter("cf.duration.start.from:" + value));
    }
}
