package rs.teslaris.project.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.springframework.boot.test.context.SpringBootTest;
import rs.teslaris.core.dto.commontypes.FlexibleDateDTO;
import rs.teslaris.core.dto.project.OrganisationUnitProjectContributionDTO;
import rs.teslaris.core.dto.project.PersonProjectContributionDTO;
import rs.teslaris.core.dto.project.ProjectDTO;
import rs.teslaris.core.model.commontypes.FlexibleDate;
import rs.teslaris.core.model.institution.OrganisationUnit;
import rs.teslaris.core.model.person.Employment;
import rs.teslaris.core.model.person.InvolvementType;
import rs.teslaris.core.model.person.Person;
import rs.teslaris.core.model.project.PersonProjectContributionType;
import rs.teslaris.core.repository.person.InvolvementRepository;
import rs.teslaris.core.service.interfaces.institution.OrganisationUnitService;
import rs.teslaris.core.util.institution.OrganisationUnitAssociationCalculator;
import rs.teslaris.core.util.institution.OrganisationUnitAssociationCalculator.Contribution;
import rs.teslaris.project.model.funding.Funding;
import rs.teslaris.project.model.project.OrganisationUnitProjectContribution;
import rs.teslaris.project.model.project.PersonProjectContribution;
import rs.teslaris.project.model.project.Project;
import rs.teslaris.project.util.ProjectScopeCalculator;

@SpringBootTest
public class ProjectScopeCalculatorTest {

    @Mock
    private InvolvementRepository involvementRepository;

    @Mock
    private OrganisationUnitService organisationUnitService;

    @Mock
    private OrganisationUnitAssociationCalculator organisationUnitAssociationCalculator;

    @InjectMocks
    private ProjectScopeCalculator projectScopeCalculator;


    private OrganisationUnit organisationUnit(Integer id) {
        var organisationUnit = new OrganisationUnit();
        organisationUnit.setId(id);
        return organisationUnit;
    }

    private PersonProjectContribution personContribution(Integer personId) {
        var contribution = new PersonProjectContribution();

        if (personId != null) {
            var person = new Person();
            person.setId(personId);
            contribution.setPerson(person);
        }

        return contribution;
    }

    private OrganisationUnitProjectContribution organisationContribution(Integer unitId) {
        var contribution = new OrganisationUnitProjectContribution();

        if (unitId != null) {
            contribution.setOrganisationUnit(organisationUnit(unitId));
        }

        return contribution;
    }

    private Funding funding(Integer funderId) {
        var funding = new Funding();

        if (funderId != null) {
            funding.setFunder(organisationUnit(funderId));
        }

        return funding;
    }

    @Test
    public void shouldAnswerWithSystemContributorsOnly() {
        // given
        var project = new Project();
        project.getPersons().addAll(List.of(personContribution(11), personContribution(null)));
        project.getOrganisations()
            .addAll(List.of(organisationContribution(22), organisationContribution(null)));

        when(organisationUnitService.getSuperOUsHierarchyRecursive(anyInt()))
            .thenReturn(Collections.emptyList());
        when(involvementRepository.findEmploymentsForPerson(11))
            .thenReturn(Collections.emptyList());

        // when
        var personIds = projectScopeCalculator.personIds(project);
        var organisationUnitIds = projectScopeCalculator.organisationUnitIds(project);

        // then
        assertEquals(List.of(11), personIds);
        assertEquals(List.of(22), organisationUnitIds);
    }

    @Test
    public void shouldAddTheInstitutionsThatEmployTheContributors() {
        // given
        var project = new Project();
        project.getPersons().add(personContribution(11));

        var employment = new Employment();
        employment.setInvolvementType(InvolvementType.EMPLOYED_AT);
        employment.setOrganisationUnit(organisationUnit(33));

        var otherInvolvement = new Employment();
        otherInvolvement.setInvolvementType(InvolvementType.HIRED_BY);
        otherInvolvement.setOrganisationUnit(organisationUnit(44));

        when(involvementRepository.findEmploymentsForPerson(11))
            .thenReturn(List.of(employment, otherInvolvement));
        when(organisationUnitService.getSuperOUsHierarchyRecursive(anyInt()))
            .thenReturn(Collections.emptyList());

        // when
        var organisationUnitIds = projectScopeCalculator.organisationUnitIds(project);

        // then
        assertEquals(List.of(33), organisationUnitIds);
    }

    @Test
    public void shouldAddTheFundersOfTheProjectsFundings() {
        // given
        var project = new Project();
        project.getFunding().addAll(List.of(funding(55), funding(null)));

        when(organisationUnitService.getSuperOUsHierarchyRecursive(anyInt()))
            .thenReturn(Collections.emptyList());

        // when
        var organisationUnitIds = projectScopeCalculator.organisationUnitIds(project);

        // then
        assertEquals(List.of(55), organisationUnitIds);
    }

    @Test
    public void shouldAnswerWithEveryInstitutionsSuperHierarchy() {
        // given
        var project = new Project();
        project.getOrganisations().add(organisationContribution(22));

        when(organisationUnitService.getSuperOUsHierarchyRecursive(22))
            .thenReturn(List.of(222, 2222));

        // when
        var organisationUnitIds = projectScopeCalculator.organisationUnitIds(project);

        // then
        assertEquals(3, organisationUnitIds.size());
        assertTrue(organisationUnitIds.containsAll(List.of(22, 222, 2222)));
    }

    @Test
    public void shouldNotRepeatAnInstitutionReachedTwice() {
        // given a unit that is both a consortium member and a funder
        var project = new Project();
        project.getOrganisations().add(organisationContribution(22));
        project.getFunding().add(funding(22));

        when(organisationUnitService.getSuperOUsHierarchyRecursive(22))
            .thenReturn(Collections.emptyList());

        // when
        var organisationUnitIds = projectScopeCalculator.organisationUnitIds(project);

        // then
        assertEquals(List.of(22), organisationUnitIds);
    }

    @SuppressWarnings("unchecked")
    @Test
    public void shouldPassContributionsAndProjectPeriodToAssociationCalculator() {
        // given
        var project = new Project();
        project.setDateFrom(new FlexibleDate(2020, 1, 1));
        project.setDateTo(new FlexibleDate(2022, 12, 31));
        project.getOrganisations().add(organisationContribution(22));
        project.getOrganisations().add(organisationContribution(null));

        var contribution = personContribution(11);
        contribution.getInstitutions().add(organisationUnit(33));
        contribution.setDateFrom(new FlexibleDate(2021, 1, 1));
        project.getPersons().add(contribution);

        // when
        projectScopeCalculator.association(project);

        // then
        var directIds = ArgumentCaptor.forClass(Collection.class);
        var contributions = ArgumentCaptor.forClass(Collection.class);
        verify(organisationUnitAssociationCalculator).calculate(directIds.capture(),
            contributions.capture(), eq(new FlexibleDate(2020, 1, 1)),
            eq(new FlexibleDate(2022, 12, 31)));
        assertEquals(List.of(22), List.copyOf(directIds.getValue()));
        assertEquals(List.of(new Contribution(11, Set.of(33), new FlexibleDate(2021, 1, 1), null)),
            List.copyOf(contributions.getValue()));
    }

    @Test
    public void shouldPassDTOContributionsAndProjectPeriodToAssociationCalculator() {
        // given
        var projectDTO = new ProjectDTO();
        projectDTO.setDateFrom(new FlexibleDateDTO(2020, 1, 1, null));

        var organisation = new OrganisationUnitProjectContributionDTO();
        organisation.setOrganisationUnitId(22);
        projectDTO.getOrganisations().add(organisation);
        projectDTO.getOrganisations().add(new OrganisationUnitProjectContributionDTO());

        var contribution = new PersonProjectContributionDTO();
        contribution.setPersonId(11);
        contribution.setInstitutionIds(List.of(33));
        contribution.setDateTo(new FlexibleDateDTO(2021, 6, 30, null));
        projectDTO.getPersons().add(contribution);

        var external = new PersonProjectContributionDTO();
        projectDTO.getPersons().add(external);

        // when
        projectScopeCalculator.association(projectDTO);

        // then
        var directIds = ArgumentCaptor.forClass(Collection.class);
        var contributions = ArgumentCaptor.forClass(Collection.class);
        verify(organisationUnitAssociationCalculator).calculate(directIds.capture(),
            contributions.capture(), eq(new FlexibleDate(2020, 1, 1)), eq(null));
        assertEquals(List.of(22), List.copyOf(directIds.getValue()));
        assertEquals(List.of(
                new Contribution(11, Set.of(33), null, new FlexibleDate(2021, 6, 30)),
                new Contribution(null, Set.of(), null, null)),
            List.copyOf(contributions.getValue()));
    }

    @Test
    public void shouldIndexEffectiveParticipationPeriods() {
        // given
        var project = new Project();
        project.setDateFrom(FlexibleDate.of(LocalDate.of(2022, 1, 1)));
        project.setDateTo(FlexibleDate.of(LocalDate.of(2024, 12, 31)));

        var person = personContribution(1);
        person.setDateFrom(new FlexibleDate(2021, 6, 1));
        person.setDateTo(new FlexibleDate(2023, 12, 31));
        project.getPersons().add(person);

        var organisation = organisationContribution(5);
        organisation.setDateFrom(new FlexibleDate(2023, 1, 1));
        project.getOrganisations().add(organisation);

        // when
        var participations = projectScopeCalculator.participations(project);

        // then
        assertEquals(2, participations.size());
        var personParticipation = participations.stream()
            .filter(participation -> participation.getPersonId() != null).findFirst().get();
        assertEquals(1, personParticipation.getPersonId());
        assertEquals(LocalDate.of(2022, 1, 1), personParticipation.getDateFrom());
        assertEquals(LocalDate.of(2023, 12, 31), personParticipation.getDateTo());

        var organisationParticipation = participations.stream()
            .filter(participation -> participation.getOrganisationUnitId() != null).findFirst()
            .get();
        assertEquals(5, organisationParticipation.getOrganisationUnitId());
        assertEquals(LocalDate.of(2023, 1, 1), organisationParticipation.getDateFrom());
        assertEquals(LocalDate.of(2024, 12, 31), organisationParticipation.getDateTo());
    }

    @Test
    public void shouldKeepParticipationOngoingWhenNoEndDateIsKnown() {
        // given
        var project = new Project();
        project.setDateFrom(FlexibleDate.of(LocalDate.of(2022, 1, 1)));
        project.getPersons().add(personContribution(1));

        // when
        var participations = projectScopeCalculator.participations(project);

        // then
        assertEquals(1, participations.size());
        assertEquals(LocalDate.of(2022, 1, 1), participations.getFirst().getDateFrom());
        assertNull(participations.getFirst().getDateTo());
    }

    @Test
    public void shouldIndexNoParticipationsForProjectWithoutStartDate() {
        // given
        var project = new Project();
        project.getPersons().add(personContribution(1));
        project.getOrganisations().add(organisationContribution(5));

        // when
        var participations = projectScopeCalculator.participations(project);

        // then
        assertTrue(participations.isEmpty());
    }

    @Test
    public void shouldSkipExternalAndDeletedContributorsInParticipations() {
        // given
        var project = new Project();
        project.setDateFrom(FlexibleDate.of(LocalDate.of(2022, 1, 1)));
        project.getPersons().add(personContribution(null));
        var deleted = personContribution(2);
        deleted.setDeleted(true);
        project.getPersons().add(deleted);
        project.getOrganisations().add(organisationContribution(null));

        // when
        var participations = projectScopeCalculator.participations(project);

        // then
        assertTrue(participations.isEmpty());
    }

    @Test
    public void shouldIndexOnlyPrincipalAndCoPrincipalInvestigators() {
        // given
        var project = new Project();

        var principal = personContribution(1);
        principal.setContributionType(PersonProjectContributionType.PRINCIPLE_INVESTIGATOR);
        principal.setInstitutions(new HashSet<>(Set.of(organisationUnit(10))));
        project.getPersons().add(principal);

        var coPrincipal = personContribution(2);
        coPrincipal.setContributionType(PersonProjectContributionType.CO_PRINCIPLE_INVESTIGATOR);
        project.getPersons().add(coPrincipal);

        var member = personContribution(3);
        member.setContributionType(PersonProjectContributionType.TEAM_MEMBER);
        project.getPersons().add(member);

        // when
        var investigators = projectScopeCalculator.investigators(project);

        // then
        assertEquals(2, investigators.size());
        var principalIndex = investigators.stream()
            .filter(investigator -> investigator.getPersonId() == 1).findFirst().get();
        assertEquals("PRINCIPLE_INVESTIGATOR", principalIndex.getContributionType());
        assertEquals(List.of(10), principalIndex.getInstitutionIds());
        var coPrincipalIndex = investigators.stream()
            .filter(investigator -> investigator.getPersonId() == 2).findFirst().get();
        assertTrue(coPrincipalIndex.getInstitutionIds().isEmpty());
    }

    @Test
    public void shouldIndexUnitHierarchyOfParticipations() {
        // given
        var project = new Project();
        project.setDateFrom(FlexibleDate.of(LocalDate.of(2022, 1, 1)));

        var person = personContribution(1);
        person.setInstitutions(new HashSet<>(Set.of(organisationUnit(11))));
        project.getPersons().add(person);
        project.getPersons().add(personContribution(2));
        project.getOrganisations().add(organisationContribution(11));

        when(organisationUnitService.getSuperOUsHierarchyRecursive(11)).thenReturn(List.of(10));

        // when
        var participations = projectScopeCalculator.participations(project);

        // then
        var withInstitution = participations.stream()
            .filter(participation -> Integer.valueOf(1).equals(participation.getPersonId()))
            .findFirst().get();
        assertEquals(List.of(11, 10), withInstitution.getOrganisationUnitHierarchyIds());

        var withoutInstitution = participations.stream()
            .filter(participation -> Integer.valueOf(2).equals(participation.getPersonId()))
            .findFirst().get();
        assertTrue(withoutInstitution.getOrganisationUnitHierarchyIds().isEmpty());

        var unit = participations.stream()
            .filter(participation -> participation.getOrganisationUnitId() != null)
            .findFirst().get();
        assertEquals(List.of(11, 10), unit.getOrganisationUnitHierarchyIds());
    }

    @Test
    public void shouldSkipParticipationThatEndsBeforeItStarts() {
        // given
        var project = new Project();
        project.setDateFrom(FlexibleDate.of(LocalDate.of(2022, 1, 1)));
        project.setDateTo(FlexibleDate.of(LocalDate.of(2024, 12, 31)));

        var person = personContribution(1);
        person.setDateTo(new FlexibleDate(2021, 12, 31));
        project.getPersons().add(person);

        // when
        var participations = projectScopeCalculator.participations(project);

        // then
        assertTrue(participations.isEmpty());
    }
}
