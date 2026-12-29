package rs.teslaris.core.unit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import rs.teslaris.core.model.commontypes.FlexibleDate;
import rs.teslaris.core.model.institution.OrganisationUnit;
import rs.teslaris.core.model.person.Employment;
import rs.teslaris.core.model.person.InvolvementType;
import rs.teslaris.core.repository.person.InvolvementRepository;
import rs.teslaris.core.service.interfaces.institution.OrganisationUnitService;
import rs.teslaris.core.util.institution.OrganisationUnitAssociationCalculator;
import rs.teslaris.core.util.institution.OrganisationUnitAssociationCalculator.Contribution;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class OrganisationUnitAssociationCalculatorTest {

    private static final int PERSON_ID = 1;

    @Mock
    private InvolvementRepository involvementRepository;

    @Mock
    private OrganisationUnitService organisationUnitService;

    @InjectMocks
    private OrganisationUnitAssociationCalculator calculator;


    private static Employment employment(Integer organisationUnitId, String dateFrom,
                                         String dateTo) {
        var organisationUnit = new OrganisationUnit();
        organisationUnit.setId(organisationUnitId);

        var employment = new Employment();
        employment.setOrganisationUnit(organisationUnit);
        employment.setInvolvementType(InvolvementType.EMPLOYED_AT);
        employment.setDateFrom(date(dateFrom));
        employment.setDateTo(date(dateTo));
        return employment;
    }

    private static Contribution contribution(String dateFrom, String dateTo) {
        return new Contribution(PERSON_ID, Set.of(), date(dateFrom), date(dateTo));
    }

    private static FlexibleDate date(String value) {
        return value == null ? null : new FlexibleDate(LocalDate.parse(value));
    }

    @BeforeEach
    void setUp() {
        when(organisationUnitService.getSuperOUsHierarchyRecursive(anyInt()))
            .thenReturn(List.of());
    }

    @Test
    void shouldAddSuperHierarchyToDirectOrganisationUnits() {
        // given
        when(organisationUnitService.getSuperOUsHierarchyRecursive(10)).thenReturn(List.of(1));

        // when
        var result = calculator.calculate(List.of(10), List.of(), null, null);

        // then
        assertThat(result.direct()).containsExactlyInAnyOrder(10, 1);
        assertThat(result.specified()).isEmpty();
        assertThat(result.employmentDuringContribution()).isEmpty();
        assertThat(result.currentEmployment()).isEmpty();
    }

    @Test
    void shouldCollectSpecifiedAffiliationsWithoutSuperHierarchy() {
        // given
        when(organisationUnitService.getSuperOUsHierarchyRecursive(20)).thenReturn(List.of(2));
        var contributions = List.of(new Contribution(null, Set.of(20), null, null));

        // when
        var result = calculator.calculate(List.of(), contributions, null, null);

        // then
        assertThat(result.specified()).containsExactly(20);
        verify(involvementRepository, never()).findEmploymentsForPerson(anyInt());
    }

    @Test
    void shouldAssociateEmploymentOverlappingContributionPeriod() {
        // given
        when(involvementRepository.findEmploymentsForPerson(PERSON_ID))
            .thenReturn(List.of(employment(30, "2018-01-01", "2021-06-30")));
        when(organisationUnitService.getSuperOUsHierarchyRecursive(30)).thenReturn(List.of(3));

        // when
        var result = calculator.calculate(List.of(),
            List.of(contribution("2021-01-01", "2023-12-31")), null, null);

        // then
        assertThat(result.employmentDuringContribution()).containsExactlyInAnyOrder(30, 3);
        assertThat(result.currentEmployment()).isEmpty();
    }

    @Test
    void shouldTreatPartialEmploymentEndAsEndOfThatPeriod() {
        // given
        var employment = employment(30, null, null);
        employment.setDateFrom(new FlexibleDate(2019));
        employment.setDateTo(new FlexibleDate(2021));
        when(involvementRepository.findEmploymentsForPerson(PERSON_ID))
            .thenReturn(List.of(employment));

        // when
        var during = calculator.calculate(List.of(),
            List.of(contribution("2021-06-01", null)), null, null);
        var after = calculator.calculate(List.of(),
            List.of(contribution("2022-01-01", null)), null, null);

        // then
        assertThat(during.employmentDuringContribution()).containsExactly(30);
        assertThat(after.employmentDuringContribution()).isEmpty();
    }

    @Test
    void shouldNotAssociateEmploymentEndedBeforeContributionStarted() {
        // given
        when(involvementRepository.findEmploymentsForPerson(PERSON_ID))
            .thenReturn(List.of(employment(30, "2010-01-01", "2012-12-31")));

        // when
        var result = calculator.calculate(List.of(),
            List.of(contribution("2020-01-01", "2022-12-31")), null, null);

        // then
        assertThat(result.employmentDuringContribution()).isEmpty();
    }

    @Test
    void shouldNotAssociateEmploymentStartedAfterContributionEnded() {
        // given
        when(involvementRepository.findEmploymentsForPerson(PERSON_ID))
            .thenReturn(List.of(employment(30, "2024-01-01", null)));

        // when
        var result = calculator.calculate(List.of(),
            List.of(contribution("2020-01-01", "2022-12-31")), null, null);

        // then
        assertThat(result.employmentDuringContribution()).isEmpty();
        assertThat(result.currentEmployment()).containsExactly(30);
    }

    @Test
    void shouldTreatMissingEndDatesAsOngoing() {
        // given
        when(involvementRepository.findEmploymentsForPerson(PERSON_ID))
            .thenReturn(List.of(employment(30, "2015-01-01", null)));

        // when
        var result = calculator.calculate(List.of(),
            List.of(contribution("2023-01-01", null)), null, null);

        // then
        assertThat(result.employmentDuringContribution()).containsExactly(30);
        assertThat(result.currentEmployment()).containsExactly(30);
    }

    @Test
    void shouldUseFallbackPeriodWhenContributionDatesAreMissing() {
        // given
        when(involvementRepository.findEmploymentsForPerson(PERSON_ID))
            .thenReturn(List.of(employment(30, "2019-01-01", "2020-12-31")));

        // when
        var result = calculator.calculate(List.of(), List.of(contribution(null, null)),
            date("2020-01-01"), date("2022-12-31"));

        // then
        assertThat(result.employmentDuringContribution()).containsExactly(30);
    }

    @Test
    void shouldNotAssociateDuringContributionWhenPeriodIsUnknown() {
        // given
        when(involvementRepository.findEmploymentsForPerson(PERSON_ID))
            .thenReturn(List.of(employment(30, "2019-01-01", null)));

        // when
        var result = calculator.calculate(List.of(), List.of(contribution(null, null)),
            null, null);

        // then
        assertThat(result.employmentDuringContribution()).isEmpty();
        assertThat(result.currentEmployment()).containsExactly(30);
    }

    @Test
    void shouldNotAssociateDuringContributionWhenEmploymentStartIsUnknown() {
        // given
        when(involvementRepository.findEmploymentsForPerson(PERSON_ID))
            .thenReturn(List.of(employment(30, null, "2021-12-31")));

        // when
        var result = calculator.calculate(List.of(),
            List.of(contribution("2020-01-01", "2022-12-31")), null, null);

        // then
        assertThat(result.employmentDuringContribution()).isEmpty();
        assertThat(result.currentEmployment()).isEmpty();
    }

    @Test
    void shouldAssociateAlumniOnlyThroughEmploymentDuringContribution() {
        // given
        when(involvementRepository.findEmploymentsForPerson(PERSON_ID))
            .thenReturn(List.of(employment(30, "2016-01-01", "2019-12-31")));

        // when
        var result = calculator.calculate(List.of(),
            List.of(contribution("2018-01-01", "2018-12-31")), null, null);

        // then
        assertThat(result.employmentDuringContribution()).containsExactly(30);
        assertThat(result.currentEmployment()).isEmpty();
    }

    @Test
    void shouldTreatEmploymentEndingInFutureAsCurrent() {
        // given
        var futureEnd = LocalDate.now().plusYears(1).toString();
        when(involvementRepository.findEmploymentsForPerson(PERSON_ID))
            .thenReturn(List.of(employment(30, "2020-01-01", futureEnd)));

        // when
        var result = calculator.calculate(List.of(), List.of(contribution(null, null)),
            null, null);

        // then
        assertThat(result.currentEmployment()).containsExactly(30);
    }

    @Test
    void shouldIgnoreInvolvementsOtherThanEmployment() {
        // given
        var hiredBy = employment(30, "2015-01-01", null);
        hiredBy.setInvolvementType(InvolvementType.HIRED_BY);
        when(involvementRepository.findEmploymentsForPerson(PERSON_ID))
            .thenReturn(List.of(hiredBy));

        // when
        var result = calculator.calculate(List.of(),
            List.of(contribution("2020-01-01", null)), null, null);

        // then
        assertThat(result.employmentDuringContribution()).isEmpty();
        assertThat(result.currentEmployment()).isEmpty();
    }

    @Test
    void shouldSkipExternalContributorsWithoutPerson() {
        // given
        var contributions = List.of(new Contribution(-1, Set.of(), date("2020-01-01"), null));

        // when
        var result = calculator.calculate(List.of(), contributions, null, null);

        // then
        assertThat(result.employmentDuringContribution()).isEmpty();
        verify(involvementRepository, never()).findEmploymentsForPerson(anyInt());
    }

    @Test
    void shouldAssociatePublicationThroughEndedEmploymentCoveringPublicationYear() {
        // given
        when(involvementRepository.findEmploymentsForPerson(PERSON_ID))
            .thenReturn(List.of(employment(30, "2018-03-01", "2020-02-28")));
        when(organisationUnitService.getSuperOUsHierarchyRecursive(30)).thenReturn(List.of(3));
        var contributions = List.of(new Contribution(PERSON_ID, Set.of(), null, null));

        // when
        var result = calculator.calculateForPublication(contributions, 2020);

        // then
        assertThat(result.employmentDuringContribution()).containsExactlyInAnyOrder(30, 3);
        assertThat(result.currentEmployment()).isEmpty();
        assertThat(result.direct()).isEmpty();
    }

    @Test
    void shouldNotAssociatePublicationThroughEmploymentOutsidePublicationYear() {
        // given
        when(involvementRepository.findEmploymentsForPerson(PERSON_ID))
            .thenReturn(List.of(employment(30, "2010-01-01", "2012-12-31")));
        var contributions = List.of(new Contribution(PERSON_ID, Set.of(), null, null));

        // when
        var result = calculator.calculateForPublication(contributions, 2020);

        // then
        assertThat(result.employmentDuringContribution()).isEmpty();
        assertThat(result.currentEmployment()).isEmpty();
    }

    @Test
    void shouldAssociatePublicationThroughOngoingEmploymentWithoutStartDate() {
        // given
        when(involvementRepository.findEmploymentsForPerson(PERSON_ID))
            .thenReturn(List.of(employment(40, null, null)));
        var contributions = List.of(new Contribution(PERSON_ID, Set.of(), null, null));

        // when
        var result = calculator.calculateForPublication(contributions, 2015);

        // then
        assertThat(result.employmentDuringContribution()).containsExactly(40);
        assertThat(result.currentEmployment()).containsExactly(40);
    }

    @Test
    void shouldNotAssociatePublicationThroughOngoingEmploymentStartedAfterPublicationYear() {
        // given
        when(involvementRepository.findEmploymentsForPerson(PERSON_ID))
            .thenReturn(List.of(employment(40, "2022-01-01", null)));
        var contributions = List.of(new Contribution(PERSON_ID, Set.of(), null, null));

        // when
        var result = calculator.calculateForPublication(contributions, 2020);

        // then
        assertThat(result.employmentDuringContribution()).isEmpty();
        assertThat(result.currentEmployment()).containsExactly(40);
    }

    @Test
    void shouldNotAssociatePublicationByYearWhenPublicationYearIsUnknown() {
        // given
        when(involvementRepository.findEmploymentsForPerson(PERSON_ID))
            .thenReturn(List.of(employment(40, null, null)));
        var contributions = List.of(new Contribution(PERSON_ID, Set.of(50), null, null));

        // when
        var result = calculator.calculateForPublication(contributions, -1);

        // then
        assertThat(result.employmentDuringContribution()).isEmpty();
        assertThat(result.currentEmployment()).containsExactly(40);
        assertThat(result.specified()).containsExactly(50);
    }
}
