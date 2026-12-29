package rs.teslaris.reporting.service.impl.leaderboards;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch._types.ElasticsearchException;
import co.elastic.clients.elasticsearch._types.FieldValue;
import co.elastic.clients.elasticsearch._types.SortOrder;
import co.elastic.clients.elasticsearch._types.aggregations.LongTermsBucket;
import co.elastic.clients.elasticsearch._types.aggregations.StringTermsBucket;
import co.elastic.clients.elasticsearch._types.aggregations.TermsBucketBase;
import co.elastic.clients.elasticsearch._types.aggregations.TermsInclude;
import co.elastic.clients.elasticsearch._types.query_dsl.Query;
import co.elastic.clients.elasticsearch.core.SearchResponse;
import co.elastic.clients.elasticsearch.core.search.Hit;
import co.elastic.clients.json.JsonData;
import co.elastic.clients.util.NamedValue;
import java.io.IOException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import rs.teslaris.core.converter.commontypes.MultilingualContentConverter;
import rs.teslaris.core.indexmodel.PersonIndex;
import rs.teslaris.core.indexrepository.PersonIndexRepository;
import rs.teslaris.core.util.functional.Pair;
import rs.teslaris.core.util.visibility.PublicVisibility;
import rs.teslaris.core.util.visibility.PublicVisibilityQueries;
import rs.teslaris.reporting.dto.CommissionAssessmentPointsPersonLeaderboard;
import rs.teslaris.reporting.dto.CurrencyLeaderboard;
import rs.teslaris.reporting.service.interfaces.leaderboards.PersonLeaderboardService;
import rs.teslaris.reporting.utility.FundingLeaderboardQueries;
import rs.teslaris.reporting.utility.ProjectParticipationQueries;
import rs.teslaris.reporting.utility.QueryUtil;

@Service
@RequiredArgsConstructor
@Slf4j
public class PersonLeaderboardServiceImpl implements PersonLeaderboardService {

    private final ElasticsearchClient elasticsearchClient;

    private final PersonIndexRepository personIndexRepository;


    @Override
    public List<Pair<PersonIndex, Long>> getTopResearchersByPublicationCount(Integer institutionId,
                                                                             Integer fromYear,
                                                                             Integer toYear) {
        var yearRange = QueryUtil.constructYearRange(fromYear, toYear);
        if (Objects.isNull(yearRange.a) || Objects.isNull(yearRange.b)) {
            return Collections.emptyList();
        }

        var searchFields = QueryUtil.getOrganisationUnitAssociationSearchFields(institutionId);
        var allMergedOrganisationUnitIds =
            QueryUtil.getAllMergedOrganisationUnitIds(institutionId);

        var eligiblePersonIds = getEligiblePersonIds(institutionId);
        if (eligiblePersonIds.isEmpty()) {
            return Collections.emptyList();
        }

        try {
            SearchResponse<Void> publicationResponse = elasticsearchClient.search(s -> s
                    .index("document_publication")
                    .size(0)
                    .query(q -> q
                        .bool(b -> b
                            .must(PublicVisibilityQueries.documentVisibilityForCurrentUser())
                            .must(QueryUtil.organisationUnitMatchQuery(allMergedOrganisationUnitIds,
                                searchFields))
                            .must(m -> m.terms(t -> t.field("author_ids").terms(ts -> ts
                                .value(eligiblePersonIds.stream()
                                    .map(FieldValue::of)
                                    .collect(Collectors.toList())))))
                            .must(m -> m.range(
                                r -> r.field("year").gte(JsonData.of(yearRange.a))
                                    .lte(JsonData.of(yearRange.b))))
                            .mustNot(m -> m.term(t -> t.field("type").value("PROCEEDINGS")))
                        )
                    )
                    // The query already restricts documents to eligible authors.
                    .aggregations("by_person", a -> a
                        .terms(t -> t
                            .field("author_ids")
                            .size(10)
                            .include(TermsInclude.of(
                                i -> i.terms(eligiblePersonIds
                                    .stream()
                                    .map(Object::toString)
                                    .toList()
                                )))
                        )
                    )
                , Void.class);

            var byPersonAgg = publicationResponse.aggregations()
                .get("by_person")
                .lterms();

            var topPersonIds = byPersonAgg.buckets()
                .array()
                .stream()
                .map(LongTermsBucket::key)
                .toList();

            if (topPersonIds.isEmpty()) {
                return Collections.emptyList();
            }

            var personMap = new HashMap<Integer, PersonIndex>();
            topPersonIds.forEach(personId -> {
                personIndexRepository.findByDatabaseId(personId.intValue())
                    .filter(PublicVisibility::isVisibleToCurrentUser)
                    .ifPresent(index -> personMap.put(personId.intValue(), index));
            });

            return byPersonAgg.buckets()
                .array()
                .stream()
                .map(b -> {
                    Integer personId = Math.toIntExact(b.key());
                    PersonIndex person = personMap.get(personId);
                    return Objects.nonNull(person) ? new Pair<>(person, b.docCount()) : null;
                })
                .filter(Objects::nonNull)
                .toList();
        } catch (IOException e) {
            log.error("Error while fetching person publication count leaderboard. Reason: {}",
                e.getMessage());
            return Collections.emptyList();
        }
    }

    @Override
    public List<Pair<PersonIndex, Long>> getResearchersWithMostCitations(
        Integer institutionId, Integer fromYear, Integer toYear) {

        if (Objects.isNull(institutionId)) {
            return Collections.emptyList();
        }

        var yearRange = QueryUtil.constructYearRange(fromYear, toYear);
        if (Objects.isNull(yearRange.a) || Objects.isNull(yearRange.b)) {
            return Collections.emptyList();
        }

        var eligiblePersonIds = getEligiblePersonIds(institutionId);
        if (eligiblePersonIds.isEmpty()) {
            return Collections.emptyList();
        }

        SearchResponse<Void> response;
        try {
            response = elasticsearchClient.search(s -> s
                .index("person")
                .size(0)
                .query(q -> q.bool(b -> b
                    .must(m -> m.term(t -> t
                        .field("employment_institutions_id_hierarchy")
                        .value(institutionId)))
                    .must(m -> m.terms(t -> t.field("databaseId").terms(ts -> ts
                        .value(eligiblePersonIds.stream()
                            .map(FieldValue::of)
                            .collect(Collectors.toList())))))
                ))
                .aggregations("by_person", a -> {
                    var agg = a.terms(
                        t -> t
                            .field("databaseId")
                            .size(2000)
                    );

                    for (int year = yearRange.a; year <= yearRange.b; year++) {
                        var currentYear = year;
                        agg.aggregations("year_" + year, sum -> sum
                            .sum(v -> v.field("citations_by_year." + currentYear)));
                    }
                    return agg;
                }), Void.class);
        } catch (IOException e) {
            log.error("Error while fetching person citation count leaderboard. Reason: {}",
                e.getMessage());
            return Collections.emptyList();
        }

        var buckets = response.aggregations()
            .get("by_person")
            .lterms()
            .buckets()
            .array();

        var topPersonIds = buckets.stream()
            .map(LongTermsBucket::key)
            .map(Long::intValue)
            .collect(Collectors.toSet());

        if (topPersonIds.isEmpty()) {
            return Collections.emptyList();
        }

        var personMap = new HashMap<Integer, PersonIndex>();
        topPersonIds.forEach(id ->
            personIndexRepository.findByDatabaseId(id)
                .filter(PublicVisibility::isVisibleToCurrentUser)
                .ifPresent(person -> personMap.put(id, person))
        );

        return buckets.stream()
            .map(bucket -> {
                long periodSum = 0L;
                for (int year = yearRange.a; year <= yearRange.b; year++) {
                    var agg = bucket.aggregations().get("year_" + year).sum();
                    if (agg != null && agg.value() > 0) {
                        periodSum += (long) agg.value();
                    }
                }
                return periodSum > 0 ? new Pair<>((int) bucket.key(), periodSum) : null;
            })
            .filter(Objects::nonNull)
            .sorted((a, b) -> Long.compare(b.b, a.b))
            .limit(10)
            .map(pair -> {
                PersonIndex person = personMap.get(pair.a);
                return person != null ? new Pair<>(person, pair.b) : null;
            })
            .filter(Objects::nonNull)
            .toList();
    }

    @Override
    public List<CommissionAssessmentPointsPersonLeaderboard> getResearchersWithMostAssessmentPoints(
        Integer institutionId,
        Integer fromYear,
        Integer toYear) {
        var yearRange = QueryUtil.constructYearRange(fromYear, toYear);
        if (Objects.isNull(yearRange.a) || Objects.isNull(yearRange.b)) {
            return Collections.emptyList();
        }

        var searchFields = QueryUtil.getOrganisationUnitAssociationSearchFields(institutionId);
        var allMergedOrganisationUnitIds = QueryUtil.getAllMergedOrganisationUnitIds(institutionId);

        var eligiblePersonIds = getEligiblePersonIds(institutionId);
        if (eligiblePersonIds.isEmpty()) {
            return Collections.emptyList();
        }

        var commissions = QueryUtil.fetchCommissionsForOrganisationUnit(institutionId);
        var retVal = new ArrayList<CommissionAssessmentPointsPersonLeaderboard>();

        commissions.forEach(commission -> {
            try {
                SearchResponse<Void> publicationResponse =
                    elasticsearchClient.search(s -> s
                            .index("document_publication")
                            .size(0)
                            .query(q -> q
                                .bool(b -> b
                                    .must(
                                        PublicVisibilityQueries.documentVisibilityForCurrentUser())
                                    .must(QueryUtil.organisationUnitMatchQuery(
                                        allMergedOrganisationUnitIds,
                                        searchFields)
                                    )
                                    .must(m -> m.range(r -> r.field("year")
                                        .gte(JsonData.of(yearRange.a))
                                        .lte(JsonData.of(yearRange.b))))
                                    .mustNot(m -> m.term(t -> t.field("type").value("PROCEEDINGS")))
                                )
                            )
                            .aggregations("by_person", a -> a
                                .nested(n -> n.path("assessment_points"))
                                .aggregations("filtered_by_person", fa -> fa
                                    .filter(f -> f
                                        .terms(t -> t.field("assessment_points.a").terms(ts -> ts
                                            .value(eligiblePersonIds.stream()
                                                .map(FieldValue::of)
                                                .collect(Collectors.toList())))))
                                    .aggregations("person_buckets", pa -> pa
                                        .terms(t -> t.field("assessment_points.a")
                                            .size(10)
                                            .order(
                                                List.of(NamedValue.of("total_points", SortOrder.Desc))))
                                        .aggregations("total_points", sum -> sum
                                            .sum(v -> v.field("assessment_points.c"))
                                        )
                                    )
                                )
                            ),
                        Void.class
                    );

                if (Objects.isNull(publicationResponse.aggregations()) ||
                    Objects.isNull(publicationResponse.aggregations().get("by_person"))) {
                    return;
                }

                var nestedAgg = publicationResponse.aggregations()
                    .get("by_person")
                    .nested();

                if (Objects.isNull(nestedAgg)) {
                    return;
                }

                var filteredAgg = nestedAgg.aggregations()
                    .get("filtered_by_person")
                    .filter();

                if (Objects.isNull(filteredAgg)) {
                    return;
                }

                var personBucketsAgg = filteredAgg.aggregations().get("person_buckets");

                List<? extends TermsBucketBase> buckets;

                if (personBucketsAgg.isLterms()) {
                    if (Objects.isNull(personBucketsAgg.lterms())) {
                        return;
                    }

                    buckets = personBucketsAgg.lterms().buckets().array();
                } else if (personBucketsAgg.isSterms()) {
                    if (Objects.isNull(personBucketsAgg.sterms())) {
                        return;
                    }

                    buckets = personBucketsAgg.sterms().buckets().array();
                } else {
                    return;
                }

                if (Objects.isNull(buckets) || buckets.isEmpty()) {
                    return;
                }

                var personPoints = buckets.stream()
                    .map(bucket -> {
                        int personId;

                        try {
                            if (bucket instanceof LongTermsBucket ltb) {
                                personId = (int) ltb.key();
                            } else if (bucket instanceof StringTermsBucket stb) {
                                personId = Integer.parseInt(stb.key().stringValue());
                            } else {
                                return null;
                            }
                        } catch (Exception e) {
                            return null;
                        }

                        double totalPoints =
                            bucket.aggregations().get("total_points").sum().value();

                        return new Pair<>(personId, totalPoints);
                    })
                    .filter(Objects::nonNull)
                    .sorted((p1, p2) -> Double.compare(p2.b, p1.b))
                    .toList();

                var topPersonIds = personPoints.stream()
                    .map(pair -> pair.a)
                    .toList();

                var personMap = new HashMap<Integer, PersonIndex>();
                topPersonIds.forEach(personId -> {
                    personIndexRepository.findByDatabaseId(personId)
                        .filter(PublicVisibility::isVisibleToCurrentUser)
                        .ifPresent(index -> personMap.put(personId, index));
                });

                var leaderboardData = personPoints.stream()
                    .map(pair -> {
                        var person = personMap.get(pair.a);
                        return Objects.nonNull(person) ? new Pair<>(person, pair.b) : null;
                    })
                    .filter(Objects::nonNull)
                    .toList();

                retVal.add(new CommissionAssessmentPointsPersonLeaderboard(commission.a,
                    MultilingualContentConverter.getMultilingualContentDTO(commission.b),
                    leaderboardData));
            } catch (IOException e) {
                log.error("Error while fetching person assessment points leaderboard. Reason: {}",
                    e.getMessage());
            }
        });

        return retVal;
    }

    @Override
    public List<Pair<PersonIndex, Long>> getTopResearchersByViewCount(Integer institutionId,
                                                                      LocalDate from,
                                                                      LocalDate to) {
        if (institutionId == null) {
            return Collections.emptyList();
        }

        var eligiblePersonIds = getEligiblePersonIds(institutionId);
        if (eligiblePersonIds.isEmpty()) {
            return Collections.emptyList();
        }

        SearchResponse<Void> response;
        try {
            response = elasticsearchClient.search(s -> s
                    .index("statistics")
                    .size(0)
                    .query(q -> q.bool(b -> b
                        .must(m -> m.term(t -> t.field("type").value("VIEW")))
                        .must(m -> m.term(t -> t.field("is_bot").value(false)))
                        .must(m -> m.terms(t -> t.field("person_id").terms(ts -> ts
                            .value(eligiblePersonIds.stream().map(FieldValue::of).toList()))))
                        .must(m -> m.range(r -> r
                            .field("timestamp")
                            .gte(JsonData.of(from))
                            .lte(JsonData.of(to))
                        ))
                    ))
                    .aggregations("by_person", a -> a.terms(t -> t
                                .field("person_id")
                                .size(10)
                                .order(List.of(NamedValue.of("view_count", SortOrder.Desc)))
                            )
                            .aggregations("view_count", sub -> sub.valueCount(v -> v.field("person_id")))
                    ),
                Void.class
            );
        } catch (IOException e) {
            log.error("Error fetching top researchers by view count: {}", e.getMessage());
            return Collections.emptyList();
        }

        var buckets = response.aggregations()
            .get("by_person")
            .lterms()
            .buckets()
            .array();

        var topPersonIds = buckets.stream()
            .map(LongTermsBucket::key)
            .map(Long::intValue)
            .collect(Collectors.toSet());

        var personMap = new HashMap<Integer, PersonIndex>();
        topPersonIds.forEach(id ->
            personIndexRepository.findByDatabaseId(id)
                .filter(PublicVisibility::isVisibleToCurrentUser)
                .ifPresent(p -> personMap.put(id, p))
        );

        return buckets.stream()
            .map(bucket -> {
                var viewCountAgg = bucket.aggregations().get("view_count").valueCount();
                long viewCount = viewCountAgg == null || Double.isNaN(viewCountAgg.value())
                    ? 0L
                    : (long) viewCountAgg.value();
                var person = personMap.get((int) bucket.key());
                return person != null ? new Pair<>(person, viewCount) : null;
            })
            .filter(Objects::nonNull)
            .sorted((a, b) -> Long.compare(b.b, a.b))
            .limit(10)
            .toList();
    }

    @Override
    public List<Pair<PersonIndex, Long>> getTopResearchersByProjectCount(Integer institutionId,
                                                                         Integer fromYear,
                                                                         Integer toYear) {
        if (Objects.isNull(institutionId)) {
            return Collections.emptyList();
        }

        var yearRange = QueryUtil.constructYearRange(fromYear, toYear);
        var eligiblePersonIds = getEligiblePersonIds(institutionId);
        var hiddenPersonIds = PublicVisibility.isAnonymousRequest() ?
            getHiddenPersonIds() : List.<Integer>of();

        var scope = Query.of(q -> q.bool(b -> {
            if (!hiddenPersonIds.isEmpty()) {
                b.mustNot(mn -> mn.terms(t -> t
                    .field("participations.person_id")
                    .terms(v -> v.value(hiddenPersonIds.stream()
                        .map(FieldValue::of)
                        .toList()))));
            }

            b.must(m -> m.exists(e -> e.field("participations.person_id")))
                .must(ProjectParticipationQueries.overlapsYears(yearRange.a, yearRange.b))
                .should(s -> s.term(t -> t
                    .field("participations.organisation_unit_hierarchy_ids")
                    .value(institutionId)));

            if (!eligiblePersonIds.isEmpty()) {
                b.should(s -> s.bool(nb -> nb
                    .mustNot(mn -> mn.exists(
                        e -> e.field("participations.organisation_unit_hierarchy_ids")))
                    .must(m -> m.terms(t -> t
                        .field("participations.person_id")
                        .terms(v -> v.value(eligiblePersonIds.stream()
                            .map(FieldValue::of)
                            .toList()))))));
            }

            return b.minimumShouldMatch("1");
        }));

        try {
            SearchResponse<Void> response = elasticsearchClient.search(s -> s
                    .index(ProjectParticipationQueries.PROJECT_INDEX)
                    .size(0)
                    .query(ProjectParticipationQueries.visibleProjects())
                    .aggregations(ProjectParticipationQueries.PARTICIPATIONS_AGGREGATION,
                        ProjectParticipationQueries.projectCountByContributor(
                            "participations.person_id", scope, null)),
                Void.class);

            return ProjectParticipationQueries.readProjectCounts(response).stream()
                .map(count -> personIndexRepository.findByDatabaseId(count.a)
                    .filter(PublicVisibility::isVisibleToCurrentUser)
                    .map(person -> new Pair<>(person, count.b))
                    .orElse(null))
                .filter(Objects::nonNull)
                .toList();
        } catch (IOException | ElasticsearchException e) {
            log.error("Error while fetching person project count leaderboard. Reason: {}",
                e.getMessage());
            return Collections.emptyList();
        }
    }

    @Override
    public List<CurrencyLeaderboard<PersonIndex>> getTopResearchersByFunding(
        Integer institutionId, Integer fromYear, Integer toYear) {
        if (Objects.isNull(institutionId)) {
            return Collections.emptyList();
        }

        var yearRange = QueryUtil.constructYearRange(fromYear, toYear);

        try {
            var anonymous = PublicVisibility.isAnonymousRequest();
            var hiddenProjectIds = anonymous ?
                FundingLeaderboardQueries.hiddenDatabaseIds(elasticsearchClient, "project") :
                List.<Integer>of();
            var hiddenPersonIds = anonymous ? getHiddenPersonIds() : List.<Integer>of();

            var scope = Query.of(q -> q.bool(b -> {
                b.must(m -> m.term(t -> t
                    .field("attributions.organisation_unit_hierarchy_ids")
                    .value(institutionId)));

                if (!hiddenPersonIds.isEmpty()) {
                    b.mustNot(mn -> mn.terms(t -> t
                        .field("attributions.person_id")
                        .terms(v -> v.value(hiddenPersonIds.stream()
                            .map(FieldValue::of)
                            .toList()))));
                }

                return b;
            }));

            SearchResponse<Void> response = elasticsearchClient.search(s -> s
                    .index(FundingLeaderboardQueries.FUNDING_INDEX)
                    .size(0)
                    .query(FundingLeaderboardQueries.fundingsStartingIn(yearRange.a, yearRange.b,
                        hiddenProjectIds))
                    .aggregations(FundingLeaderboardQueries.AMOUNTS_AGGREGATION,
                        FundingLeaderboardQueries.amountByCurrencyAndContributor("attributions",
                            "attributions.person_id", scope, null)),
                Void.class);

            return FundingLeaderboardQueries.readAmounts(response).stream()
                .map(currency -> new CurrencyLeaderboard<>(currency.a, currency.b.stream()
                    .map(total -> personIndexRepository.findByDatabaseId(total.a)
                        .filter(PublicVisibility::isVisibleToCurrentUser)
                        .map(person -> new Pair<>(person, total.b))
                        .orElse(null))
                    .filter(Objects::nonNull)
                    .toList()))
                .filter(leaderboard -> !leaderboard.leaderboardData().isEmpty())
                .toList();
        } catch (IOException | ElasticsearchException e) {
            log.error("Error while fetching person funding leaderboard. Reason: {}",
                e.getMessage());
            return Collections.emptyList();
        }
    }

    private List<Integer> getHiddenPersonIds() {
        try {
            return FundingLeaderboardQueries.hiddenDatabaseIds(elasticsearchClient, "person");
        } catch (IOException | ElasticsearchException e) {
            log.error("Error while fetching hidden person IDs. Reason: {}", e.getMessage());
            return Collections.emptyList();
        }
    }

    private List<Integer> getEligiblePersonIds(Integer institutionId) {
        SearchResponse<PersonIndex> personIdResponse;
        try {
            personIdResponse = elasticsearchClient.search(s -> s
                    .index("person")
                    .size(10000)
                    .query(PublicVisibilityQueries.restrictForAnonymous(Query.of(q -> q
                        .bool(b -> b
                            .must(m -> m.term(
                                t -> t.field("employment_institutions_id_hierarchy")
                                    .value(institutionId)))
                            .must(m -> m.range(r -> r.field("databaseId").gt(JsonData.of(0))))
                        )
                    )))
                    .source(sc -> sc.filter(f -> f.includes("databaseId"))),
                PersonIndex.class
            );

            return personIdResponse.hits().hits().stream()
                .map(Hit::source)
                .filter(Objects::nonNull)
                .map(PersonIndex::getDatabaseId)
                .filter(id -> id > 0)
                .toList();
        } catch (IOException e) {
            log.error("Error while fetching eligible person IDs for institution ({}). Reason: {}",
                institutionId, e.getMessage());
            return Collections.emptyList();
        }
    }
}
