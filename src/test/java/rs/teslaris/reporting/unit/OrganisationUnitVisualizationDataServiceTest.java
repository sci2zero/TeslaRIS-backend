package rs.teslaris.reporting.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch._types.FieldValue;
import co.elastic.clients.elasticsearch._types.aggregations.Aggregate;
import co.elastic.clients.elasticsearch._types.aggregations.Buckets;
import co.elastic.clients.elasticsearch._types.aggregations.DateHistogramBucket;
import co.elastic.clients.elasticsearch._types.aggregations.FiltersBucket;
import co.elastic.clients.elasticsearch._types.aggregations.LongTermsBucket;
import co.elastic.clients.elasticsearch._types.aggregations.MaxAggregate;
import co.elastic.clients.elasticsearch._types.aggregations.MinAggregate;
import co.elastic.clients.elasticsearch._types.aggregations.StringTermsBucket;
import co.elastic.clients.elasticsearch._types.aggregations.SumAggregate;
import co.elastic.clients.elasticsearch.core.SearchRequest;
import co.elastic.clients.elasticsearch.core.SearchResponse;
import co.elastic.clients.util.ObjectBuilder;
import java.io.IOException;
import java.time.LocalDate;
import java.time.Year;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import rs.teslaris.core.dto.funding.FundingDrillDownRowDTO;
import rs.teslaris.core.dto.funding.FundingPartAttributionDTO;
import rs.teslaris.core.dto.institution.OrganisationUnitAssociationConfigurationDTO;
import rs.teslaris.core.dto.project.ProjectParticipationPeriodDTO;
import rs.teslaris.core.model.commontypes.LanguageTag;
import rs.teslaris.core.model.commontypes.MultiLingualContent;
import rs.teslaris.core.service.interfaces.funding.FundingAttributionLookup;
import rs.teslaris.core.service.interfaces.institution.OrganisationUnitService;
import rs.teslaris.core.service.interfaces.project.ProjectActivityLookup;
import rs.teslaris.core.util.functional.Pair;
import rs.teslaris.reporting.service.impl.visualizations.OrganisationUnitVisualizationDataServiceImpl;
import rs.teslaris.reporting.utility.QueryUtil;

@SpringBootTest
class OrganisationUnitVisualizationDataServiceTest {

    @Mock
    private ElasticsearchClient elasticsearchClient;

    @Mock
    private OrganisationUnitService organisationUnitService;

    @Mock
    private ProjectActivityLookup projectActivityLookup;

    @Mock
    private FundingAttributionLookup fundingAttributionLookup;

    @InjectMocks
    private OrganisationUnitVisualizationDataServiceImpl service;


    private static Aggregate byYearAggregate(Map<Integer, Aggregate> aggregationsByYear,
                                             String subAggregationName) {
        var buckets = aggregationsByYear.entrySet().stream()
            .map(entry -> {
                var bucket = mock(LongTermsBucket.class);
                when(bucket.key()).thenReturn(entry.getKey().longValue());
                when(bucket.aggregations()).thenReturn(
                    Map.of(subAggregationName, entry.getValue()));
                return bucket;
            })
            .toList();

        var aggregate = mock(Aggregate.class, RETURNS_DEEP_STUBS);
        when(aggregate.lterms().buckets().array()).thenReturn(buckets);

        return aggregate;
    }

    private static void loggedInUser() {
        SecurityContextHolder.getContext().setAuthentication(
            new UsernamePasswordAuthenticationToken("researcher", null, List.of()));
    }

    @Test
    @SuppressWarnings("unchecked")
    void shouldReturnPublicationCountsForOrganisationUnit() throws IOException {
        // Given
        var organisationUnitId = 123;
        var startYear = 2020;
        var endYear = 2022;

        // Mock year range response
        var mockMinAgg = mock(MinAggregate.class);
        when(mockMinAgg.value()).thenReturn(2020.0);
        var mockMaxAgg = mock(MaxAggregate.class);
        when(mockMaxAgg.value()).thenReturn(2022.0);

        var mockAggregations = mock(HashMap.class);
        when(mockAggregations.get("earliestYear")).thenReturn(mockMinAgg);
        when(mockAggregations.get("latestYear")).thenReturn(mockMaxAgg);

        var mockRangeResponse = mock(SearchResponse.class);
        when(mockRangeResponse.aggregations()).thenReturn(mockAggregations);

        // Mock yearly count responses
        var mockBucket = mock(StringTermsBucket.class);
        when(mockBucket.key()).thenReturn(FieldValue.of("ARTICLE"));
        when(mockBucket.docCount()).thenReturn(5L);

        var mockAgg = mock(Aggregate.class, RETURNS_DEEP_STUBS);
        when(mockAgg.sterms().buckets().array()).thenReturn(List.of(mockBucket));
        var byYearAgg =
            byYearAggregate(Map.of(2020, mockAgg, 2021, mockAgg, 2022, mockAgg), "by_type");
        when(mockAggregations.get("by_year")).thenReturn(byYearAgg);

        when(elasticsearchClient.search(
            (Function<SearchRequest.Builder, ObjectBuilder<SearchRequest>>) any(), eq(Void.class)))
            .thenReturn(mockRangeResponse);

        // When
        var result =
            service.getPublicationCountsForOrganisationUnit(organisationUnitId, startYear, endYear);

        // Then
        assertEquals(3, result.size());
        assertEquals(2020, result.getFirst().year());
        assertEquals(1, result.getFirst().countsByCategory().size());
        assertEquals(5L, result.getFirst().countsByCategory().get("ARTICLE"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void shouldReturnEmptyListWhenNoYearRangeForPublicationCounts() throws IOException {
        // Given
        var organisationUnitId = 123;
        Integer startYear = null;
        Integer endYear = null;

        // Mock empty year range response
        var mockMinAgg = mock(Aggregate.class, RETURNS_DEEP_STUBS);
        when(mockMinAgg.min().value()).thenReturn(Double.NaN);
        var mockMaxAgg = mock(Aggregate.class, RETURNS_DEEP_STUBS);
        when(mockMaxAgg.max().value()).thenReturn(Double.NaN);
        var mockAgg = mock(Aggregate.class, RETURNS_DEEP_STUBS);

        var mockAggregations = mock(HashMap.class);
        when(mockAggregations.get("earliestYear")).thenReturn(mockMinAgg);
        when(mockAggregations.get("latestYear")).thenReturn(mockMaxAgg);
        when(mockAggregations.get("by_type")).thenReturn(mockAgg);

        var mockResponse = mock(SearchResponse.class);
        when(mockResponse.aggregations()).thenReturn(mockAggregations);

        when(elasticsearchClient.search(
            (Function<SearchRequest.Builder, ObjectBuilder<SearchRequest>>) any(),
            eq(Void.class))).thenReturn(mockResponse);

        // When
        var result =
            service.getPublicationCountsForOrganisationUnit(organisationUnitId, startYear, endYear);

        // Then
        assertTrue(result.isEmpty());
    }

    @Test
    @SuppressWarnings("unchecked")
    void shouldReturnMCategoriesForOrganisationUnitPublications() throws IOException {
        try (MockedStatic<QueryUtil> queryUtilMock = mockStatic(QueryUtil.class)) {
            // Given
            var organisationUnitId = 123;
            var startYear = 2020;
            var endYear = 2022;

            queryUtilMock.when(
                    () -> QueryUtil.fetchCommissionsForOrganisationUnit(organisationUnitId))
                .thenReturn(Set.of(new Pair<>(
                    1, Set.of(new MultiLingualContent(new LanguageTag(), "Commission 1", 1)))
                ));

            var mockBucket = mock(StringTermsBucket.class);
            when(mockBucket.key()).thenReturn(FieldValue.of("M21"));
            when(mockBucket.docCount()).thenReturn(3L);

            var mockTermsAgg = mock(Aggregate.class, RETURNS_DEEP_STUBS);
            when(mockTermsAgg.sterms().buckets()).thenReturn(mock(Buckets.class));
            when(mockTermsAgg.sterms().buckets().array()).thenReturn(List.of(mockBucket));

            var mockAggregations = mock(HashMap.class);
            when(mockAggregations.get("by_m_category")).thenReturn(mockTermsAgg);

            var mockResponse = mock(SearchResponse.class);
            when(mockResponse.aggregations()).thenReturn(mockAggregations);

            when(elasticsearchClient.search(
                (Function<SearchRequest.Builder, ObjectBuilder<SearchRequest>>) any(),
                eq(Void.class))).thenReturn(
                mockResponse);

            // When
            var result =
                service.getOrganisationUnitPublicationsByMCategories(organisationUnitId, startYear,
                    endYear);

            // Then
            assertEquals(1, result.size());
            var mCategoryCounts = result.getFirst();
            assertEquals(1, mCategoryCounts.countsByCategory().size());
            assertEquals(3L, mCategoryCounts.countsByCategory().get("M21"));
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    void shouldReturnEmptyListWhenIOExceptionInMCategories() throws IOException {
        // Given
        var organisationUnitId = 123;
        var startYear = 2020;
        var endYear = 2022;

        when(elasticsearchClient.search(
            (Function<SearchRequest.Builder, ObjectBuilder<SearchRequest>>) any(),
            eq(Void.class))).thenThrow(
            new IOException());

        // When
        var result =
            service.getOrganisationUnitPublicationsByMCategories(organisationUnitId, startYear,
                endYear);

        // Then
        assertTrue(result.isEmpty());
    }

    @Test
    @SuppressWarnings("unchecked")
    void shouldReturnMCategoryCountsForOrganisationUnit() throws IOException {
        try (MockedStatic<QueryUtil> queryUtilMock = mockStatic(QueryUtil.class)) {
            // Given
            var organisationUnitId = 123;
            var startYear = 2020;
            var endYear = 2022;

            var mockMinAgg = mock(MinAggregate.class);
            when(mockMinAgg.value()).thenReturn(2020.0);
            var mockMaxAgg = mock(MaxAggregate.class);
            when(mockMaxAgg.value()).thenReturn(2022.0);

            var mockRangeAggregations = mock(HashMap.class);
            when(mockRangeAggregations.get("earliestYear")).thenReturn(mockMinAgg);
            when(mockRangeAggregations.get("latestYear")).thenReturn(mockMaxAgg);

            var mockRangeResponse = mock(SearchResponse.class);
            when(mockRangeResponse.aggregations()).thenReturn(mockRangeAggregations);

            queryUtilMock.when(
                    () -> QueryUtil.fetchCommissionsForOrganisationUnit(organisationUnitId))
                .thenReturn(Set.of(new Pair<>(
                    1, Set.of(new MultiLingualContent(new LanguageTag(), "Commission 1", 1)))
                ));

            var mockBucket = mock(StringTermsBucket.class);
            when(mockBucket.key()).thenReturn(FieldValue.of("M11"));
            when(mockBucket.docCount()).thenReturn(2L);

            var mockTermsAgg = mock(Aggregate.class, RETURNS_DEEP_STUBS);
            when(mockTermsAgg.sterms().buckets().array()).thenReturn(List.of(mockBucket));

            var byYearAgg = byYearAggregate(
                Map.of(2020, mockTermsAgg, 2021, mockTermsAgg, 2022, mockTermsAgg),
                "by_m_category");

            var commissionBucket = mock(FiltersBucket.class);
            when(commissionBucket.aggregations()).thenReturn(Map.of("by_year", byYearAgg));

            var mockCommissionAgg = mock(Aggregate.class, RETURNS_DEEP_STUBS);
            var commissionBuckets = Map.of("commission_1", commissionBucket);
            when(mockCommissionAgg.filters().buckets().keyed()).thenReturn(commissionBuckets);
            when(mockRangeAggregations.get("by_commission")).thenReturn(mockCommissionAgg);

            when(elasticsearchClient.search(
                (Function<SearchRequest.Builder, ObjectBuilder<SearchRequest>>) any(),
                eq(Void.class)))
                .thenReturn(mockRangeResponse);

            // When
            var result =
                service.getMCategoryCountsForOrganisationUnit(organisationUnitId, startYear,
                    endYear);

            // Then
            assertEquals(1, result.size());
            var commissionCounts = result.getFirst();
            assertEquals(3, commissionCounts.yearlyCounts().size());
            assertEquals(2020, commissionCounts.yearlyCounts().getFirst().year());
            assertEquals(1, commissionCounts.yearlyCounts().getFirst().countsByCategory().size());
            assertEquals(2L,
                commissionCounts.yearlyCounts().getFirst().countsByCategory().get("M11"));
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    void shouldReturnCountryStatisticsForOrganisationUnit() throws IOException {
        try (MockedStatic<QueryUtil> queryUtilMock = mockStatic(QueryUtil.class)) {
            // Given
            var organisationUnitId = 123;
            var from = LocalDate.of(2023, 1, 1);
            var to = LocalDate.of(2023, 12, 31);

            queryUtilMock.when(
                    () -> QueryUtil.getOrganisationUnitAssociationSearchFields(organisationUnitId))
                .thenReturn(List.of("organisation_unit_ids", "organisation_unit_ids_active"));

            queryUtilMock.when(() -> QueryUtil.getAllMergedOrganisationUnitIds(organisationUnitId))
                .thenReturn(List.of(123, 456, 789));

            var mockCountryBucket = mock(StringTermsBucket.class);
            when(mockCountryBucket.key()).thenReturn(FieldValue.of("US"));
            when(mockCountryBucket.docCount()).thenReturn(10L);

            var mockNameBucket = mock(StringTermsBucket.class);
            when(mockNameBucket.key()).thenReturn(FieldValue.of("United States"));

            var mockNameAgg = mock(Aggregate.class, RETURNS_DEEP_STUBS);
            when(mockNameAgg.sterms().buckets().array()).thenReturn(List.of(mockNameBucket));

            var mockSubAggregations = mock(HashMap.class);
            when(mockSubAggregations.get("country_name")).thenReturn(mockNameAgg);

            when(mockCountryBucket.aggregations()).thenReturn(mockSubAggregations);

            var mockTermsAgg = mock(Aggregate.class, RETURNS_DEEP_STUBS);
            when(mockTermsAgg.sterms().buckets().array()).thenReturn(List.of(mockCountryBucket));

            var mockAggregations = mock(HashMap.class);
            when(mockAggregations.get("by_country")).thenReturn(mockTermsAgg);

            var mockResponse = mock(SearchResponse.class);
            when(mockResponse.aggregations()).thenReturn(mockAggregations);

            when(elasticsearchClient.search(
                (Function<SearchRequest.Builder, ObjectBuilder<SearchRequest>>) any(),
                eq(Void.class))).thenReturn(
                mockResponse);

            // When
            var result =
                service.getByCountryStatisticsForOrganisationUnit(organisationUnitId, from, to);

            // Then
            assertEquals(1, result.size());
            var stats = result.getFirst();
            assertEquals("US", stats.countryCode());
            assertEquals("United States", stats.countryName());
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    void shouldReturnEmptyListWhenIOExceptionInCountryStatistics() throws IOException {
        try (MockedStatic<QueryUtil> queryUtilMock = mockStatic(QueryUtil.class)) {
            // Given
            var organisationUnitId = 123;
            var from = LocalDate.of(2023, 1, 1);
            var to = LocalDate.of(2023, 12, 31);

            queryUtilMock.when(
                    () -> QueryUtil.getOrganisationUnitAssociationSearchFields(organisationUnitId))
                .thenReturn(List.of("organisation_unit_ids", "organisation_unit_ids_active"));

            queryUtilMock.when(() -> QueryUtil.getAllMergedOrganisationUnitIds(organisationUnitId))
                .thenReturn(List.of(123, 456, 789));

            when(elasticsearchClient.search(
                (Function<SearchRequest.Builder, ObjectBuilder<SearchRequest>>) any(),
                eq(Void.class))).thenThrow(
                new IOException());

            // When
            var result =
                service.getByCountryStatisticsForOrganisationUnit(organisationUnitId, from, to);

            // Then
            assertTrue(result.isEmpty());
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    void shouldReturnMonthlyStatisticsCounts() throws IOException {
        try (MockedStatic<QueryUtil> queryUtilMock = mockStatic(QueryUtil.class)) {
            // Given
            var organisationUnitId = 123;
            var from = LocalDate.of(2023, 1, 1);
            var to = LocalDate.of(2023, 3, 31);

            queryUtilMock.when(
                    () -> QueryUtil.getOrganisationUnitAssociationSearchFields(organisationUnitId))
                .thenReturn(List.of("organisation_unit_ids", "organisation_unit_ids_active"));

            queryUtilMock.when(() -> QueryUtil.getAllMergedOrganisationUnitIds(organisationUnitId))
                .thenReturn(List.of(123, 456, 789));

            var mockBucket1 = mock(DateHistogramBucket.class);
            when(mockBucket1.keyAsString()).thenReturn("2023-01");
            when(mockBucket1.docCount()).thenReturn(15L);

            var mockBucket2 = mock(DateHistogramBucket.class);
            when(mockBucket2.keyAsString()).thenReturn("2023-02");
            when(mockBucket2.docCount()).thenReturn(20L);

            var mockBucket3 = mock(DateHistogramBucket.class);
            when(mockBucket3.keyAsString()).thenReturn("2023-03");
            when(mockBucket3.docCount()).thenReturn(25L);

            var mockHistogramAgg = mock(Aggregate.class, RETURNS_DEEP_STUBS);
            when(mockHistogramAgg.dateHistogram().buckets().array()).thenReturn(
                List.of(mockBucket1, mockBucket2, mockBucket3));

            var mockAggregations = mock(HashMap.class);
            when(mockAggregations.get("per_month")).thenReturn(mockHistogramAgg);

            var mockResponse = mock(SearchResponse.class);
            when(mockResponse.aggregations()).thenReturn(mockAggregations);

            when(elasticsearchClient.search(
                (Function<SearchRequest.Builder, ObjectBuilder<SearchRequest>>) any(),
                eq(Void.class))).thenReturn(
                mockResponse);

            // When
            var result = service.getMonthlyStatisticsCounts(organisationUnitId, from, to);

            // Then
            assertEquals(3, result.size());
            assertEquals(15L, result.get(YearMonth.of(2023, 1)));
            assertEquals(20L, result.get(YearMonth.of(2023, 2)));
            assertEquals(25L, result.get(YearMonth.of(2023, 3)));
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    void shouldReturnEmptyMapWhenIOExceptionInMonthlyStatistics() throws IOException {
        try (MockedStatic<QueryUtil> queryUtilMock = mockStatic(QueryUtil.class)) {
            // Given
            var organisationUnitId = 123;
            var from = LocalDate.of(2023, 1, 1);
            var to = LocalDate.of(2023, 3, 31);

            queryUtilMock.when(
                    () -> QueryUtil.getOrganisationUnitAssociationSearchFields(organisationUnitId))
                .thenReturn(List.of("organisation_unit_ids", "organisation_unit_ids_active"));

            queryUtilMock.when(() -> QueryUtil.getAllMergedOrganisationUnitIds(organisationUnitId))
                .thenReturn(List.of(123, 456, 789));

            when(elasticsearchClient.search(
                (Function<SearchRequest.Builder, ObjectBuilder<SearchRequest>>) any(),
                eq(Void.class))).thenThrow(
                new IOException());

            // When
            var result = service.getMonthlyStatisticsCounts(organisationUnitId, from, to);

            // Then
            assertTrue(result.isEmpty());
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    void shouldReturnYearlyStatisticsCounts() throws IOException {
        try (MockedStatic<QueryUtil> queryUtilMock = mockStatic(QueryUtil.class)) {
            // Given
            var organisationUnitId = 123;
            var startYear = 2022;
            var endYear = 2023;

            queryUtilMock.when(
                    () -> QueryUtil.getOrganisationUnitAssociationSearchFields(organisationUnitId))
                .thenReturn(List.of("organisation_unit_ids", "organisation_unit_ids_active"));

            queryUtilMock.when(() -> QueryUtil.getAllMergedOrganisationUnitIds(organisationUnitId))
                .thenReturn(List.of(123, 456, 789));

            // Mock ES response
            var mockBucket1 = mock(DateHistogramBucket.class);
            when(mockBucket1.keyAsString()).thenReturn("2022");
            when(mockBucket1.docCount()).thenReturn(30L);

            var mockBucket2 = mock(DateHistogramBucket.class);
            when(mockBucket2.keyAsString()).thenReturn("2023");
            when(mockBucket2.docCount()).thenReturn(45L);

            var mockHistogramAgg = mock(Aggregate.class, RETURNS_DEEP_STUBS);
            when(mockHistogramAgg.dateHistogram().buckets().array()).thenReturn(
                List.of(mockBucket1, mockBucket2));

            var mockAggregations = mock(HashMap.class);
            when(mockAggregations.get("per_year")).thenReturn(mockHistogramAgg);

            var mockResponse = mock(SearchResponse.class);
            when(mockResponse.aggregations()).thenReturn(mockAggregations);

            when(elasticsearchClient.search(
                (Function<SearchRequest.Builder, ObjectBuilder<SearchRequest>>) any(),
                eq(Void.class))).thenReturn(mockResponse);

            // When
            var result = service.getYearlyStatisticsCounts(organisationUnitId, startYear, endYear);

            // Then
            assertEquals(2, result.size());
            assertEquals(30L, result.get(Year.of(2022)));
            assertEquals(45L, result.get(Year.of(2023)));
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    void shouldReturnEmptyMapWhenIOExceptionInYearlyStatistics() throws IOException {
        try (MockedStatic<QueryUtil> queryUtilMock = mockStatic(QueryUtil.class)) {
            // Given
            var organisationUnitId = 123;
            var startYear = 2022;
            var endYear = 2023;

            queryUtilMock.when(
                    () -> QueryUtil.getOrganisationUnitAssociationSearchFields(organisationUnitId))
                .thenReturn(List.of("organisation_unit_ids", "organisation_unit_ids_active"));

            queryUtilMock.when(() -> QueryUtil.getAllMergedOrganisationUnitIds(organisationUnitId))
                .thenReturn(List.of(123, 456, 789));

            when(elasticsearchClient.search(
                (Function<SearchRequest.Builder, ObjectBuilder<SearchRequest>>) any(),
                eq(Void.class))).thenThrow(new IOException());

            // When
            var result = service.getYearlyStatisticsCounts(organisationUnitId, startYear, endYear);

            // Then
            assertTrue(result.isEmpty());
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    void shouldReturnCitationsByYearForInstitution() throws IOException {
        // Given
        var institutionId = 123;
        var fromYear = 2020;
        var toYear = 2023;

        var eligibleOUIds = List.of(123, 456, 789);
        when(organisationUnitService.getOrganisationUnitIdsFromSubHierarchy(institutionId))
            .thenReturn(eligibleOUIds);

        var mockAggregate2020 = mock(Aggregate.class, RETURNS_DEEP_STUBS);
        when(mockAggregate2020.sum()).thenReturn(mock(SumAggregate.class));
        when(mockAggregate2020.sum().value()).thenReturn(150.0);

        var mockAggregate2021 = mock(Aggregate.class, RETURNS_DEEP_STUBS);
        when(mockAggregate2021.sum()).thenReturn(mock(SumAggregate.class));
        when(mockAggregate2021.sum().value()).thenReturn(200.0);

        var mockAggregate2022 = mock(Aggregate.class, RETURNS_DEEP_STUBS);
        when(mockAggregate2022.sum()).thenReturn(mock(SumAggregate.class));
        when(mockAggregate2022.sum().value()).thenReturn(180.0);

        var mockAggregate2023 = mock(Aggregate.class, RETURNS_DEEP_STUBS);
        when(mockAggregate2023.sum()).thenReturn(mock(SumAggregate.class));
        when(mockAggregate2023.sum().value()).thenReturn(Double.NaN);

        var mockAggregations = new HashMap<String, Aggregate>();
        mockAggregations.put("year_2020", mockAggregate2020);
        mockAggregations.put("year_2021", mockAggregate2021);
        mockAggregations.put("year_2022", mockAggregate2022);
        mockAggregations.put("year_2023", mockAggregate2023);

        var mockResponse = mock(SearchResponse.class, RETURNS_DEEP_STUBS);
        when(mockResponse.aggregations()).thenReturn(mockAggregations);

        when(elasticsearchClient.search(
            (Function<SearchRequest.Builder, ObjectBuilder<SearchRequest>>) any(),
            eq(Void.class)
        )).thenReturn(mockResponse);

        // When
        var result = service.getCitationsByYearForInstitution(institutionId, fromYear, toYear);

        // Then
        assertEquals(4, result.size());
        assertEquals(150L, result.get(Year.of(2020)));
        assertEquals(200L, result.get(Year.of(2021)));
        assertEquals(180L, result.get(Year.of(2022)));
        assertEquals(0L, result.get(Year.of(2023)));
        var years = new ArrayList<>(result.keySet());
        assertEquals(Year.of(2020), years.get(0));
        assertEquals(Year.of(2021), years.get(1));
        assertEquals(Year.of(2022), years.get(2));
        assertEquals(Year.of(2023), years.get(3));

        verify(organisationUnitService).getOrganisationUnitIdsFromSubHierarchy(institutionId);
    }

    @Test
    @SuppressWarnings("unchecked")
    void shouldReturnEmptyMapWhenInstitutionIdIsNull() {
        // Given
        Integer institutionId = null;
        var fromYear = 2020;
        var toYear = 2023;

        // When
        var result = service.getCitationsByYearForInstitution(institutionId, fromYear, toYear);

        // Then
        assertTrue(result.isEmpty());
        verifyNoInteractions(organisationUnitService, elasticsearchClient);
    }

    @Test
    @SuppressWarnings("unchecked")
    void shouldReturnEmptyMapWhenFromYearIsNull() {
        // Given
        var institutionId = 123;
        Integer fromYear = null;
        var toYear = 2023;

        // When
        var result = service.getCitationsByYearForInstitution(institutionId, fromYear, toYear);

        // Then
        assertTrue(result.isEmpty());
        verifyNoInteractions(organisationUnitService, elasticsearchClient);
    }

    @Test
    @SuppressWarnings("unchecked")
    void shouldReturnEmptyMapWhenToYearIsNull() {
        // Given
        var institutionId = 123;
        var fromYear = 2020;
        Integer toYear = null;

        // When
        var result = service.getCitationsByYearForInstitution(institutionId, fromYear, toYear);

        // Then
        assertTrue(result.isEmpty());
        verifyNoInteractions(organisationUnitService, elasticsearchClient);
    }

    @Test
    @SuppressWarnings("unchecked")
    void shouldReturnEmptyMapWhenElasticsearchThrowsIOException() throws IOException {
        // Given
        var institutionId = 123;
        var fromYear = 2020;
        var toYear = 2023;

        var eligibleOUIds = List.of(123, 456);
        when(organisationUnitService.getOrganisationUnitIdsFromSubHierarchy(institutionId))
            .thenReturn(eligibleOUIds);

        when(elasticsearchClient.search(
            (Function<SearchRequest.Builder, ObjectBuilder<SearchRequest>>) any(),
            eq(Void.class)
        )).thenThrow(new IOException("Connection failed"));

        // When
        var result = service.getCitationsByYearForInstitution(institutionId, fromYear, toYear);

        // Then
        assertTrue(result.isEmpty());
        verify(organisationUnitService).getOrganisationUnitIdsFromSubHierarchy(institutionId);
    }

    @Test
    @SuppressWarnings("unchecked")
    void shouldHandleSingleYearRange() throws IOException {
        // Given
        var institutionId = 123;
        var fromYear = 2023;
        var toYear = 2023; // Single year

        var eligibleOUIds = List.of(123, 456);
        when(organisationUnitService.getOrganisationUnitIdsFromSubHierarchy(institutionId))
            .thenReturn(eligibleOUIds);

        var mockAggregate2023 = mock(Aggregate.class, RETURNS_DEEP_STUBS);
        when(mockAggregate2023.sum()).thenReturn(mock(SumAggregate.class));
        when(mockAggregate2023.sum().value()).thenReturn(300.0);

        var mockAggregations = new HashMap<String, Aggregate>();
        mockAggregations.put("year_2023", mockAggregate2023);

        var mockResponse = mock(SearchResponse.class, RETURNS_DEEP_STUBS);
        when(mockResponse.aggregations()).thenReturn(mockAggregations);

        when(elasticsearchClient.search(
            (Function<SearchRequest.Builder, ObjectBuilder<SearchRequest>>) any(),
            eq(Void.class)
        )).thenReturn(mockResponse);

        // When
        var result = service.getCitationsByYearForInstitution(institutionId, fromYear, toYear);

        // Then
        assertEquals(1, result.size());
        assertEquals(300L, result.get(Year.of(2023)));
    }

    @Test
    @SuppressWarnings("unchecked")
    void shouldHandleZeroCitationsForAllYears() throws IOException {
        // Given
        var institutionId = 123;
        var fromYear = 2020;
        var toYear = 2022;

        var eligibleOUIds = List.of(123, 456);
        when(organisationUnitService.getOrganisationUnitIdsFromSubHierarchy(institutionId))
            .thenReturn(eligibleOUIds);

        var mockAggregate2020 = mock(Aggregate.class, RETURNS_DEEP_STUBS);
        when(mockAggregate2020.sum()).thenReturn(mock(SumAggregate.class));
        when(mockAggregate2020.sum().value()).thenReturn(0.0);

        var mockAggregate2021 = mock(Aggregate.class, RETURNS_DEEP_STUBS);
        when(mockAggregate2021.sum()).thenReturn(mock(SumAggregate.class));
        when(mockAggregate2021.sum().value()).thenReturn(0.0);

        var mockAggregate2022 = mock(Aggregate.class, RETURNS_DEEP_STUBS);
        when(mockAggregate2022.sum()).thenReturn(mock(SumAggregate.class));
        when(mockAggregate2022.sum().value()).thenReturn(0.0);

        var mockAggregations = new HashMap<String, Aggregate>();
        mockAggregations.put("year_2020", mockAggregate2020);
        mockAggregations.put("year_2021", mockAggregate2021);
        mockAggregations.put("year_2022", mockAggregate2022);

        var mockResponse = mock(SearchResponse.class, RETURNS_DEEP_STUBS);
        when(mockResponse.aggregations()).thenReturn(mockAggregations);

        when(elasticsearchClient.search(
            (Function<SearchRequest.Builder, ObjectBuilder<SearchRequest>>) any(),
            eq(Void.class)
        )).thenReturn(mockResponse);

        // When
        var result = service.getCitationsByYearForInstitution(institutionId, fromYear, toYear);

        // Then
        assertEquals(3, result.size());
        assertEquals(0L, result.get(Year.of(2020)));
        assertEquals(0L, result.get(Year.of(2021)));
        assertEquals(0L, result.get(Year.of(2022)));
    }

    private OrganisationUnitAssociationConfigurationDTO mockAssociationConfiguration() {
        return new OrganisationUnitAssociationConfigurationDTO(true, true, true, true, true, true);
    }

    @Test
    void shouldCountEachProjectOncePerYear() {
        // Given
        var organisationUnitId = 1;
        when(projectActivityLookup.findParticipationPeriodsForOrganisationUnit(organisationUnitId))
            .thenReturn(List.of(
                new ProjectParticipationPeriodDTO(10, LocalDate.of(2021, 1, 1),
                    LocalDate.of(2023, 12, 31), null, null),
                new ProjectParticipationPeriodDTO(10, LocalDate.of(2021, 1, 1),
                    LocalDate.of(2023, 12, 31), LocalDate.of(2022, 1, 1), null),
                new ProjectParticipationPeriodDTO(20, LocalDate.of(2022, 1, 1),
                    LocalDate.of(2022, 12, 31), null, null)));

        // When
        var result = service.getProjectActivity(organisationUnitId, 2021, 2023);

        // Then
        assertEquals(2L, result.total());
        assertEquals(List.of(1L, 2L, 1L), result.yearlyCounts().stream()
            .map(yearlyCount -> yearlyCount.count()).toList());
    }

    @Test
    void shouldSumAttributedFundingByStartYearAndCurrency() {
        // Given
        var organisationUnitId = 1;
        when(fundingAttributionLookup.findForOrganisationUnit(organisationUnitId))
            .thenReturn(List.of(
                new FundingPartAttributionDTO(1, 10, 100, LocalDate.of(2023, 3, 1), 100000.0,
                    "EUR"),
                new FundingPartAttributionDTO(2, 11, 101, LocalDate.of(2023, 6, 1), 5000.0, "RSD"),
                new FundingPartAttributionDTO(3, 12, 102, LocalDate.of(2021, 1, 1), 300.0,
                    "EUR")));

        // When
        var result = service.getFundingAttribution(organisationUnitId, 2022, 2023);

        // Then
        assertEquals(Map.of("EUR", 100000.0, "RSD", 5000.0), result.totalByCurrency());
        assertEquals(2, result.yearly().size());
        assertEquals(Map.of(), result.yearly().getFirst().amountByCurrency());
        assertEquals(2021, result.minYear());
        assertEquals(2023, result.maxYear());
    }

    @Test
    void shouldReturnFundingPartsOfSelectedYear() {
        // Given
        var organisationUnitId = 1;
        var partIn2023 =
            new FundingPartAttributionDTO(1, 10, 100, LocalDate.of(2023, 3, 1), 100.0, "EUR");
        var partIn2022 =
            new FundingPartAttributionDTO(2, 11, 101, LocalDate.of(2022, 3, 1), 200.0, "EUR");
        when(fundingAttributionLookup.findForOrganisationUnit(organisationUnitId)).thenReturn(
            List.of(partIn2023, partIn2022));
        var row = new FundingDrillDownRowDTO(1, 10, List.of(), 100, List.of(), List.of(), 100.0,
            "EUR");
        when(fundingAttributionLookup.findDrillDownRows(List.of(partIn2023)))
            .thenReturn(List.of(row));

        // When
        var result = service.getFundingParts(organisationUnitId, 2023);

        // Then
        assertEquals(List.of(row), result);
    }

    @AfterEach
    void resetRequest() {
        RequestContextHolder.resetRequestAttributes();
        SecurityContextHolder.clearContext();
    }

    @SuppressWarnings("unchecked")
    private void givenCitationsIn2022() throws IOException {
        when(organisationUnitService.getOrganisationUnitIdsFromSubHierarchy(123))
            .thenReturn(List.of(123));

        var citations = mock(Aggregate.class, RETURNS_DEEP_STUBS);
        when(citations.sum()).thenReturn(mock(SumAggregate.class));
        when(citations.sum().value()).thenReturn(10.0);

        var response = mock(SearchResponse.class, RETURNS_DEEP_STUBS);
        when(response.aggregations()).thenReturn(Map.of("year_2022", citations));
        when(elasticsearchClient.search(
            (Function<SearchRequest.Builder, ObjectBuilder<SearchRequest>>) any(),
            eq(Void.class)
        )).thenReturn(response);
    }

    @Test
    void shouldCountCitationsOfVisiblePersonsOnlyForAnonymousUser() throws IOException {
        // Given
        RequestContextHolder.setRequestAttributes(
            new ServletRequestAttributes(new MockHttpServletRequest()));
        givenCitationsIn2022();

        // When
        service.getCitationsByYearForInstitution(123, 2022, 2022);

        // Then
        assertTrue(SearchRequestCapture.requests(elasticsearchClient, Void.class).getFirst()
            .contains("is_publicly_visible"));
    }

    @Test
    void shouldCountCitationsOfAllPersonsForLoggedInUser() throws IOException {
        // Given
        loggedInUser();
        givenCitationsIn2022();

        // When
        service.getCitationsByYearForInstitution(123, 2022, 2022);

        // Then
        assertFalse(SearchRequestCapture.requests(elasticsearchClient, Void.class).getFirst()
            .contains("is_publicly_visible"));
    }
}
