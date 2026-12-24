package rs.teslaris.core.util.search;

import co.elastic.clients.elasticsearch._types.query_dsl.BoolQuery;
import co.elastic.clients.elasticsearch._types.query_dsl.MatchAllQuery;
import co.elastic.clients.elasticsearch._types.query_dsl.Query;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Stack;
import org.springframework.stereotype.Component;

@Component
public class ExpressionTransformer {
    private final Map<String, Integer> priorities = Map.of("AND", 2, "OR", 1, "NOT", 3);

    public Query parseAdvancedQuery(List<String> expression) {
        if (expression.isEmpty() || (expression.size() == 1 && expression.getFirst().equals("*"))) {
            return MatchAllQuery.of(ma -> ma)._toQuery();
        }

        return buildQueryFromPostFixExpression(transformToPostFixNotation(expression));
    }

    private List<String> transformToPostFixNotation(List<String> expression) {
        var tokenStack = new Stack<String>();
        var postfixExpression = new ArrayList<String>();

        for (String token : expression) {
            if (!priorities.containsKey(token)) {
                postfixExpression.add(token);
            } else {
                while (!tokenStack.isEmpty() &&
                    priorities.get(token) <= priorities.getOrDefault(tokenStack.peek(), 0)) {
                    postfixExpression.add(tokenStack.pop());
                }
                tokenStack.push(token);
            }
        }

        while (!tokenStack.isEmpty()) {
            postfixExpression.add(tokenStack.pop());
        }

        return postfixExpression;
    }

    private Query buildQueryFromPostFixExpression(List<String> postfixExpression) {
        var queryStack = new Stack<Query>();

        for (var token : postfixExpression) {
            switch (token.toUpperCase()) {
                case "AND":
                    var mustContain = pop(queryStack, token);
                    var alsoMustContain = pop(queryStack, token);
                    queryStack.push(BoolQuery.of(q -> {
                        q.must(mustContain);
                        q.must(alsoMustContain);
                        return q;
                    })._toQuery());
                    break;
                case "OR":
                    var shouldContain = pop(queryStack, token);
                    var alsoShouldContain = pop(queryStack, token);
                    queryStack.push(BoolQuery.of(q -> {
                        q.should(shouldContain);
                        q.should(alsoShouldContain);
                        return q;
                    })._toQuery());
                    break;
                case "NOT":
                    var mustNotContain = pop(queryStack, token);
                    var mustContainInstead = pop(queryStack, token);
                    queryStack.push(BoolQuery.of(q -> {
                        q.must(mustContainInstead);
                        q.mustNot(mustNotContain);
                        return q;
                    })._toQuery());
                    break;
                default:
                    var fieldValueTuple = token.split(":", 2);
                    if (fieldValueTuple.length != 2 || fieldValueTuple[0].isBlank() ||
                        fieldValueTuple[1].isBlank()) {
                        throw new IllegalArgumentException(
                            "Invalid search term '" + token + "', expected field:value.");
                    }

                    var searchType = SearchType.regular;
                    if (fieldValueTuple[1].startsWith("\"") && fieldValueTuple[1].endsWith("\"")) {
                        searchType = SearchType.phrase;
                    }

                    queryStack.push(CustomQueryBuilder.buildQuery(
                        searchType,
                        fieldValueTuple[0],
                        fieldValueTuple[1]));
            }
        }

        if (queryStack.isEmpty()) {
            throw new IllegalArgumentException("Empty search expression.");
        }

        return queryStack.pop();
    }

    private Query pop(Stack<Query> queryStack, String operator) {
        if (queryStack.isEmpty()) {
            throw new IllegalArgumentException(
                "Operator " + operator + " is missing a search term.");
        }

        return queryStack.pop();
    }
}
