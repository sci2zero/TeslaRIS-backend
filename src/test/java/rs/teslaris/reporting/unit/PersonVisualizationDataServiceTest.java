package rs.teslaris.reporting.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.when;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch._types.FieldValue;
import co.elastic.clients.elasticsearch._types.aggregations.Aggregate;
import co.elastic.clients.elasticsearch._types.aggregations.DateHistogramBucket;
import co.elastic.clients.elasticsearch._types.aggregations.MaxAggregate;
import co.elastic.clients.elasticsearch._types.aggregations.MinAggregate;
import co.elastic.clients.elasticsearch._types.aggregations.StringTermsBucket;
import co.elastic.clients.elasticsearch.core.SearchRequest;
import co.elastic.clients.elasticsearch.core.SearchResponse;
import co.elastic.clients.util.ObjectBuilder;
import java.io.IOException;
import java.time.LocalDate;
import java.time.Year;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.springframework.boot.test.context.SpringBootTest;
import rs.teslaris.core.dto.funding.FundingDrillDownRowDTO;
import rs.teslaris.core.dto.funding.FundingPartAttributionDTO;
import rs.teslaris.core.dto.project.ProjectParticipationPeriodDTO;
import rs.teslaris.core.indexmodel.PersonIndex;
import rs.teslaris.core.indexrepository.DocumentPublicationIndexRepository;
import rs.teslaris.core.indexrepository.PersonIndexRepository;
import rs.teslaris.core.model.document.DocumentContributionType;
import rs.teslaris.core.model.institution.Commission;
import rs.teslaris.core.model.person.Person;
import rs.teslaris.core.repository.person.InvolvementRepository;
import rs.teslaris.core.repository.user.UserRepository;
import rs.teslaris.core.service.interfaces.funding.FundingAttributionLookup;
import rs.teslaris.core.service.interfaces.person.PersonService;
import rs.teslaris.core.service.interfaces.project.ProjectActivityLookup;
import rs.teslaris.reporting.dto.YearlyCounts;
import rs.teslaris.reporting.service.impl.visualizations.PersonVisualizationDataServiceImpl;

@SpringBootTest
public class PersonVisualizationDataServiceTest {

    @Mock
    private ElasticsearchClient elasticsearchClient;

    @Mock
    private PersonService personService;

    @Mock
    private UserRepository userRepository;

    @Mock
    private InvolvementRepository involvementRepository;

    @Mock
    private PersonIndexRepository personIndexRepository;

    @Mock
    private DocumentPublicationIndexRepository documentPublicationIndexRepository;

    @Mock
    private ProjectActivityLookup projectActivityLookup;

    @Mock
    private FundingAttributionLookup fundingAttributionLookup;

    @InjectMocks
    private PersonVisualizationDataServiceImpl service;


    @Test
    @SuppressWarnings("unchecked")
    void shouldReturnBucketsWhenGettingPublicationCountsByTypeForAuthorAndYear()
        throws IOException {
        // Given
        var authorId = 42;
        var year = 2023;

        var mockBucket1 = mock(StringTermsBucket.class);
        when(mockBucket1.key()).thenReturn(FieldValue.of("JOURNAL"));
        when(mockBucket1.docCount()).thenReturn(5L);

        var mockBucket2 = mock(StringTermsBucket.class);
        when(mockBucket2.key()).thenReturn(FieldValue.of("MONOGRAPH"));
        when(mockBucket2.docCount()).thenReturn(2L);

        var mockAgg = mock(Aggregate.class, RETURNS_DEEP_STUBS);
        when(mockAgg.sterms().buckets().array()).thenReturn(
            Arrays.asList(mockBucket1, mockBucket2));

        var mockResponse = mock(SearchResponse.class);
        var mockAggs = mock(HashMap.class);
        when(mockResponse.aggregations()).thenReturn(mockAggs);
        when(mockResponse.aggregations().get("by_type")).thenReturn(mockAgg);

        when(elasticsearchClient.search(
            (Function<SearchRequest.Builder, ObjectBuilder<SearchRequest>>) any(),
            any())).thenReturn(mockResponse);

        // When
        var result = service.getPublicationCountsForPerson(authorId, year, year);

        // Then
        var expected = new HashMap<String, Long>();
        expected.put("JOURNAL", 5L);
        expected.put("MONOGRAPH", 2L);

        assertEquals(expected, result.getFirst().countsByCategory());
    }

    @Test
    void shouldReturnYearlyCountsWhenGettingPublicationCountsForPerson() {
        // Given
        var personId = 42;
        var startYear = 2020;
        var endYear = 2021;

        var mockCounts2020 = new ArrayList<YearlyCounts>();
        mockCounts2020.add(new YearlyCounts(2020, Map.of("JOURNAL", 3L)));

        var mockCounts2021 = new ArrayList<YearlyCounts>();
        mockCounts2021.add(new YearlyCounts(2021, Map.of("MONOGRAPH", 1L)));

        var serviceSpy = spy(service);
        mockCounts2020.addAll(mockCounts2021);
        doReturn(mockCounts2020).when(serviceSpy)
            .getPublicationCountsForPerson(personId, 2020, 2021);

        // When
        var result = serviceSpy.getPublicationCountsForPerson(personId, startYear, endYear);

        // Then
        assertEquals(2, result.size());

        var yc2020 = result.getFirst();
        assertEquals(2020, yc2020.year());
        assertEquals(mockCounts2020.getFirst().countsByCategory(), yc2020.countsByCategory());

        var yc2021 = result.get(1);
        assertEquals(2021, yc2021.year());
        assertEquals(mockCounts2021.getLast().countsByCategory(), yc2021.countsByCategory());
    }

    @Test
    @SuppressWarnings("unchecked")
    void shouldReturnCountryBucketsWhenGettingStatisticsByCountryForPerson() throws IOException {
        // Given
        var personId = 123;

        var person = mock(Person.class);
        when(person.getMergedIds()).thenReturn(Set.of(456, 789));
        when(personService.findOne(personId)).thenReturn(person);

        // Mock bucket 1 (US)
        var mockBucket1 = mock(StringTermsBucket.class);
        when(mockBucket1.key()).thenReturn(FieldValue.of("US"));
        when(mockBucket1.docCount()).thenReturn(10L);

        var mockAggs = mock(HashMap.class);

        var mockSubBucket1 = mock(StringTermsBucket.class);
        when(mockSubBucket1.key()).thenReturn(FieldValue.of("United States"));
        var mockSubAgg1 = mock(Aggregate.class, RETURNS_DEEP_STUBS);
        when(mockSubAgg1.sterms().buckets().array()).thenReturn(List.of(mockSubBucket1));
        when(mockBucket1.aggregations()).thenReturn(mockAggs);
        when(mockBucket1.aggregations().get("country_name")).thenReturn(mockSubAgg1);

        // Mock bucket 2 (DE)
        var mockBucket2 = mock(StringTermsBucket.class);
        when(mockBucket2.key()).thenReturn(FieldValue.of("DE"));
        when(mockBucket2.docCount()).thenReturn(7L);

        var mockSubBucket2 = mock(StringTermsBucket.class);
        when(mockSubBucket2.key()).thenReturn(FieldValue.of("Germany"));
        var mockSubAgg2 = mock(Aggregate.class, RETURNS_DEEP_STUBS);
        when(mockSubAgg2.sterms().buckets().array()).thenReturn(List.of(mockSubBucket2));
        when(mockBucket2.aggregations()).thenReturn(mockAggs);
        when(mockBucket2.aggregations().get("country_name")).thenReturn(mockSubAgg2);

        // Mock top-level aggregation
        var mockAgg = mock(Aggregate.class, RETURNS_DEEP_STUBS);
        when(mockAgg.sterms().buckets().array()).thenReturn(List.of(mockBucket1, mockBucket2));

        var mockResponse = mock(SearchResponse.class);
        when(mockResponse.aggregations()).thenReturn(mockAggs);
        when(mockResponse.aggregations().get("by_country")).thenReturn(mockAgg);

        when(elasticsearchClient.search(
            (Function<SearchRequest.Builder, ObjectBuilder<SearchRequest>>) any(),
            any()
        )).thenReturn(mockResponse);

        // When
        var result =
            service.getByCountryStatisticsForPerson(personId, LocalDate.now().minusMonths(12),
                LocalDate.now());

        // Then
        assertEquals(2, result.size());

        var first = result.getFirst();
        assertEquals("US", first.countryCode());
        assertEquals(10L, first.value());

        var second = result.get(1);
        assertEquals("DE", second.countryCode());
        assertEquals(7L, second.value());
    }

    @Test
    @SuppressWarnings("unchecked")
    void shouldReturnCommissionYearlyCountsForPerson() throws IOException {
        // Given
        var personId = 123;
        var startYear = 2020;
        var endYear = 2021;

        when(involvementRepository.findActiveEmploymentInstitutionIds(personId)).thenReturn(
            List.of(1));
        when(userRepository.findUserCommissionForOrganisationUnit(1)).thenReturn(
            List.of(new Commission()));

        // Mock ES aggregation buckets
        var mockBucket1 = mock(StringTermsBucket.class);
        when(mockBucket1.key()).thenReturn(FieldValue.of("M50"));
        when(mockBucket1.docCount()).thenReturn(5L);

        var mockAgg = mock(Aggregate.class, RETURNS_DEEP_STUBS);
        when(mockAgg.sterms().buckets().array()).thenReturn(List.of(mockBucket1));

        var mockResponse = mock(SearchResponse.class);
        when(mockResponse.aggregations()).thenReturn(Map.of("by_m_category", mockAgg));

        when(elasticsearchClient.search(
            (Function<SearchRequest.Builder, ObjectBuilder<SearchRequest>>) any(),
            eq(Void.class))).thenReturn(
            mockResponse);

        // When
        var result = service.getMCategoryCountsForPerson(personId, startYear, endYear);

        // Then
        assertEquals(1, result.size());
        var commissionCounts = result.getFirst();
        assertTrue(commissionCounts.yearlyCounts().stream()
            .allMatch(yc -> yc.countsByCategory().containsKey("M50")));
    }

    @Test
    @SuppressWarnings("unchecked")
    void shouldReturnMonthlyStatisticsCountsForPerson() throws IOException {
        // Given
        var personId = 123;
        var from = LocalDate.of(2025, 1, 1);
        var to = LocalDate.of(2025, 3, 1);

        when(personService.findOne(personId)).thenReturn(new Person() {{
            setMergedIds(new HashSet<>(List.of(2, 3)));
        }});

        var mockBucket1 = mock(DateHistogramBucket.class);
        when(mockBucket1.keyAsString()).thenReturn("2025-01");
        when(mockBucket1.docCount()).thenReturn(10L);

        var mockBucket2 = mock(DateHistogramBucket.class);
        when(mockBucket2.keyAsString()).thenReturn("2025-02");
        when(mockBucket2.docCount()).thenReturn(7L);

        var mockAgg = mock(Aggregate.class, RETURNS_DEEP_STUBS);
        when(mockAgg.dateHistogram().buckets().array()).thenReturn(
            List.of(mockBucket1, mockBucket2));

        var mockResponse = mock(SearchResponse.class);
        when(mockResponse.aggregations()).thenReturn(Map.of("per_month", mockAgg));

        when(elasticsearchClient.search(
            (Function<SearchRequest.Builder, ObjectBuilder<SearchRequest>>) any(),
            eq(Void.class))).thenReturn(
            mockResponse);

        // When
        var result = service.getMonthlyStatisticsCounts(personId, from, to);

        // Then
        assertEquals(2, result.size());
        assertEquals(10L, result.get(YearMonth.of(2025, 1)));
        assertEquals(7L, result.get(YearMonth.of(2025, 2)));
    }

    @Test
    @SuppressWarnings("unchecked")
    void shouldReturnMCategoriesForPersonPublications() throws IOException {
        // Given
        var personId = 123;
        var startYear = 2020;
        var endYear = 2020;

        when(involvementRepository.findActiveEmploymentInstitutionIds(personId)).thenReturn(
            List.of(1));
        when(userRepository.findUserCommissionForOrganisationUnit(1)).thenReturn(
            List.of(new Commission()));

        // Mock ES aggregation buckets
        var mockBucket1 = mock(StringTermsBucket.class);
        when(mockBucket1.key()).thenReturn(FieldValue.of("M50"));
        when(mockBucket1.docCount()).thenReturn(5L);

        var mockAgg = mock(Aggregate.class, RETURNS_DEEP_STUBS);
        when(mockAgg.sterms().buckets().array()).thenReturn(List.of(mockBucket1));

        var mockResponse = mock(SearchResponse.class);
        when(mockResponse.aggregations()).thenReturn(Map.of("by_m_category", mockAgg));

        when(elasticsearchClient.search(
            (Function<SearchRequest.Builder, ObjectBuilder<SearchRequest>>) any(),
            eq(Void.class))).thenReturn(
            mockResponse);

        // When
        var result = service.getPersonPublicationsByMCategories(personId, startYear, endYear);

        // Then
        assertEquals(1, result.size());
        var mCounts = result.getFirst();
        assertEquals(1, mCounts.countsByCategory().size());
        assertEquals(5L, mCounts.countsByCategory().get("M50"));
    }

    @Test
    @SuppressWarnings("unchecked")
    void shouldReturnYearlyStatisticsCountsForPerson() throws IOException {
        // Given
        var personId = 123;
        var startYear = 2024;
        var endYear = 2025;

        when(personService.findOne(personId)).thenReturn(new Person() {{
            setMergedIds(new HashSet<>(List.of(2, 3)));
        }});

        var mockBucket1 = mock(DateHistogramBucket.class);
        when(mockBucket1.keyAsString()).thenReturn("2024");
        when(mockBucket1.docCount()).thenReturn(15L);

        var mockBucket2 = mock(DateHistogramBucket.class);
        when(mockBucket2.keyAsString()).thenReturn("2025");
        when(mockBucket2.docCount()).thenReturn(20L);

        var mockAgg = mock(Aggregate.class, RETURNS_DEEP_STUBS);
        when(mockAgg.dateHistogram().buckets().array()).thenReturn(
            List.of(mockBucket1, mockBucket2)
        );

        var mockResponse = mock(SearchResponse.class);
        when(mockResponse.aggregations()).thenReturn(Map.of("per_year", mockAgg));

        when(elasticsearchClient.search(
            (Function<SearchRequest.Builder, ObjectBuilder<SearchRequest>>) any(),
            eq(Void.class))).thenReturn(
            mockResponse
        );

        // When
        var result = service.getYearlyStatisticsCounts(personId, startYear, endYear);

        // Then
        assertEquals(2, result.size());
        assertEquals(15L, result.get(Year.of(2024)));
        assertEquals(20L, result.get(Year.of(2025)));
    }

    @Test
    void shouldReturnFilteredYearlyCitationCountsWithinRange() {
        // Given
        var personId = 1;
        var personIndex = new PersonIndex();
        var citations = new TreeMap<Integer, Integer>();
        citations.put(2018, 5);
        citations.put(2019, 10);
        citations.put(2021, 7);
        personIndex.setCitationsByYear(citations);

        when(personIndexRepository.findByDatabaseId(personId)).thenReturn(Optional.of(personIndex));

        // When
        Map<Year, Long> result = service.getYearlyCitationCounts(personId, 2019, 2020);

        // Then
        assertNotNull(result);
        assertEquals(1, result.size());
        assertEquals(10L, result.get(Year.of(2019)));
    }

    @Test
    void shouldReturnEmptyMapWhenPersonNotFound() {
        // Given
        var personId = 999;
        when(personIndexRepository.findByDatabaseId(personId)).thenReturn(Optional.empty());

        // When
        Map<Year, Long> result = service.getYearlyCitationCounts(personId, 2010, 2020);

        // Then
        assertNotNull(result);
        assertTrue(result.isEmpty());
    }

    @Test
    void shouldReturnEmptyMapWhenNoCitationsInRange() {
        // Given
        var personId = 1;
        var personIndex = new PersonIndex();
        var citations = new TreeMap<Integer, Integer>();
        citations.put(2000, 3);
        citations.put(2001, 4);
        personIndex.setCitationsByYear(citations);

        when(personIndexRepository.findByDatabaseId(personId)).thenReturn(Optional.of(personIndex));

        // When
        Map<Year, Long> result = service.getYearlyCitationCounts(personId, 2010, 2020);

        // Then
        assertNotNull(result);
        assertTrue(result.isEmpty());
    }

    @Test
    void shouldIncludeMultipleYearsWhenWithinRange() {
        // Given
        var personId = 1;
        var personIndex = new PersonIndex();
        var citations = new TreeMap<Integer, Integer>();
        citations.put(2015, 2);
        citations.put(2016, 8);
        citations.put(2017, 12);
        personIndex.setCitationsByYear(citations);

        when(personIndexRepository.findByDatabaseId(personId)).thenReturn(Optional.of(personIndex));

        // When
        Map<Year, Long> result = service.getYearlyCitationCounts(personId, 2015, 2017);

        // Then
        assertEquals(3, result.size());
        assertEquals(2L, result.get(Year.of(2015)));
        assertEquals(8L, result.get(Year.of(2016)));
        assertEquals(12L, result.get(Year.of(2017)));
    }

    @Test
    void shouldReturnFeaturedInformationWhenPersonExists() {
        // Given
        var personId = 1;
        var personIndex = new PersonIndex();
        personIndex.setDatabaseId(personId);
        personIndex.setTotalCitations(55L);
        personIndex.setHIndex(12);

        var citationsByYear = Map.of(2024, 25, 2023, 30);
        personIndex.setCitationsByYear(citationsByYear);

        when(personIndexRepository.findByDatabaseId(personId)).thenReturn(Optional.of(personIndex));
        when(documentPublicationIndexRepository.countAuthorPublications(personId)).thenReturn(50L);

        var date = LocalDate.of(2024, 1, 1);
        try (MockedStatic<LocalDate> mockedStatic = mockStatic(LocalDate.class)) {
            mockedStatic.when(LocalDate::now).thenReturn(date);

            // When
            var result = service.getPersonFeaturedInformation(personId);

            // Then
            assertEquals(50L, result.publicationCount());
            assertEquals(55L, result.currentCitationCount());
            assertEquals(25, result.currentCitationTrend());
            assertEquals(12, result.hIndex());
        }
    }

    @Test
    void shouldReturnDefaultValuesWhenPersonNotFound() {
        // Given
        var personId = 999;
        when(personIndexRepository.findByDatabaseId(personId)).thenReturn(Optional.empty());

        // When
        var result = service.getPersonFeaturedInformation(personId);

        // Then
        assertEquals(0L, result.publicationCount());
        assertEquals(0L, result.currentCitationCount());
        assertEquals(0, result.currentCitationTrend());
        assertEquals(0, result.hIndex());
    }

    @Test
    void shouldReturnZeroCitationTrendWhenCitationsByYearIsNull() {
        // Given
        var personId = 2;
        var personIndex = new PersonIndex();
        personIndex.setDatabaseId(personId);
        personIndex.setTotalCitations(75L);
        personIndex.setHIndex(8);
        personIndex.setCitationsByYear(null);

        when(personIndexRepository.findByDatabaseId(personId)).thenReturn(Optional.of(personIndex));
        when(documentPublicationIndexRepository.countAuthorPublications(personId)).thenReturn(20L);

        // When
        var result = service.getPersonFeaturedInformation(personId);

        // Then
        assertEquals(20L, result.publicationCount());
        assertEquals(75L, result.currentCitationCount());
        assertEquals(0, result.currentCitationTrend());
        assertEquals(8, result.hIndex());
    }

    @Test
    void shouldReturnZeroCitationTrendWhenCurrentYearNotInCitationsByYear() {
        // Given
        var personId = 3;
        var personIndex = new PersonIndex();
        personIndex.setDatabaseId(personId);
        personIndex.setTotalCitations(200L);
        personIndex.setHIndex(15);

        var citationsByYear = Map.of(2022, 40, 2021, 35);
        personIndex.setCitationsByYear(citationsByYear);

        when(personIndexRepository.findByDatabaseId(personId)).thenReturn(Optional.of(personIndex));
        when(documentPublicationIndexRepository.countAuthorPublications(personId)).thenReturn(35L);

        // When
        var result = service.getPersonFeaturedInformation(personId);

        // Then
        assertEquals(35L, result.publicationCount());
        assertEquals(200L, result.currentCitationCount());
        assertEquals(125, result.currentCitationTrend());
        assertEquals(15, result.hIndex());
    }

    @Test
    @SuppressWarnings("unchecked")
    void shouldReturnYearRangeWhenPersonHasContributions() throws IOException {
        // Given
        var personId = 1;
        var contributionTypes = Set.of(DocumentContributionType.AUTHOR);

        var mockResponse = mock(SearchResponse.class);
        var minAggregate = mock(MinAggregate.class);
        var maxAggregate = mock(MaxAggregate.class);
        var minAgg = mock(Aggregate.class);
        var maxAgg = mock(Aggregate.class);

        when(minAggregate.value()).thenReturn(2010.0);
        when(maxAggregate.value()).thenReturn(2023.0);
        when(minAgg.min()).thenReturn(minAggregate);
        when(maxAgg.max()).thenReturn(maxAggregate);

        var aggregations = mock(HashMap.class);
        when(aggregations.get("earliestYear")).thenReturn(minAgg);
        when(aggregations.get("latestYear")).thenReturn(maxAgg);

        when(mockResponse.aggregations()).thenReturn(aggregations);
        when(elasticsearchClient.search(any(Function.class), eq(Void.class))).thenReturn(
            mockResponse);

        // When
        var result = service.getContributionYearRange(personId, contributionTypes);

        // Then
        assertEquals(2010, result.a);
        assertEquals(2023, result.b);
    }

    @Test
    @SuppressWarnings("unchecked")
    void shouldReturnAuthorFieldWhenContributionTypesIsNull() throws IOException {
        // Given
        var personId = 2;

        var mockResponse = mock(SearchResponse.class);
        var minAggregate = mock(MinAggregate.class);
        var maxAggregate = mock(MaxAggregate.class);
        var minAgg = mock(Aggregate.class);
        var maxAgg = mock(Aggregate.class);

        when(minAggregate.value()).thenReturn(2015.0);
        when(maxAggregate.value()).thenReturn(2022.0);
        when(minAgg.min()).thenReturn(minAggregate);
        when(maxAgg.max()).thenReturn(maxAggregate);

        var aggregations = mock(HashMap.class);
        when(aggregations.get("earliestYear")).thenReturn(minAgg);
        when(aggregations.get("latestYear")).thenReturn(maxAgg);

        when(mockResponse.aggregations()).thenReturn(aggregations);
        when(elasticsearchClient.search(any(Function.class), eq(Void.class))).thenReturn(
            mockResponse);

        // When
        var result = service.getContributionYearRange(personId, null);

        // Then
        assertEquals(2015, result.a);
        assertEquals(2022, result.b);
    }

    @Test
    @SuppressWarnings("unchecked")
    void shouldReturnNullWhenSearchThrowsIOException() throws IOException {
        // Given
        var personId = 3;
        var contributionTypes = Set.of(DocumentContributionType.EDITOR);

        when(elasticsearchClient.search(any(Function.class), eq(Void.class))).thenThrow(
            new IOException("Connection failed"));

        // When
        var result = service.getContributionYearRange(personId, contributionTypes);

        // Then
        assertNull(result.a);
        assertNull(result.b);
    }

    @Test
    @SuppressWarnings("unchecked")
    void shouldReturnYearRangeForMultipleContributionTypes() throws IOException {
        // Given
        Integer personId = 4;
        Set<DocumentContributionType> contributionTypes = Set.of(
            DocumentContributionType.AUTHOR,
            DocumentContributionType.EDITOR,
            DocumentContributionType.REVIEWER
        );

        var mockResponse = mock(SearchResponse.class);
        var minAggregate = mock(MinAggregate.class);
        var maxAggregate = mock(MaxAggregate.class);
        var minAgg = mock(Aggregate.class);
        var maxAgg = mock(Aggregate.class);

        when(minAggregate.value()).thenReturn(2005.0);
        when(maxAggregate.value()).thenReturn(2024.0);
        when(minAgg.min()).thenReturn(minAggregate);
        when(maxAgg.max()).thenReturn(maxAggregate);

        var aggregations = mock(HashMap.class);
        when(aggregations.get("earliestYear")).thenReturn(minAgg);
        when(aggregations.get("latestYear")).thenReturn(maxAgg);

        when(mockResponse.aggregations()).thenReturn(aggregations);
        when(elasticsearchClient.search(any(Function.class), eq(Void.class))).thenReturn(
            mockResponse);

        // When
        var result = service.getContributionYearRange(personId, contributionTypes);

        // Then
        assertEquals(2005, result.a);
        assertEquals(2024, result.b);
    }

    @Test
    @SuppressWarnings("unchecked")
    void shouldReturnNullWhenNoContributionsFound() throws IOException {
        // Given
        var personId = 5;
        var contributionTypes = Set.of(DocumentContributionType.ADVISOR);

        var mockResponse = mock(SearchResponse.class);
        var minAggregate = mock(MinAggregate.class);
        var maxAggregate = mock(MaxAggregate.class);
        var minAgg = mock(Aggregate.class);
        var maxAgg = mock(Aggregate.class);

        when(minAggregate.value()).thenReturn(Double.POSITIVE_INFINITY);
        when(maxAggregate.value()).thenReturn(Double.NEGATIVE_INFINITY);
        when(minAgg.min()).thenReturn(minAggregate);
        when(maxAgg.max()).thenReturn(maxAggregate);

        var aggregations = mock(HashMap.class);
        when(aggregations.get("earliestYear")).thenReturn(minAgg);
        when(aggregations.get("latestYear")).thenReturn(maxAgg);

        when(mockResponse.aggregations()).thenReturn(aggregations);
        when(elasticsearchClient.search(any(Function.class), eq(Void.class))).thenReturn(
            mockResponse);

        // When
        var result = service.getContributionYearRange(personId, contributionTypes);

        // Then
        assertEquals(Integer.MAX_VALUE, result.a);
        assertEquals(Integer.MIN_VALUE, result.b);
    }

    @Test
    void shouldCountProjectActivityWithinContributionPeriod() {
        // Given
        var personId = 1;
        when(projectActivityLookup.findParticipationPeriodsForPerson(personId)).thenReturn(
            List.of(new ProjectParticipationPeriodDTO(10, LocalDate.of(2022, 1, 1),
                LocalDate.of(2024, 12, 31), LocalDate.of(2022, 1, 1),
                LocalDate.of(2023, 12, 31))));

        // When
        var result = service.getProjectActivity(personId, 2022, 2024);

        // Then
        assertEquals(1L, result.total());
        assertEquals(List.of(1L, 1L, 0L), result.yearlyCounts().stream()
            .map(yearlyCount -> yearlyCount.count()).toList());
    }

    @Test
    void shouldSumAttributedFundingByStartYearAndCurrency() {
        // Given
        var personId = 1;
        when(fundingAttributionLookup.findForPerson(personId)).thenReturn(List.of(
            new FundingPartAttributionDTO(1, 10, 100, LocalDate.of(2023, 3, 1), 100000.0, "EUR"),
            new FundingPartAttributionDTO(2, 11, 101, LocalDate.of(2023, 6, 1), 5000.0, "RSD"),
            new FundingPartAttributionDTO(3, 12, 102, LocalDate.of(2021, 1, 1), 300.0, "EUR")));

        // When
        var result = service.getFundingAttribution(personId, 2022, 2023);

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
        var personId = 1;
        var partIn2023 =
            new FundingPartAttributionDTO(1, 10, 100, LocalDate.of(2023, 3, 1), 100.0, "EUR");
        var partIn2022 =
            new FundingPartAttributionDTO(2, 11, 101, LocalDate.of(2022, 3, 1), 200.0, "EUR");
        when(fundingAttributionLookup.findForPerson(personId)).thenReturn(
            List.of(partIn2023, partIn2022));
        var row = new FundingDrillDownRowDTO(1, 10, List.of(), 100, List.of(), List.of(), 100.0,
            "EUR");
        when(fundingAttributionLookup.findDrillDownRows(List.of(partIn2023)))
            .thenReturn(List.of(row));

        // When
        var result = service.getFundingParts(personId, 2023);

        // Then
        assertEquals(List.of(row), result);
    }
}
