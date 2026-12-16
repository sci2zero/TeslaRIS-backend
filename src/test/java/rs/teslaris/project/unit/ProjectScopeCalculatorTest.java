package rs.teslaris.project.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.springframework.boot.test.context.SpringBootTest;
import rs.teslaris.core.dto.project.OrganisationUnitProjectContributionDTO;
import rs.teslaris.core.dto.project.PersonProjectContributionDTO;
import rs.teslaris.core.dto.project.ProjectDTO;
import rs.teslaris.core.model.institution.OrganisationUnit;
import rs.teslaris.core.model.person.Employment;
import rs.teslaris.core.model.person.InvolvementType;
import rs.teslaris.core.model.person.Person;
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
        project.setDateFrom(LocalDate.of(2020, 1, 1));
        project.setDateTo(LocalDate.of(2022, 12, 31));
        project.getOrganisations().add(organisationContribution(22));
        project.getOrganisations().add(organisationContribution(null));

        var contribution = personContribution(11);
        contribution.getInstitutions().add(organisationUnit(33));
        contribution.setDateFrom(LocalDate.of(2021, 1, 1));
        project.getPersons().add(contribution);

        // when
        projectScopeCalculator.association(project);

        // then
        var directIds = ArgumentCaptor.forClass(Collection.class);
        var contributions = ArgumentCaptor.forClass(Collection.class);
        verify(organisationUnitAssociationCalculator).calculate(directIds.capture(),
            contributions.capture(), eq(LocalDate.of(2020, 1, 1)),
            eq(LocalDate.of(2022, 12, 31)));
        assertEquals(List.of(22), List.copyOf(directIds.getValue()));
        assertEquals(List.of(new Contribution(11, Set.of(33), LocalDate.of(2021, 1, 1), null)),
            List.copyOf(contributions.getValue()));
    }

    @Test
    public void shouldPassDTOContributionsAndProjectPeriodToAssociationCalculator() {
        // given
        var projectDTO = new ProjectDTO();
        projectDTO.setDateFrom(LocalDate.of(2020, 1, 1));

        var organisation = new OrganisationUnitProjectContributionDTO();
        organisation.setOrganisationUnitId(22);
        projectDTO.getOrganisations().add(organisation);
        projectDTO.getOrganisations().add(new OrganisationUnitProjectContributionDTO());

        var contribution = new PersonProjectContributionDTO();
        contribution.setPersonId(11);
        contribution.setInstitutionIds(List.of(33));
        contribution.setDateTo(LocalDate.of(2021, 6, 30));
        projectDTO.getPersons().add(contribution);

        var external = new PersonProjectContributionDTO();
        projectDTO.getPersons().add(external);

        // when
        projectScopeCalculator.association(projectDTO);

        // then
        var directIds = ArgumentCaptor.forClass(Collection.class);
        var contributions = ArgumentCaptor.forClass(Collection.class);
        verify(organisationUnitAssociationCalculator).calculate(directIds.capture(),
            contributions.capture(), eq(LocalDate.of(2020, 1, 1)), eq(null));
        assertEquals(List.of(22), List.copyOf(directIds.getValue()));
        assertEquals(List.of(
                new Contribution(11, Set.of(33), null, LocalDate.of(2021, 6, 30)),
                new Contribution(null, Set.of(), null, null)),
            List.copyOf(contributions.getValue()));
    }
}
