package rs.teslaris.reporting.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch._types.aggregations.Aggregate;
import co.elastic.clients.elasticsearch._types.aggregations.Buckets;
import co.elastic.clients.elasticsearch._types.aggregations.LongTermsAggregate;
import co.elastic.clients.elasticsearch._types.aggregations.LongTermsBucket;
import co.elastic.clients.elasticsearch._types.aggregations.SumAggregate;
import co.elastic.clients.elasticsearch.core.SearchResponse;
import co.elastic.clients.elasticsearch.core.search.Hit;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.IOException;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageImpl;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import rs.teslaris.core.indexmodel.OrganisationUnitIndex;
import rs.teslaris.core.indexrepository.OrganisationUnitIndexRepository;
import rs.teslaris.core.model.commontypes.MultiLingualContent;
import rs.teslaris.core.util.functional.Pair;
import rs.teslaris.reporting.service.impl.leaderboards.OrganisationUnitLeaderboardServiceImpl;
import rs.teslaris.reporting.utility.QueryUtil;

@SpringBootTest
public class OrganisationUnitLeaderboardServiceTest {

    @Mock
    private ElasticsearchClient elasticsearchClient;

    @Mock
    private OrganisationUnitIndexRepository organisationUnitIndexRepository;

    @InjectMocks
    private OrganisationUnitLeaderboardServiceImpl organisationUnitLeaderboardService;

    private static void loggedInUser() {
        SecurityContextHolder.getContext().setAuthentication(
            new UsernamePasswordAuthenticationToken("researcher", null, List.of()));
    }

    private static void anonymousRequest() {
        RequestContextHolder.setRequestAttributes(
            new ServletRequestAttributes(new MockHttpServletRequest()));
    }

    @SuppressWarnings("unchecked")
    private static SearchResponse<Void> emptyCitationResponse() {
        var emptyTerms = new LongTermsAggregate.Builder()
            .buckets(new Buckets.Builder<LongTermsBucket>().array(List.of()).build())
            .build();
        SearchResponse<Void> response = mock(SearchResponse.class);
        when(response.aggregations()).thenReturn(
            Map.of("by_org_unit", Aggregate.of(a -> a.lterms(emptyTerms))));
        return response;
    }

    @SuppressWarnings("unchecked")
    private static SearchResponse<ObjectNode> hiddenIds(Integer... ids) {
        SearchResponse<ObjectNode> response = mock(SearchResponse.class, RETURNS_DEEP_STUBS);
        List<Hit<ObjectNode>> hits = Arrays.stream(ids).map(id -> {
            var source = new ObjectMapper().createObjectNode();
            source.put("databaseId", id);
            Hit<ObjectNode> hit = mock(Hit.class);
            when(hit.source()).thenReturn(source);
            return hit;
        }).toList();
        when(response.hits().hits()).thenReturn(hits);
        return response;
    }

    @Test
    @SuppressWarnings("unchecked")
    void shouldReturnTopSubUnitsByPublicationCount() throws IOException {
        try (var queryUtilMock = mockStatic(QueryUtil.class)) {
            // Given
            var institutionId = 123;
            var fromYear = 2020;
            var toYear = 2023;

            queryUtilMock.when(() -> QueryUtil.constructYearRange(fromYear, toYear))
                .thenReturn(new Pair<>(fromYear, toYear));
            queryUtilMock.when(
                    () -> QueryUtil.getOrganisationUnitAssociationSearchFields(institutionId))
                .thenReturn(List.of("organisation_unit_ids"));

            var eligibleOUIds = List.of(1, 2, 3);
            var ouResponse = mock(SearchResponse.class, RETURNS_DEEP_STUBS);
            var hit = mock(Hit.class);
            var ouIndex = new OrganisationUnitIndex();
            ouIndex.setDatabaseId(1);
            when(hit.source()).thenReturn(ouIndex);
            when(ouResponse.hits().hits()).thenReturn(List.of(hit));
            when(elasticsearchClient.search(any(Function.class), eq(OrganisationUnitIndex.class)))
                .thenReturn(ouResponse);

            var bucket1 = mock(LongTermsBucket.class);
            when(bucket1.key()).thenReturn(1L);
            when(bucket1.docCount()).thenReturn(10L);
            var bucket2 = mock(LongTermsBucket.class);
            when(bucket2.key()).thenReturn(2L);
            when(bucket2.docCount()).thenReturn(5L);

            var termsAgg = mock(Aggregate.class, RETURNS_DEEP_STUBS);
            when(termsAgg.lterms().buckets().array()).thenReturn(List.of(bucket1, bucket2));

            var mockResponse = mock(SearchResponse.class);
            when(mockResponse.aggregations()).thenReturn(Map.of("by_org_unit", termsAgg));

            when(elasticsearchClient.search(any(Function.class), eq(Void.class)))
                .thenReturn(mockResponse);

            var ou1 = new OrganisationUnitIndex();
            ou1.setDatabaseId(1);
            var ou2 = new OrganisationUnitIndex();
            ou2.setDatabaseId(2);
            when(organisationUnitIndexRepository.findByDatabaseIdIn(any(), any()))
                .thenReturn(new PageImpl<>(List.of(ou1, ou2)));

            // When
            var result = organisationUnitLeaderboardService.getTopSubUnitsByPublicationCount(
                institutionId, fromYear, toYear);

            // Then
            assertEquals(2, result.size());
            assertEquals(10L, result.get(0).b);
            assertEquals(5L, result.get(1).b);
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    void shouldReturnSubUnitsWithMostCitations() throws IOException {
        try (var queryUtilMock = mockStatic(QueryUtil.class)) {
            // Given
            var institutionId = 123;
            var fromYear = 2020;
            var toYear = 2021;

            queryUtilMock.when(() -> QueryUtil.constructYearRange(fromYear, toYear))
                .thenReturn(new Pair<>(fromYear, toYear));

            var ouResponse = mock(SearchResponse.class, RETURNS_DEEP_STUBS);
            var hit = mock(Hit.class);
            var ouIndex = new OrganisationUnitIndex();
            ouIndex.setDatabaseId(1);
            when(hit.source()).thenReturn(ouIndex);
            when(ouResponse.hits().hits()).thenReturn(List.of(hit));
            when(elasticsearchClient.search(any(Function.class), eq(OrganisationUnitIndex.class)))
                .thenReturn(ouResponse);

            var bucket1 = mock(LongTermsBucket.class);
            when(bucket1.key()).thenReturn(1L);
            var sum2020a = mock(SumAggregate.class);
            when(sum2020a.value()).thenReturn(40.0);
            var sum2021a = mock(SumAggregate.class);
            when(sum2021a.value()).thenReturn(60.0);
            when(bucket1.aggregations()).thenReturn(Map.of(
                "year_2020", mock(Aggregate.class, RETURNS_DEEP_STUBS),
                "year_2021", mock(Aggregate.class, RETURNS_DEEP_STUBS)
            ));
            when(bucket1.aggregations().get("year_2020").sum()).thenReturn(sum2020a);
            when(bucket1.aggregations().get("year_2021").sum()).thenReturn(sum2021a);

            var bucket2 = mock(LongTermsBucket.class);
            when(bucket2.key()).thenReturn(2L);
            var sum2020b = mock(SumAggregate.class);
            when(sum2020b.value()).thenReturn(30.0);
            var sum2021b = mock(SumAggregate.class);
            when(sum2021b.value()).thenReturn(20.0);
            when(bucket2.aggregations()).thenReturn(Map.of(
                "year_2020", mock(Aggregate.class, RETURNS_DEEP_STUBS),
                "year_2021", mock(Aggregate.class, RETURNS_DEEP_STUBS)
            ));
            when(bucket2.aggregations().get("year_2020").sum()).thenReturn(sum2020b);
            when(bucket2.aggregations().get("year_2021").sum()).thenReturn(sum2021b);

            var termsAgg = mock(Aggregate.class, RETURNS_DEEP_STUBS);
            when(termsAgg.lterms().buckets().array()).thenReturn(List.of(bucket1, bucket2));

            var mockResponse = mock(SearchResponse.class);
            when(mockResponse.aggregations()).thenReturn(Map.of("by_org_unit", termsAgg));
            when(elasticsearchClient.search(any(Function.class), eq(Void.class)))
                .thenReturn(mockResponse);

            var ou1 = new OrganisationUnitIndex();
            ou1.setDatabaseId(1);
            var ou2 = new OrganisationUnitIndex();
            ou2.setDatabaseId(2);
            when(organisationUnitIndexRepository.findByDatabaseIdIn(any(), any()))
                .thenReturn(new PageImpl<>(List.of(ou1, ou2)));

            // When
            var result = organisationUnitLeaderboardService.getSubUnitsWithMostCitations(
                institutionId, fromYear, toYear);

            // Then
            assertEquals(2, result.size());
            assertEquals(100L, result.get(0).b); // 40 + 60
            assertEquals(50L, result.get(1).b);  // 30 + 20
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    void shouldReturnSubUnitsWithMostAssessmentPoints() throws IOException {
        try (var queryUtilMock = mockStatic(QueryUtil.class)) {
            // Given
            var institutionId = 123;
            var fromYear = 2020;
            var toYear = 2023;

            queryUtilMock.when(() -> QueryUtil.constructYearRange(fromYear, toYear))
                .thenReturn(new Pair<>(fromYear, toYear));
            queryUtilMock.when(
                    () -> QueryUtil.getOrganisationUnitAssociationSearchFields(institutionId))
                .thenReturn(List.of("organisation_unit_ids"));
            queryUtilMock.when(() -> QueryUtil.fetchCommissionsForOrganisationUnit(institutionId))
                .thenReturn(Set.of(new Pair<>(5, new HashSet<MultiLingualContent>())));

            var ouResponse = mock(SearchResponse.class, RETURNS_DEEP_STUBS);
            var hit = mock(Hit.class);
            var ouIndex = new OrganisationUnitIndex();
            ouIndex.setDatabaseId(1);
            when(hit.source()).thenReturn(ouIndex);
            when(ouResponse.hits().hits()).thenReturn(List.of(hit));
            when(elasticsearchClient.search(any(Function.class), eq(OrganisationUnitIndex.class)))
                .thenReturn(ouResponse);

            var bucket1 = mock(LongTermsBucket.class);
            when(bucket1.key()).thenReturn(1L);
            var sumAgg1 = mock(SumAggregate.class);
            when(sumAgg1.value()).thenReturn(150.5);
            var agg1 = mock(Aggregate.class);
            when(agg1.sum()).thenReturn(sumAgg1);
            when(bucket1.aggregations()).thenReturn(Map.of("total_points", agg1));

            var termsAgg = mock(Aggregate.class, RETURNS_DEEP_STUBS);
            when(termsAgg.lterms().buckets().array()).thenReturn(List.of(bucket1));

            var mockResponse = mock(SearchResponse.class);
            when(mockResponse.aggregations()).thenReturn(Map.of("by_org_unit", termsAgg));

            when(elasticsearchClient.search(any(Function.class), eq(Void.class)))
                .thenReturn(mockResponse);

            var ou1 = new OrganisationUnitIndex();
            ou1.setDatabaseId(1);
            when(organisationUnitIndexRepository.findByDatabaseIdIn(any(), any()))
                .thenReturn(new PageImpl<>(List.of(ou1)));

            // When
            var result = organisationUnitLeaderboardService.getSubUnitsWithMostAssessmentPoints(
                institutionId, fromYear, toYear);

            // Then
            assertEquals(1, result.size());
            assertEquals(5, result.get(0).commissionId());
            assertEquals(1, result.get(0).leaderboardData().size());
            assertEquals(150.5, result.get(0).leaderboardData().get(0).b);
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    void shouldReturnEmptyListWhenNoEligibleOUs() throws IOException {
        try (var queryUtilMock = mockStatic(QueryUtil.class)) {
            // Given
            var institutionId = 123;
            var fromYear = 2020;
            var toYear = 2023;

            queryUtilMock.when(() -> QueryUtil.constructYearRange(fromYear, toYear))
                .thenReturn(new Pair<>(fromYear, toYear));
            queryUtilMock.when(
                    () -> QueryUtil.getOrganisationUnitAssociationSearchFields(institutionId))
                .thenReturn(List.of("organisation_unit_ids"));

            var emptyResponse = mock(SearchResponse.class, RETURNS_DEEP_STUBS);
            when(emptyResponse.hits().hits()).thenReturn(List.of());
            when(elasticsearchClient.search(any(Function.class), eq(OrganisationUnitIndex.class)))
                .thenReturn(emptyResponse);

            // When
            var result = organisationUnitLeaderboardService.getTopSubUnitsByPublicationCount(
                institutionId, fromYear, toYear);

            // Then
            assertTrue(result.isEmpty());
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    void shouldReturnEmptyListWhenIOException() throws IOException {
        try (var queryUtilMock = mockStatic(QueryUtil.class)) {
            // Given
            var institutionId = 123;
            var fromYear = 2020;
            var toYear = 2023;

            queryUtilMock.when(() -> QueryUtil.constructYearRange(fromYear, toYear))
                .thenReturn(new Pair<>(fromYear, toYear));
            queryUtilMock.when(
                    () -> QueryUtil.getOrganisationUnitAssociationSearchFields(institutionId))
                .thenReturn(List.of("organisation_unit_ids"));

            when(elasticsearchClient.search(any(Function.class), any()))
                .thenThrow(new IOException("Connection failed"));

            // When
            var result = organisationUnitLeaderboardService.getTopSubUnitsByPublicationCount(
                institutionId, fromYear, toYear);

            // Then
            assertTrue(result.isEmpty());
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    void shouldHandleEmptyAggregationResults() throws IOException {
        try (var queryUtilMock = mockStatic(QueryUtil.class)) {
            // Given
            var institutionId = 123;
            var fromYear = 2020;
            var toYear = 2023;

            queryUtilMock.when(() -> QueryUtil.constructYearRange(fromYear, toYear))
                .thenReturn(new Pair<>(fromYear, toYear));
            queryUtilMock.when(
                    () -> QueryUtil.getOrganisationUnitAssociationSearchFields(institutionId))
                .thenReturn(List.of("organisation_unit_ids"));

            var ouResponse = mock(SearchResponse.class, RETURNS_DEEP_STUBS);
            var hit = mock(Hit.class);
            var ouIndex = new OrganisationUnitIndex();
            ouIndex.setDatabaseId(1);
            when(hit.source()).thenReturn(ouIndex);
            when(ouResponse.hits().hits()).thenReturn(List.of(hit));
            when(elasticsearchClient.search(any(Function.class), eq(OrganisationUnitIndex.class)))
                .thenReturn(ouResponse);

            var termsAgg = mock(Aggregate.class, RETURNS_DEEP_STUBS);
            when(termsAgg.lterms().buckets().array()).thenReturn(List.of());

            var mockResponse = mock(SearchResponse.class);
            when(mockResponse.aggregations()).thenReturn(Map.of("by_org_unit", termsAgg));

            when(elasticsearchClient.search(any(Function.class), eq(Void.class)))
                .thenReturn(mockResponse);

            // When
            var result = organisationUnitLeaderboardService.getTopSubUnitsByPublicationCount(
                institutionId, fromYear, toYear);

            // Then
            assertTrue(result.isEmpty());
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    void shouldReturnTopSubUnitsByProjectCount() throws IOException {
        // Given
        var eligibleResponse = mock(SearchResponse.class, RETURNS_DEEP_STUBS);
        var firstHit = mock(Hit.class);
        var firstEligible = new OrganisationUnitIndex();
        firstEligible.setDatabaseId(1);
        when(firstHit.source()).thenReturn(firstEligible);
        var secondHit = mock(Hit.class);
        var secondEligible = new OrganisationUnitIndex();
        secondEligible.setDatabaseId(2);
        when(secondHit.source()).thenReturn(secondEligible);
        when(eligibleResponse.hits().hits()).thenReturn(List.of(firstHit, secondHit));
        when(elasticsearchClient.search(any(Function.class), eq(OrganisationUnitIndex.class)))
            .thenReturn(eligibleResponse);

        var counts = new LinkedHashMap<Integer, Long>();
        counts.put(2, 6L);
        counts.put(1, 3L);
        var projectResponse = ProjectCountAggregationMocks.response(counts);
        when(elasticsearchClient.search(any(Function.class), eq(Void.class)))
            .thenReturn(projectResponse);

        var first = new OrganisationUnitIndex();
        first.setDatabaseId(1);
        var second = new OrganisationUnitIndex();
        second.setDatabaseId(2);
        when(organisationUnitIndexRepository.findByDatabaseIdIn(any(), any()))
            .thenReturn(new PageImpl<>(List.of(first, second)));

        // When
        var result =
            organisationUnitLeaderboardService.getTopSubUnitsByProjectCount(10, 2022, 2024);

        // Then
        assertEquals(2, result.size());
        assertEquals(second, result.get(0).a);
        assertEquals(6L, result.get(0).b);
        assertEquals(first, result.get(1).a);
        assertEquals(3L, result.get(1).b);
    }

    @Test
    @SuppressWarnings("unchecked")
    void shouldReturnNoProjectLeaderboardWithoutSubUnits() throws IOException {
        // Given
        var eligibleResponse = mock(SearchResponse.class, RETURNS_DEEP_STUBS);
        when(eligibleResponse.hits().hits()).thenReturn(List.of());
        when(elasticsearchClient.search(any(Function.class), eq(OrganisationUnitIndex.class)))
            .thenReturn(eligibleResponse);

        // When
        var result =
            organisationUnitLeaderboardService.getTopSubUnitsByProjectCount(10, 2022, 2024);

        // Then
        assertTrue(result.isEmpty());
        verify(elasticsearchClient, never()).search(any(Function.class), eq(Void.class));
    }

    @AfterEach
    void resetRequest() {
        RequestContextHolder.resetRequestAttributes();
        SecurityContextHolder.clearContext();
    }

    @SuppressWarnings("unchecked")
    private SearchResponse<OrganisationUnitIndex> givenSubUnit(Integer subUnitId)
        throws IOException {
        var eligibleResponse = mock(SearchResponse.class, RETURNS_DEEP_STUBS);
        var hit = mock(Hit.class);
        var subUnit = new OrganisationUnitIndex();
        subUnit.setDatabaseId(subUnitId);
        when(hit.source()).thenReturn(subUnit);
        when(eligibleResponse.hits().hits()).thenReturn(List.of(hit));
        when(elasticsearchClient.search(any(Function.class), eq(OrganisationUnitIndex.class)))
            .thenReturn(eligibleResponse);
        return eligibleResponse;
    }

    @Test
    @SuppressWarnings("unchecked")
    void shouldLimitSubUnitsAndCitingPersonsToVisibleOnesForAnonymousUser()
        throws IOException {
        // Given
        anonymousRequest();
        givenSubUnit(1);
        var citations = emptyCitationResponse();
        when(elasticsearchClient.search(any(Function.class), eq(Void.class)))
            .thenReturn(citations);

        // When
        organisationUnitLeaderboardService.getSubUnitsWithMostCitations(10, 2022, 2024);

        // Then
        assertTrue(SearchRequestCapture.requests(elasticsearchClient, OrganisationUnitIndex.class)
            .getFirst().contains("is_publicly_visible"));
        assertTrue(SearchRequestCapture.requests(elasticsearchClient, Void.class).getFirst()
            .contains("is_publicly_visible"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void shouldNotRestrictSubUnitsForLoggedInUser() throws IOException {
        // Given
        loggedInUser();
        givenSubUnit(1);
        var citations = emptyCitationResponse();
        when(elasticsearchClient.search(any(Function.class), eq(Void.class)))
            .thenReturn(citations);

        // When
        organisationUnitLeaderboardService.getSubUnitsWithMostCitations(10, 2022, 2024);

        // Then
        assertFalse(SearchRequestCapture.requests(elasticsearchClient, OrganisationUnitIndex.class)
            .getFirst().contains("is_publicly_visible"));
        assertFalse(SearchRequestCapture.requests(elasticsearchClient, Void.class).getFirst()
            .contains("is_publicly_visible"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void shouldReturnTopSubUnitsByFundingForEachCurrency() throws IOException {
        // Given
        loggedInUser();
        givenSubUnit(1);
        var euro = new LinkedHashMap<Integer, Double>();
        euro.put(1, 150000.0);
        var totals = new LinkedHashMap<String, LinkedHashMap<Integer, Double>>();
        totals.put("EUR", euro);
        var fundingResponse = FundingAmountAggregationMocks.response(totals);
        when(elasticsearchClient.search(any(Function.class), eq(Void.class)))
            .thenReturn(fundingResponse);

        var subUnit = new OrganisationUnitIndex();
        subUnit.setDatabaseId(1);
        when(organisationUnitIndexRepository.findByDatabaseIdIn(any(), any()))
            .thenReturn(new PageImpl<>(List.of(subUnit)));

        // When
        var result = organisationUnitLeaderboardService.getTopSubUnitsByFunding(10, 2022, 2024);

        // Then
        assertEquals(1, result.size());
        assertEquals("EUR", result.getFirst().currencyCode());
        assertEquals(subUnit, result.getFirst().leaderboardData().getFirst().a);
        assertEquals(150000.0, result.getFirst().leaderboardData().getFirst().b);
        assertTrue(SearchRequestCapture.requests(elasticsearchClient, Void.class).getFirst()
            .contains("parts.organisation_unit_hierarchy_ids"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void shouldExcludeHiddenProjectsFromSubUnitFundingForAnonymousUser() throws IOException {
        // Given
        anonymousRequest();
        givenSubUnit(1);
        var hiddenProjects = hiddenIds(7);
        when(elasticsearchClient.search(any(Function.class), eq(ObjectNode.class)))
            .thenReturn(hiddenProjects);
        var fundingResponse = FundingAmountAggregationMocks.response(new LinkedHashMap<>());
        when(elasticsearchClient.search(any(Function.class), eq(Void.class)))
            .thenReturn(fundingResponse);

        // When
        organisationUnitLeaderboardService.getTopSubUnitsByFunding(10, 2022, 2024);

        // Then
        var fundingRequest =
            SearchRequestCapture.requests(elasticsearchClient, Void.class).getFirst();
        assertTrue(fundingRequest.contains("project_id"));
        assertTrue(fundingRequest.contains("is_publicly_visible"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void shouldReturnNoFundingLeaderboardWithoutSubUnits() throws IOException {
        // Given
        var eligibleResponse = mock(SearchResponse.class, RETURNS_DEEP_STUBS);
        when(eligibleResponse.hits().hits()).thenReturn(List.of());
        when(elasticsearchClient.search(any(Function.class), eq(OrganisationUnitIndex.class)))
            .thenReturn(eligibleResponse);

        // When
        var result = organisationUnitLeaderboardService.getTopSubUnitsByFunding(10, 2022, 2024);

        // Then
        assertTrue(result.isEmpty());
        verify(elasticsearchClient, never()).search(any(Function.class), eq(Void.class));
    }
}
