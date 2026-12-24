package rs.teslaris.core.unit;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import rs.teslaris.core.util.search.ExpressionTransformer;

public class ExpressionTransformerTest {

    private final ExpressionTransformer expressionTransformer = new ExpressionTransformer();

    @Test
    public void shouldMatchAllForEmptyOrWildcardExpression() {
        assertTrue(expressionTransformer.parseAdvancedQuery(List.of()).isMatchAll());
        assertTrue(expressionTransformer.parseAdvancedQuery(List.of("*")).isMatchAll());
    }

    @Test
    public void shouldBuildQueryFromFieldValueTerms() {
        var query = expressionTransformer.parseAdvancedQuery(
            List.of("title_sr:test", "AND", "keywords_sr:\"open science\"", "NOT", "type:THESIS"));

        assertTrue(query.isBool());
    }

    @Test
    public void shouldKeepColonsInsideTheValue() {
        assertDoesNotThrow(
            () -> expressionTransformer.parseAdvancedQuery(List.of("doi:10.1000/a:b")));
    }

    @ParameterizedTest
    @ValueSource(strings = {"test", "title_sr:", ":test", " :test", "title_sr: "})
    public void shouldRejectTermWithoutFieldOrValue(String term) {
        assertThrows(IllegalArgumentException.class,
            () -> expressionTransformer.parseAdvancedQuery(List.of(term)));
    }

    @Test
    public void shouldRejectTermWithoutFieldInsideExpression() {
        assertThrows(IllegalArgumentException.class,
            () -> expressionTransformer.parseAdvancedQuery(
                List.of("title_sr:test", "OR", "test")));
    }

    @ParameterizedTest
    @ValueSource(strings = {"AND", "OR", "NOT"})
    public void shouldRejectOperatorWithoutTerms(String operator) {
        assertThrows(IllegalArgumentException.class,
            () -> expressionTransformer.parseAdvancedQuery(List.of(operator)));
        assertThrows(IllegalArgumentException.class,
            () -> expressionTransformer.parseAdvancedQuery(List.of("title_sr:test", operator)));
    }
}
