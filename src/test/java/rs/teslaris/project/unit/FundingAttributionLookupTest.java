package rs.teslaris.project.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;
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
import rs.teslaris.core.dto.person.InvolvementPeriodDTO;
import rs.teslaris.core.model.person.InvolvementType;
import rs.teslaris.core.model.project.PersonProjectContributionType;
import rs.teslaris.core.model.project.PersonProjectInvestigationRole;
import rs.teslaris.core.repository.person.InvolvementRepository;
import rs.teslaris.core.service.interfaces.institution.OrganisationUnitService;
import rs.teslaris.project.dto.funding.OrganisationUnitFundingPartDTO;
import rs.teslaris.project.dto.funding.PrincipalInvestigatorInstitutionDTO;
import rs.teslaris.project.model.funding.Funding;
import rs.teslaris.project.model.funding.FundingPart;
import rs.teslaris.project.model.project.Project;
import rs.teslaris.project.repository.funding.FundingPartRepository;
import rs.teslaris.project.repository.project.PersonProjectContributionRepository;
import rs.teslaris.project.repository.project.ProjectRepository;
import rs.teslaris.project.service.impl.funding.FundingAttributionLookupImpl;

@SpringBootTest
public class FundingAttributionLookupTest {

    private static final Integer PERSON_ID = 1;

    private static final Integer PROJECT_ID = 100;

    private static final Integer UNIT_A = 10;

    private static final Integer UNIT_B = 20;

    private static final Integer SUB_UNIT_OF_A = 11;

    @Mock
    private FundingPartRepository fundingPartRepository;

    @Mock
    private PersonProjectContributionRepository personProjectContributionRepository;

    @Mock
    private InvolvementRepository involvementRepository;

    @Mock
    private ProjectRepository projectRepository;

    @Mock
    private OrganisationUnitService organisationUnitService;

    @InjectMocks
    private FundingAttributionLookupImpl fundingAttributionLookup;


    private static OrganisationUnitFundingPartDTO organisationUnitPart(Integer partId,
                                                                       String dateFrom,
                                                                       Double amount,
                                                                       Integer unitId) {
        return new OrganisationUnitFundingPartDTO(partId, 50, PROJECT_ID,
            LocalDate.parse(dateFrom), amount, "EUR", unitId);
    }

    private static List<Integer> partIds(List<FundingPartAttributionDTO> parts) {
        return parts.stream().map(FundingPartAttributionDTO::fundingPartId).toList();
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

    private void givenInvestigatorContribution(Integer institutionId) {
        when(personProjectContributionRepository.findContributionInstitutions(eq(PERSON_ID),
            anyCollection(), eq(true))).thenReturn(
            List.of(new PrincipalInvestigatorInstitutionDTO(1, PROJECT_ID, institutionId)));
    }

    private void givenOrganisationUnitParts(OrganisationUnitFundingPartDTO... parts) {
        when(fundingPartRepository.findOrganisationUnitPartsForProjects(Set.of(PROJECT_ID), true))
            .thenReturn(List.of(parts));
    }

    @Test
    public void shouldAttributeOnlyShareOfInvestigatorUnit() {
        // given
        givenInvestigatorContribution(UNIT_A);
        givenOrganisationUnitParts(
            organisationUnitPart(1, "2023-01-01", 100000.0, UNIT_A),
            organisationUnitPart(2, "2023-01-01", 400000.0, UNIT_B));

        // when
        var result = fundingAttributionLookup.findForPerson(PERSON_ID);

        // then
        assertEquals(List.of(1), partIds(result));
        assertEquals(100000.0, result.getFirst().amount());
    }

    @Test
    public void shouldAskOnlyForPrincipalAndCoPrincipalInvestigatorContributions() {
        // when
        var result = fundingAttributionLookup.findForPerson(PERSON_ID);

        // then
        assertTrue(result.isEmpty());
        verify(personProjectContributionRepository).findContributionInstitutions(eq(PERSON_ID),
            argThat(types -> types.size() == 2 &&
                types.contains(PersonProjectContributionType.PRINCIPLE_INVESTIGATOR) &&
                types.contains(PersonProjectContributionType.CO_PRINCIPLE_INVESTIGATOR)),
            eq(true));
        verify(fundingPartRepository, never()).findOrganisationUnitPartsForProjects(any(),
            anyBoolean());
    }

    @Test
    public void shouldMatchPartsOfSubUnitsOfInstitution() {
        // given
        givenInvestigatorContribution(UNIT_A);
        givenOrganisationUnitParts(organisationUnitPart(1, "2023-01-01", 100.0, SUB_UNIT_OF_A));

        // when
        var result = fundingAttributionLookup.findForPerson(PERSON_ID);

        // then
        assertEquals(List.of(1), partIds(result));
    }

    @Test
    public void shouldNotMatchPartsOfSuperUnitOfInstitution() {
        // given
        givenInvestigatorContribution(SUB_UNIT_OF_A);
        givenOrganisationUnitParts(organisationUnitPart(1, "2023-01-01", 100.0, UNIT_A));

        // when
        var result = fundingAttributionLookup.findForPerson(PERSON_ID);

        // then
        assertTrue(result.isEmpty());
    }

    @Test
    public void shouldUseEmploymentValidOnFundingStartWhenInstitutionIsMissing() {
        // given
        givenInvestigatorContribution(null);
        givenOrganisationUnitParts(
            organisationUnitPart(1, "2023-01-01", 100.0, UNIT_A),
            organisationUnitPart(2, "2027-01-01", 200.0, UNIT_A));
        when(involvementRepository.findInvolvementPeriods(PERSON_ID,
            Set.of(InvolvementType.EMPLOYED_AT, InvolvementType.HIRED_BY))).thenReturn(
            List.of(new InvolvementPeriodDTO(UNIT_A, LocalDate.of(2020, 1, 1),
                LocalDate.of(2025, 12, 31))));

        // when
        var result = fundingAttributionLookup.findForPerson(PERSON_ID);

        // then
        assertEquals(List.of(1), partIds(result));
    }

    @Test
    public void shouldAttributeNothingWithoutInstitutionOrValidEmployment() {
        // given
        givenInvestigatorContribution(null);
        givenOrganisationUnitParts(organisationUnitPart(1, "2023-01-01", 100.0, UNIT_A));
        when(involvementRepository.findInvolvementPeriods(eq(PERSON_ID), anyCollection()))
            .thenReturn(List.of(new InvolvementPeriodDTO(UNIT_A, LocalDate.of(2010, 1, 1),
                LocalDate.of(2015, 12, 31))));

        // when
        var result = fundingAttributionLookup.findForPerson(PERSON_ID);

        // then
        assertTrue(result.isEmpty());
    }

    @Test
    public void shouldNotLoadEmploymentsWhenInstitutionIsPresent() {
        // given
        givenInvestigatorContribution(UNIT_A);
        givenOrganisationUnitParts(organisationUnitPart(1, "2023-01-01", 100.0, UNIT_A));

        // when
        fundingAttributionLookup.findForPerson(PERSON_ID);

        // then
        verify(involvementRepository, never()).findInvolvementPeriods(any(), any());
    }

    @Test
    public void shouldAddDirectPartsOnceAndExcludeOtherRole() {
        // given
        givenInvestigatorContribution(UNIT_A);
        givenOrganisationUnitParts(organisationUnitPart(1, "2023-01-01", 100.0, UNIT_A));
        when(fundingPartRepository.findDirectAttributionsForPerson(PERSON_ID,
            PersonProjectInvestigationRole.OTHER, true)).thenReturn(List.of(
            new FundingPartAttributionDTO(1, 50, PROJECT_ID, LocalDate.of(2023, 1, 1), 100.0,
                "EUR"),
            new FundingPartAttributionDTO(9, 51, PROJECT_ID, LocalDate.of(2024, 1, 1), 70.0,
                "EUR")));

        // when
        var result = fundingAttributionLookup.findForPerson(PERSON_ID);

        // then
        assertEquals(List.of(1, 9), partIds(result));
    }

    @Test
    public void shouldExcludeHiddenDataForAnonymousRequest() {
        // given
        RequestContextHolder.setRequestAttributes(
            new ServletRequestAttributes(new MockHttpServletRequest()));

        // when
        fundingAttributionLookup.findForPerson(PERSON_ID);

        // then
        verify(personProjectContributionRepository).findContributionInstitutions(eq(PERSON_ID),
            anyCollection(), eq(false));
        verify(fundingPartRepository).findDirectAttributionsForPerson(PERSON_ID,
            PersonProjectInvestigationRole.OTHER, false);
    }

    @Test
    public void shouldIncludeSubUnitsOfOrganisationUnit() {
        // given
        var parts = List.of(new FundingPartAttributionDTO(1, 50, PROJECT_ID,
            LocalDate.of(2023, 1, 1), 100.0, "EUR"));
        when(fundingPartRepository.findAttributionsForOrganisationUnits(
            List.of(UNIT_A, SUB_UNIT_OF_A), true)).thenReturn(parts);

        // when
        var result = fundingAttributionLookup.findForOrganisationUnit(UNIT_A);

        // then
        assertEquals(parts, result);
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
