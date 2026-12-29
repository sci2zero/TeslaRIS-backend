package rs.teslaris.project.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch.core.SearchResponse;
import co.elastic.clients.elasticsearch.core.search.Hit;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.IOException;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.function.Function;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import rs.teslaris.core.dto.funding.FundingDrillDownRowDTO;
import rs.teslaris.core.dto.funding.FundingPartAttributionDTO;
import rs.teslaris.core.service.interfaces.institution.OrganisationUnitService;
import rs.teslaris.project.model.funding.Funding;
import rs.teslaris.project.model.funding.FundingPart;
import rs.teslaris.project.model.project.Project;
import rs.teslaris.project.repository.funding.FundingPartRepository;
import rs.teslaris.project.repository.project.ProjectRepository;
import rs.teslaris.project.service.impl.funding.FundingAttributionLookupImpl;

@SpringBootTest
public class FundingAttributionLookupTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private static final Integer PERSON_ID = 1;

    private static final Integer PROJECT_ID = 100;

    private static final Integer UNIT_A = 10;

    private static final Integer UNIT_B = 20;

    private static final Integer SUB_UNIT_OF_A = 11;

    @Mock
    private ElasticsearchClient elasticsearchClient;

    @Mock
    private FundingPartRepository fundingPartRepository;

    @Mock
    private ProjectRepository projectRepository;

    @Mock
    private OrganisationUnitService organisationUnitService;

    @InjectMocks
    private FundingAttributionLookupImpl fundingAttributionLookup;


    private static ObjectNode attribution(Integer personId, Integer partId, Double amount,
                                          String currencyCode) {
        var node = MAPPER.createObjectNode();
        node.put("person_id", personId);
        node.put("funding_part_id", partId);
        node.put("amount", amount);
        if (currencyCode != null) {
            node.put("currency_code", currencyCode);
        }
        return node;
    }

    private static ObjectNode unitPart(Integer partId, Double amount, String currencyCode,
                                       Integer unitId) {
        var node = MAPPER.createObjectNode();
        node.put("funding_part_id", partId);
        node.put("amount", amount);
        if (currencyCode != null) {
            node.put("currency_code", currencyCode);
        }
        node.put("organisation_unit_id", unitId);
        return node;
    }

    private static ObjectNode funding(Integer fundingId, String dateFrom,
                                      List<ObjectNode> attributions, List<ObjectNode> parts) {
        var node = MAPPER.createObjectNode();
        node.put("databaseId", fundingId);
        node.put("project_id", PROJECT_ID);
        node.put("date_from", dateFrom);
        var attributionArray = node.putArray("attributions");
        attributions.forEach(attributionArray::add);
        var partArray = node.putArray("parts");
        parts.forEach(partArray::add);
        return node;
    }

    @SuppressWarnings("unchecked")
    private static SearchResponse<ObjectNode> response(ObjectNode... sources) {
        SearchResponse<ObjectNode> response = mock(SearchResponse.class, RETURNS_DEEP_STUBS);
        List<Hit<ObjectNode>> hits = Arrays.stream(sources).map(source -> {
            Hit<ObjectNode> hit = mock(Hit.class);
            when(hit.source()).thenReturn(source);
            return hit;
        }).toList();
        when(response.hits().hits()).thenReturn(hits);
        return response;
    }

    private static ObjectNode visibleProject(Integer projectId) {
        var node = MAPPER.createObjectNode();
        node.put("databaseId", projectId);
        return node;
    }

    private static List<Integer> partIds(List<FundingPartAttributionDTO> parts) {
        return parts.stream().map(FundingPartAttributionDTO::fundingPartId).toList();
    }

    @SuppressWarnings("unchecked")
    private void givenFundings(ObjectNode... fundings) throws IOException {
        var response = response(fundings);
        when(elasticsearchClient.search(any(Function.class), eq(ObjectNode.class)))
            .thenReturn(response);
    }

    @BeforeEach
    public void setUp() {
        RequestContextHolder.resetRequestAttributes();
        when(organisationUnitService.getOrganisationUnitIdsFromSubHierarchy(UNIT_A))
            .thenReturn(List.of(UNIT_A, SUB_UNIT_OF_A));
        when(organisationUnitService.getOrganisationUnitIdsFromSubHierarchy(SUB_UNIT_OF_A))
            .thenReturn(List.of(SUB_UNIT_OF_A));
        when(organisationUnitService.getOrganisationUnitIdsFromSubHierarchy(UNIT_B))
            .thenReturn(List.of(UNIT_B));
    }

    @AfterEach
    public void resetRequest() {
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    public void shouldReadAttributionsOfPerson() throws IOException {
        // given
        givenFundings(funding(50, "2023-01-01",
            List.of(attribution(PERSON_ID, 1, 150000.0, "EUR"),
                attribution(2, 1, 150000.0, "EUR"),
                attribution(PERSON_ID, 3, 70.0, "USD")),
            List.of()));

        // when
        var result = fundingAttributionLookup.findForPerson(PERSON_ID);

        // then
        assertEquals(List.of(1, 3), partIds(result));
        assertEquals(150000.0, result.getFirst().amount());
        assertEquals("EUR", result.getFirst().currencyCode());
        assertEquals(50, result.getFirst().fundingId());
        assertEquals(PROJECT_ID, result.getFirst().projectId());
        assertEquals(LocalDate.of(2023, 1, 1), result.getFirst().fundingDateFrom());
    }

    @Test
    public void shouldCountEachPartOnceAcrossFundingHits() throws IOException {
        // given
        var funding = funding(50, "2023-01-01",
            List.of(attribution(PERSON_ID, 1, 100.0, "EUR")), List.of());
        givenFundings(funding, funding);

        // when
        var result = fundingAttributionLookup.findForPerson(PERSON_ID);

        // then
        assertEquals(List.of(1), partIds(result));
    }

    @Test
    public void shouldSkipAttributionsWithoutCurrency() throws IOException {
        // given
        givenFundings(funding(50, "2023-01-01",
            List.of(attribution(PERSON_ID, 1, 100.0, null)), List.of()));

        // when
        var result = fundingAttributionLookup.findForPerson(PERSON_ID);

        // then
        assertTrue(result.isEmpty());
    }

    @Test
    public void shouldAttributeUnitAndSubUnitPartsToOrganisationUnit() throws IOException {
        // given
        givenFundings(funding(50, "2023-01-01", List.of(),
            List.of(unitPart(1, 100.0, "EUR", UNIT_A),
                unitPart(2, 50.0, "EUR", SUB_UNIT_OF_A),
                unitPart(3, 400.0, "EUR", UNIT_B))));

        // when
        var result = fundingAttributionLookup.findForOrganisationUnit(UNIT_A);

        // then
        assertEquals(List.of(1, 2), partIds(result));
    }

    @Test
    @SuppressWarnings("unchecked")
    public void shouldNotSearchForOrganisationUnitWithoutHierarchy() throws IOException {
        // given
        when(organisationUnitService.getOrganisationUnitIdsFromSubHierarchy(99))
            .thenReturn(List.of());

        // when
        var result = fundingAttributionLookup.findForOrganisationUnit(99);

        // then
        assertTrue(result.isEmpty());
        verify(elasticsearchClient, never()).search(any(Function.class), eq(ObjectNode.class));
    }

    @Test
    @SuppressWarnings("unchecked")
    public void shouldHidePartsOfHiddenProjectsForAnonymousRequest() throws IOException {
        // given
        RequestContextHolder.setRequestAttributes(
            new ServletRequestAttributes(new MockHttpServletRequest()));
        var fundings = response(funding(50, "2023-01-01", List.of(),
            List.of(unitPart(1, 100.0, "EUR", UNIT_A))));
        var visibleProjects = response();
        when(elasticsearchClient.search(any(Function.class), eq(ObjectNode.class)))
            .thenReturn(fundings, visibleProjects);

        // when
        var result = fundingAttributionLookup.findForOrganisationUnit(UNIT_A);

        // then
        assertTrue(result.isEmpty());
    }

    @Test
    @SuppressWarnings("unchecked")
    public void shouldKeepPartsOfVisibleProjectsForAnonymousRequest() throws IOException {
        // given
        RequestContextHolder.setRequestAttributes(
            new ServletRequestAttributes(new MockHttpServletRequest()));
        var fundings = response(funding(50, "2023-01-01", List.of(),
            List.of(unitPart(1, 100.0, "EUR", UNIT_A))));
        var visibleProjects = response(visibleProject(PROJECT_ID));
        when(elasticsearchClient.search(any(Function.class), eq(ObjectNode.class)))
            .thenReturn(fundings, visibleProjects);

        // when
        var result = fundingAttributionLookup.findForOrganisationUnit(UNIT_A);

        // then
        assertEquals(List.of(1), partIds(result));
    }

    @Test
    @SuppressWarnings("unchecked")
    public void shouldReturnNothingWhenSearchFails() throws IOException {
        // given
        when(elasticsearchClient.search(any(Function.class), eq(ObjectNode.class)))
            .thenThrow(new IOException("down"));

        // when
        var result = fundingAttributionLookup.findForPerson(PERSON_ID);

        // then
        assertTrue(result.isEmpty());
    }

    @Test
    public void shouldBuildDrillDownRowsSortedByCurrencyAndAmount() {
        // given
        var funding = new Funding();
        var smallPart = new FundingPart();
        smallPart.setId(1);
        smallPart.setFunding(funding);
        var largePart = new FundingPart();
        largePart.setId(2);
        largePart.setFunding(funding);
        var project = new Project();
        project.setId(PROJECT_ID);

        when(fundingPartRepository.findAllById(any())).thenReturn(List.of(smallPart, largePart));
        when(projectRepository.findAllById(any())).thenReturn(List.of(project));

        var parts = List.of(
            new FundingPartAttributionDTO(1, 50, PROJECT_ID, LocalDate.of(2023, 1, 1), 100.0,
                "EUR"),
            new FundingPartAttributionDTO(2, 50, PROJECT_ID, LocalDate.of(2023, 1, 1), 900.0,
                "EUR"));

        // when
        var result = fundingAttributionLookup.findDrillDownRows(parts);

        // then
        assertEquals(List.of(2, 1),
            result.stream().map(FundingDrillDownRowDTO::fundingPartId).toList());
        assertEquals(PROJECT_ID, result.getFirst().projectId());
    }

    @Test
    public void shouldReturnNoDrillDownRowsForNoParts() {
        // when
        var result = fundingAttributionLookup.findDrillDownRows(List.of());

        // then
        assertTrue(result.isEmpty());
        verify(fundingPartRepository, never()).findAllById(any());
    }
}
