package rs.teslaris.project.util;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import rs.teslaris.core.dto.project.OrganisationUnitProjectContributionDTO;
import rs.teslaris.core.dto.project.ProjectDTO;
import rs.teslaris.core.model.document.OrganisationUnitContribution;
import rs.teslaris.core.model.document.PersonContribution;
import rs.teslaris.core.model.institution.OrganisationUnit;
import rs.teslaris.core.model.person.InvolvementType;
import rs.teslaris.core.model.person.Person;
import rs.teslaris.core.repository.person.InvolvementRepository;
import rs.teslaris.core.service.interfaces.institution.OrganisationUnitService;
import rs.teslaris.core.util.institution.OrganisationUnitAssociationCalculator;
import rs.teslaris.core.util.institution.OrganisationUnitAssociationCalculator.Contribution;
import rs.teslaris.core.util.institution.OrganisationUnitAssociationCalculator.OrganisationUnitAssociation;
import rs.teslaris.project.model.funding.Funding;
import rs.teslaris.project.model.funding.FundingApplication;
import rs.teslaris.project.model.project.Project;

/**
 * The persons and institutions a project belongs to, which both the project index and the funding
 * index are scoped by.
 */
@Component
@RequiredArgsConstructor
public class ProjectScopeCalculator {

    private final InvolvementRepository involvementRepository;

    private final OrganisationUnitService organisationUnitService;

    private final OrganisationUnitAssociationCalculator organisationUnitAssociationCalculator;


    public List<Integer> personIds(Project project) {
        return project.getPersons().stream()
            .map(PersonContribution::getPerson)
            .filter(Objects::nonNull)
            .map(Person::getId)
            .toList();
    }

    /**
     * The consortium, the institutions that employ the contributors and the funders, each with its
     * super hierarchy.
     */
    public List<Integer> organisationUnitIds(Project project) {
        var institutionIds = new HashSet<Integer>();

        project.getOrganisations().stream()
            .map(OrganisationUnitContribution::getOrganisationUnit)
            .filter(Objects::nonNull)
            .map(OrganisationUnit::getId)
            .forEach(organisationUnitId -> addWithSuperHierarchy(institutionIds,
                organisationUnitId));

        project.getPersons().stream()
            .map(PersonContribution::getPerson)
            .filter(Objects::nonNull)
            .forEach(person -> involvementRepository.findEmploymentsForPerson(person.getId())
                .stream()
                .filter(employment -> InvolvementType.EMPLOYED_AT.equals(
                    employment.getInvolvementType()))
                .forEach(employment -> addWithSuperHierarchy(institutionIds,
                    employment.getOrganisationUnit().getId())));

        project.getFunding().stream()
            .map(Funding::getFunder)
            .filter(Objects::nonNull)
            .map(OrganisationUnit::getId)
            .forEach(funderId -> addWithSuperHierarchy(institutionIds, funderId));

        project.getFundingApplications().stream()
            .map(FundingApplication::getFunding)
            .filter(Objects::nonNull)
            .map(Funding::getFunder)
            .filter(Objects::nonNull)
            .map(OrganisationUnit::getId)
            .forEach(funderId -> addWithSuperHierarchy(institutionIds, funderId));

        return new ArrayList<>(institutionIds);
    }

    /**
     * The institutions the project is associated with, split by the association criteria. The
     * project period stands in for missing contribution dates.
     */
    public OrganisationUnitAssociation association(Project project) {
        var directOrganisationUnitIds = project.getOrganisations().stream()
            .map(OrganisationUnitContribution::getOrganisationUnit)
            .filter(Objects::nonNull)
            .map(OrganisationUnit::getId)
            .toList();

        var contributions = project.getPersons().stream()
            .map(contribution -> new Contribution(
                Objects.nonNull(contribution.getPerson()) ? contribution.getPerson().getId() :
                    null,
                contribution.getInstitutions().stream()
                    .map(OrganisationUnit::getId)
                    .collect(Collectors.toSet()),
                contribution.getDateFrom(),
                contribution.getDateTo()))
            .toList();

        return organisationUnitAssociationCalculator.calculate(directOrganisationUnitIds,
            contributions, project.getDateFrom(), project.getDateTo());
    }

    public OrganisationUnitAssociation association(ProjectDTO projectDTO) {
        var directOrganisationUnitIds = projectDTO.getOrganisations().stream()
            .map(OrganisationUnitProjectContributionDTO::getOrganisationUnitId)
            .filter(Objects::nonNull)
            .toList();

        var contributions = projectDTO.getPersons().stream()
            .map(contribution -> new Contribution(
                contribution.getPersonId(),
                new HashSet<>(Objects.requireNonNullElse(contribution.getInstitutionIds(),
                    List.<Integer>of())),
                contribution.getDateFrom(),
                contribution.getDateTo()))
            .toList();

        return organisationUnitAssociationCalculator.calculate(directOrganisationUnitIds,
            contributions, projectDTO.getDateFrom(), projectDTO.getDateTo());
    }

    public void addWithSuperHierarchy(Set<Integer> institutionIds, Integer organisationUnitId) {
        institutionIds.add(organisationUnitId);
        institutionIds.addAll(
            organisationUnitService.getSuperOUsHierarchyRecursive(organisationUnitId));
    }
}
