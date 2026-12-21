package rs.teslaris.project.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.springframework.boot.test.context.SpringBootTest;
import rs.teslaris.core.dto.person.InvolvementPeriodDTO;
import rs.teslaris.core.model.commontypes.Currency;
import rs.teslaris.core.model.commontypes.FlexibleDate;
import rs.teslaris.core.model.commontypes.MonetaryAmount;
import rs.teslaris.core.model.institution.OrganisationUnit;
import rs.teslaris.core.model.person.InvolvementType;
import rs.teslaris.core.model.person.Person;
import rs.teslaris.core.model.project.PersonProjectInvestigationRole;
import rs.teslaris.core.repository.person.InvolvementRepository;
import rs.teslaris.core.service.interfaces.institution.OrganisationUnitService;
import rs.teslaris.project.indexmodel.funding.FundingAttributionIndex;
import rs.teslaris.project.indexmodel.funding.FundingInvestigatorIndex;
import rs.teslaris.project.indexmodel.funding.FundingPartIndex;
import rs.teslaris.project.model.funding.Funding;
import rs.teslaris.project.model.funding.FundingPart;
import rs.teslaris.project.model.project.OrganisationUnitProjectContribution;
import rs.teslaris.project.model.project.PersonProjectContribution;
import rs.teslaris.project.model.project.Project;
import rs.teslaris.project.util.FundingAttributionBuilder;
import rs.teslaris.project.util.ProjectScopeCalculator;

@SpringBootTest
public class FundingAttributionBuilderTest {

    private static final Integer PERSON_ID = 1;

    private static final Integer UNIT_A = 10;

    private static final Integer UNIT_B = 20;

    private static final Integer SUB_UNIT_OF_A = 11;

    private static final Integer PARENT_OF_A = 5;

    @Mock
    private ProjectScopeCalculator projectScopeCalculator;

    @Mock
    private InvolvementRepository involvementRepository;

    @Mock
    private OrganisationUnitService organisationUnitService;

    @InjectMocks
    private FundingAttributionBuilder fundingAttributionBuilder;


    private static FundingPartIndex unitPart(Integer partId, Double amount, String currencyCode,
                                             Integer unitId) {
        return new FundingPartIndex(partId, amount, currencyCode, unitId, null, null,
            new ArrayList<>());
    }

    private static FundingInvestigatorIndex investigator(Integer personId,
                                                         Integer... institutionIds) {
        return new FundingInvestigatorIndex(personId, "PRINCIPLE_INVESTIGATOR",
            List.of(institutionIds));
    }

    private static Funding funding(String dateFrom) {
        var funding = new Funding();
        funding.setId(50);
        funding.setDateFrom(dateFrom == null ? null : FlexibleDate.of(LocalDate.parse(dateFrom)));
        funding.setProject(new Project());
        return funding;
    }

    private static List<Integer> attributedPartIds(List<FundingAttributionIndex> attributions,
                                                   Integer personId) {
        return attributions.stream()
            .filter(attribution -> personId.equals(attribution.getPersonId()))
            .map(FundingAttributionIndex::getFundingPartId)
            .toList();
    }

    @BeforeEach
    public void setUp() {
        when(organisationUnitService.getOrganisationUnitIdsFromSubHierarchy(UNIT_A))
            .thenReturn(List.of(UNIT_A, SUB_UNIT_OF_A));
        when(organisationUnitService.getOrganisationUnitIdsFromSubHierarchy(SUB_UNIT_OF_A))
            .thenReturn(List.of(SUB_UNIT_OF_A));
        when(organisationUnitService.getOrganisationUnitIdsFromSubHierarchy(UNIT_B))
            .thenReturn(List.of(UNIT_B));
        doAnswer(invocation -> {
            Set<Integer> ids = invocation.getArgument(0);
            Integer unitId = invocation.getArgument(1);
            ids.add(unitId);
            if (UNIT_A.equals(unitId)) {
                ids.add(PARENT_OF_A);
            }
            return null;
        }).when(projectScopeCalculator).addWithSuperHierarchy(any(), anyInt());
    }

    @Test
    public void shouldAttributeOnlyShareOfInvestigatorUnit() {
        // given
        var funding = funding("2023-01-01");
        when(projectScopeCalculator.investigators(funding.getProject()))
            .thenReturn(List.of(investigator(PERSON_ID, UNIT_A)));
        var parts = List.of(unitPart(1, 150000.0, "EUR", UNIT_A),
            unitPart(2, 450000.0, "EUR", UNIT_B));

        // when
        var result = fundingAttributionBuilder.attributions(funding, parts);

        // then
        assertEquals(1, result.size());
        assertEquals(PERSON_ID, result.getFirst().getPersonId());
        assertEquals(1, result.getFirst().getFundingPartId());
        assertEquals(150000.0, result.getFirst().getAmount());
        assertEquals("EUR", result.getFirst().getCurrencyCode());
        assertEquals(List.of(UNIT_A, PARENT_OF_A),
            result.getFirst().getOrganisationUnitHierarchyIds());
    }

    @Test
    public void shouldCreditEachInvestigatorOfSameUnitSeparately() {
        // given
        var funding = funding("2023-01-01");
        when(projectScopeCalculator.investigators(funding.getProject()))
            .thenReturn(List.of(investigator(PERSON_ID, UNIT_A), investigator(2, UNIT_A)));

        // when
        var result = fundingAttributionBuilder.attributions(funding,
            List.of(unitPart(1, 150000.0, "EUR", UNIT_A)));

        // then
        assertEquals(List.of(1), attributedPartIds(result, PERSON_ID));
        assertEquals(List.of(1), attributedPartIds(result, 2));
    }

    @Test
    public void shouldMatchPartsOfSubUnitsButNotOfSuperUnits() {
        // given
        var funding = funding("2023-01-01");
        when(projectScopeCalculator.investigators(funding.getProject()))
            .thenReturn(List.of(investigator(PERSON_ID, UNIT_A), investigator(2, SUB_UNIT_OF_A)));
        var parts = List.of(unitPart(1, 100.0, "EUR", SUB_UNIT_OF_A),
            unitPart(2, 200.0, "EUR", UNIT_A));

        // when
        var result = fundingAttributionBuilder.attributions(funding, parts);

        // then
        assertEquals(List.of(1, 2), attributedPartIds(result, PERSON_ID));
        assertEquals(List.of(1), attributedPartIds(result, 2));
    }

    @Test
    public void shouldCountPartOnceWhenTwoContributionsReachIt() {
        // given
        var funding = funding("2023-01-01");
        when(projectScopeCalculator.investigators(funding.getProject()))
            .thenReturn(List.of(investigator(PERSON_ID, UNIT_A),
                investigator(PERSON_ID, SUB_UNIT_OF_A)));

        // when
        var result = fundingAttributionBuilder.attributions(funding,
            List.of(unitPart(1, 100.0, "EUR", SUB_UNIT_OF_A)));

        // then
        assertEquals(1, result.size());
        assertEquals(List.of(UNIT_A, PARENT_OF_A, SUB_UNIT_OF_A),
            result.getFirst().getOrganisationUnitHierarchyIds());
    }

    @Test
    public void shouldUseEmploymentValidOnFundingStartWhenInstitutionIsMissing() {
        // given
        var funding = funding("2023-01-01");
        when(projectScopeCalculator.investigators(funding.getProject()))
            .thenReturn(List.of(investigator(PERSON_ID)));
        when(involvementRepository.findInvolvementPeriods(PERSON_ID,
            Set.of(InvolvementType.EMPLOYED_AT, InvolvementType.HIRED_BY))).thenReturn(List.of(
            new InvolvementPeriodDTO(UNIT_A, new FlexibleDate(2020), new FlexibleDate(2025)),
            new InvolvementPeriodDTO(UNIT_B, new FlexibleDate(2010, 1, 1),
                new FlexibleDate(2015, 12, 31))));
        var parts = List.of(unitPart(1, 100.0, "EUR", UNIT_A),
            unitPart(2, 200.0, "EUR", UNIT_B));

        // when
        var result = fundingAttributionBuilder.attributions(funding, parts);

        // then
        assertEquals(List.of(1), attributedPartIds(result, PERSON_ID));
    }

    @Test
    public void shouldAttributeNothingWithoutInstitutionOrValidEmployment() {
        // given
        var funding = funding("2023-01-01");
        when(projectScopeCalculator.investigators(funding.getProject()))
            .thenReturn(List.of(investigator(PERSON_ID)));
        when(involvementRepository.findInvolvementPeriods(eq(PERSON_ID), anyCollection()))
            .thenReturn(List.of());

        // when
        var result = fundingAttributionBuilder.attributions(funding,
            List.of(unitPart(1, 100.0, "EUR", UNIT_A)));

        // then
        assertTrue(result.isEmpty());
    }

    @Test
    public void shouldNotLoadEmploymentsWhenInstitutionIsPresent() {
        // given
        var funding = funding("2023-01-01");
        when(projectScopeCalculator.investigators(funding.getProject()))
            .thenReturn(List.of(investigator(PERSON_ID, UNIT_A)));

        // when
        fundingAttributionBuilder.attributions(funding,
            List.of(unitPart(1, 100.0, "EUR", UNIT_A)));

        // then
        verify(involvementRepository, never()).findInvolvementPeriods(any(), any());
    }

    @Test
    public void shouldSkipPartsWithoutCurrency() {
        // given
        var funding = funding("2023-01-01");
        when(projectScopeCalculator.investigators(funding.getProject()))
            .thenReturn(List.of(investigator(PERSON_ID, UNIT_A)));

        // when
        var result = fundingAttributionBuilder.attributions(funding,
            List.of(unitPart(1, 100.0, null, UNIT_A)));

        // then
        assertTrue(result.isEmpty());
    }

    @Test
    public void shouldAttributeNothingWithoutProjectOrStartDate() {
        // given
        var withoutDate = funding(null);
        var withoutProject = funding("2023-01-01");
        withoutProject.setProject(null);
        var parts = List.of(unitPart(1, 100.0, "EUR", UNIT_A));

        // when & then
        assertTrue(fundingAttributionBuilder.attributions(withoutDate, parts).isEmpty());
        assertTrue(fundingAttributionBuilder.attributions(withoutProject, parts).isEmpty());
    }

    @Test
    public void shouldAttributeDirectPartsOnlyWithSetRoleOtherThanOther() {
        // given
        var funding = funding("2024-01-01");
        funding.getFundingParts().addAll(List.of(
            directPart(7, 3, PersonProjectInvestigationRole.RESEARCHER),
            directPart(8, 4, PersonProjectInvestigationRole.OTHER),
            directPart(9, 5, null)));
        var parts = List.of(unitPart(7, 70.0, "EUR", null), unitPart(8, 80.0, "EUR", null),
            unitPart(9, 90.0, "EUR", null));

        // when
        var result = fundingAttributionBuilder.attributions(funding, parts);

        // then
        assertEquals(1, result.size());
        assertEquals(3, result.getFirst().getPersonId());
        assertEquals(7, result.getFirst().getFundingPartId());
        assertEquals(List.of(UNIT_A, PARENT_OF_A),
            result.getFirst().getOrganisationUnitHierarchyIds());
    }

    @Test
    public void shouldIndexPartsWithHierarchyAndSkipDeletedOnes() {
        // given
        var currency = new Currency();
        currency.setCode("EUR");
        var unit = new OrganisationUnit();
        unit.setId(UNIT_A);
        var unitContribution = new OrganisationUnitProjectContribution();
        unitContribution.setOrganisationUnit(unit);

        var part = new FundingPart();
        part.setId(1);
        part.setAmount(new MonetaryAmount(100000, currency));
        part.setOrganisationUnitContribution(unitContribution);
        var deletedPart = new FundingPart();
        deletedPart.setId(2);
        deletedPart.setDeleted(true);

        var funding = funding("2023-01-01");
        funding.getFundingParts().addAll(List.of(part, deletedPart));

        // when
        var result = fundingAttributionBuilder.parts(funding);

        // then
        assertEquals(1, result.size());
        assertEquals(100000.0, result.getFirst().getAmount());
        assertEquals("EUR", result.getFirst().getCurrencyCode());
        assertEquals(UNIT_A, result.getFirst().getOrganisationUnitId());
        assertEquals(List.of(UNIT_A, PARENT_OF_A),
            result.getFirst().getOrganisationUnitHierarchyIds());
    }

    private FundingPart directPart(Integer partId, Integer personId,
                                   PersonProjectInvestigationRole role) {
        var person = new Person();
        person.setId(personId);
        var institution = new OrganisationUnit();
        institution.setId(UNIT_A);

        var contribution = new PersonProjectContribution();
        contribution.setPerson(person);
        contribution.setInvestigationRole(role);
        contribution.getInstitutions().add(institution);

        var part = new FundingPart();
        part.setId(partId);
        part.setPersonContribution(contribution);
        return part;
    }
}
