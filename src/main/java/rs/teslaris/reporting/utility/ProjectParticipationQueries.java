package rs.teslaris.reporting.utility;

import co.elastic.clients.elasticsearch._types.SortOrder;
import co.elastic.clients.elasticsearch._types.aggregations.Aggregate;
import co.elastic.clients.elasticsearch._types.aggregations.Aggregation;
import co.elastic.clients.elasticsearch._types.aggregations.TermsInclude;
import co.elastic.clients.elasticsearch._types.query_dsl.Query;
import co.elastic.clients.elasticsearch.core.SearchResponse;
import co.elastic.clients.json.JsonData;
import co.elastic.clients.util.NamedValue;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import rs.teslaris.core.util.functional.Pair;
import rs.teslaris.core.util.visibility.PublicVisibilityQueries;

public final class ProjectParticipationQueries {

    public static final String PROJECT_INDEX = "project";

    public static final String PARTICIPATIONS_AGGREGATION = "participations";

    private static final String IN_SCOPE_AGGREGATION = "in_scope";

    private static final String BY_CONTRIBUTOR_AGGREGATION = "by_contributor";

    private static final String PROJECTS_AGGREGATION = "projects";

    private static final String PROJECT_COUNT_AGGREGATION = "project_count";

    private static final int LEADERBOARD_SIZE = 10;

    private ProjectParticipationQueries() {
    }

    public static Query visibleProjects() {
        return PublicVisibilityQueries.restrictForAnonymous(Query.of(q -> q.matchAll(m -> m)));
    }

    public static Query overlapsYears(int fromYear, int toYear) {
        return Query.of(q -> q.bool(b -> b
            .must(m -> m.range(r -> r
                .field("participations.date_from")
                .lte(JsonData.of(toYear + "-12-31"))))
            .should(s -> s.range(r -> r
                .field("participations.date_to")
                .gte(JsonData.of(fromYear + "-01-01"))))
            .should(s -> s.bool(nb -> nb
                .mustNot(mn -> mn.exists(e -> e.field("participations.date_to")))))
            .minimumShouldMatch("1")));
    }

    public static Aggregation projectCountByContributor(String contributorField, Query scope,
                                                        List<Integer> includedIds) {
        return Aggregation.of(a -> a
            .nested(n -> n.path("participations"))
            .aggregations(IN_SCOPE_AGGREGATION, f -> f
                .filter(scope)
                .aggregations(BY_CONTRIBUTOR_AGGREGATION, t -> t
                    .terms(terms -> {
                        terms.field(contributorField)
                            .size(LEADERBOARD_SIZE)
                            .order(List.of(
                                NamedValue.of(PROJECTS_AGGREGATION + ">" +
                                    PROJECT_COUNT_AGGREGATION, SortOrder.Desc),
                                NamedValue.of("_key", SortOrder.Asc)));

                        if (Objects.nonNull(includedIds)) {
                            terms.include(TermsInclude.of(i -> i.terms(
                                includedIds.stream().map(Object::toString).toList())));
                        }

                        return terms;
                    })
                    .aggregations(PROJECTS_AGGREGATION, r -> r
                        .reverseNested(rn -> rn)
                        .aggregations(PROJECT_COUNT_AGGREGATION, c -> c
                            .cardinality(cd -> cd.field("databaseId")))))));
    }

    public static List<Pair<Integer, Long>> readProjectCounts(SearchResponse<Void> response) {
        var counts = new ArrayList<Pair<Integer, Long>>();
        if (Objects.isNull(response) || Objects.isNull(response.aggregations())) {
            return counts;
        }

        var participations = response.aggregations().get(PARTICIPATIONS_AGGREGATION);
        if (Objects.isNull(participations) || !participations.isNested()) {
            return counts;
        }

        Aggregate inScope = participations.nested().aggregations().get(IN_SCOPE_AGGREGATION);
        if (Objects.isNull(inScope) || !inScope.isFilter()) {
            return counts;
        }

        Aggregate byContributor =
            inScope.filter().aggregations().get(BY_CONTRIBUTOR_AGGREGATION);
        if (Objects.isNull(byContributor) || !byContributor.isLterms()) {
            return counts;
        }

        byContributor.lterms().buckets().array().forEach(bucket -> {
            var projectCount = bucket.aggregations().get(PROJECTS_AGGREGATION)
                .reverseNested().aggregations().get(PROJECT_COUNT_AGGREGATION)
                .cardinality().value();

            counts.add(new Pair<>(Math.toIntExact(bucket.key()), projectCount));
        });

        return counts;
    }
}
