package rs.teslaris.reporting.utility;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch._types.FieldValue;
import co.elastic.clients.elasticsearch._types.SortOrder;
import co.elastic.clients.elasticsearch._types.aggregations.Aggregate;
import co.elastic.clients.elasticsearch._types.aggregations.Aggregation;
import co.elastic.clients.elasticsearch._types.aggregations.TermsInclude;
import co.elastic.clients.elasticsearch._types.query_dsl.Query;
import co.elastic.clients.elasticsearch.core.SearchResponse;
import co.elastic.clients.elasticsearch.core.search.Hit;
import co.elastic.clients.json.JsonData;
import co.elastic.clients.util.NamedValue;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import rs.teslaris.core.util.functional.Pair;
import rs.teslaris.core.util.visibility.PublicVisibility;
import rs.teslaris.core.util.visibility.PublicVisibilityQueries;

public final class FundingLeaderboardQueries {

    public static final String FUNDING_INDEX = "funding";

    public static final String AMOUNTS_AGGREGATION = "amounts";

    private static final String IN_SCOPE_AGGREGATION = "in_scope";

    private static final String BY_CURRENCY_AGGREGATION = "by_currency";

    private static final String BY_CONTRIBUTOR_AGGREGATION = "by_contributor";

    private static final String TOTAL_AGGREGATION = "total";

    private static final int MAX_CURRENCIES = 20;

    private static final int LEADERBOARD_SIZE = 10;

    private FundingLeaderboardQueries() {
    }

    public static Query fundingsStartingIn(int fromYear, int toYear,
                                           List<Integer> hiddenProjectIds) {
        return PublicVisibilityQueries.restrictForAnonymous(Query.of(q -> q.bool(b -> {
            b.must(m -> m.range(r -> r
                .field("date_from")
                .gte(JsonData.of(fromYear + "-01-01"))
                .lte(JsonData.of(toYear + "-12-31"))));

            if (!hiddenProjectIds.isEmpty()) {
                b.mustNot(mn -> mn.terms(t -> t
                    .field("project_id")
                    .terms(v -> v.value(hiddenProjectIds.stream()
                        .map(FieldValue::of)
                        .toList()))));
            }

            return b;
        })));
    }

    public static Aggregation amountByCurrencyAndContributor(String path,
                                                             String contributorField,
                                                             Query scope,
                                                             List<Integer> includedIds) {
        return Aggregation.of(a -> a
            .nested(n -> n.path(path))
            .aggregations(IN_SCOPE_AGGREGATION, f -> f
                .filter(scope)
                .aggregations(BY_CURRENCY_AGGREGATION, c -> c
                    .terms(t -> t.field(path + ".currency_code").size(MAX_CURRENCIES))
                    .aggregations(BY_CONTRIBUTOR_AGGREGATION, t -> t
                        .terms(terms -> {
                            terms.field(contributorField)
                                .size(LEADERBOARD_SIZE)
                                .order(List.of(
                                    NamedValue.of(TOTAL_AGGREGATION, SortOrder.Desc),
                                    NamedValue.of("_key", SortOrder.Asc)));

                            if (Objects.nonNull(includedIds)) {
                                terms.include(TermsInclude.of(i -> i.terms(
                                    includedIds.stream().map(Object::toString).toList())));
                            }

                            return terms;
                        })
                        .aggregations(TOTAL_AGGREGATION, s -> s
                            .sum(sum -> sum.field(path + ".amount")))))));
    }

    public static List<Pair<String, List<Pair<Integer, Double>>>> readAmounts(
        SearchResponse<Void> response) {
        var leaderboards = new ArrayList<Pair<String, List<Pair<Integer, Double>>>>();
        if (Objects.isNull(response) || Objects.isNull(response.aggregations())) {
            return leaderboards;
        }

        var amounts = response.aggregations().get(AMOUNTS_AGGREGATION);
        if (Objects.isNull(amounts) || !amounts.isNested()) {
            return leaderboards;
        }

        Aggregate inScope = amounts.nested().aggregations().get(IN_SCOPE_AGGREGATION);
        if (Objects.isNull(inScope) || !inScope.isFilter()) {
            return leaderboards;
        }

        Aggregate byCurrency = inScope.filter().aggregations().get(BY_CURRENCY_AGGREGATION);
        if (Objects.isNull(byCurrency) || !byCurrency.isSterms()) {
            return leaderboards;
        }

        byCurrency.sterms().buckets().array().forEach(currencyBucket -> {
            Aggregate byContributor =
                currencyBucket.aggregations().get(BY_CONTRIBUTOR_AGGREGATION);
            if (Objects.isNull(byContributor) || !byContributor.isLterms()) {
                return;
            }

            var totals = new ArrayList<Pair<Integer, Double>>();
            byContributor.lterms().buckets().array().forEach(bucket -> totals.add(new Pair<>(
                Math.toIntExact(bucket.key()),
                bucket.aggregations().get(TOTAL_AGGREGATION).sum().value())));

            leaderboards.add(new Pair<>(currencyBucket.key().stringValue(), totals));
        });

        return leaderboards;
    }

    public static List<Integer> hiddenDatabaseIds(ElasticsearchClient elasticsearchClient,
                                                  String indexName) throws IOException {
        var response = elasticsearchClient.search(s -> s
                .index(indexName)
                .size(10000)
                .query(q -> q.term(t -> t.field(PublicVisibility.INDEX_FIELD).value(false)))
                .source(sc -> sc.filter(f -> f.includes("databaseId"))),
            ObjectNode.class);

        if (Objects.isNull(response)) {
            return List.of();
        }

        return response.hits().hits().stream()
            .map(Hit::source)
            .filter(Objects::nonNull)
            .map(source -> source.path("databaseId"))
            .filter(node -> node.isNumber())
            .map(node -> node.asInt())
            .toList();
    }
}
