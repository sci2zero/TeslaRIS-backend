package rs.teslaris.project.util;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import rs.teslaris.core.model.commontypes.FlexibleDate;
import rs.teslaris.core.model.document.OrganisationUnitContribution;
import rs.teslaris.core.model.document.PersonContribution;
import rs.teslaris.core.model.institution.OrganisationUnit;
import rs.teslaris.core.model.person.InvolvementType;
import rs.teslaris.core.model.person.Person;
import rs.teslaris.core.model.project.PersonProjectContributionType;
import rs.teslaris.core.repository.person.InvolvementRepository;
import rs.teslaris.core.service.interfaces.institution.OrganisationUnitService;
import rs.teslaris.project.indexmodel.funding.FundingInvestigatorIndex;
import rs.teslaris.project.indexmodel.project.ProjectParticipationIndex;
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

    private static final Set<PersonProjectContributionType> INVESTIGATOR_TYPES = Set.of(
        PersonProjectContributionType.PRINCIPLE_INVESTIGATOR,
        PersonProjectContributionType.CO_PRINCIPLE_INVESTIGATOR);

    private final InvolvementRepository involvementRepository;

    private final OrganisationUnitService organisationUnitService;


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

    public void addWithSuperHierarchy(Set<Integer> institutionIds, Integer organisationUnitId) {
        institutionIds.add(organisationUnitId);
        institutionIds.addAll(
            organisationUnitService.getSuperOUsHierarchyRecursive(organisationUnitId));
    }

    public List<ProjectParticipationIndex> participations(Project project) {
        var participations = new ArrayList<ProjectParticipationIndex>();
        if (Objects.isNull(FlexibleDate.toLocalDate(project.getDateFrom()))) {
            return participations;
        }

        project.getPersons().stream()
            .filter(contribution -> Objects.nonNull(contribution.getPerson()) &&
                !Boolean.TRUE.equals(contribution.getDeleted()))
            .forEach(contribution -> addParticipation(participations, project,
                contribution.getPerson().getId(), null,
                contribution.getInstitutions().stream().map(OrganisationUnit::getId).toList(),
                FlexibleDate.toLocalDate(contribution.getDateFrom()),
                FlexibleDate.toLocalDateEnd(contribution.getDateTo())));

        project.getOrganisations().stream()
            .filter(contribution -> Objects.nonNull(contribution.getOrganisationUnit()) &&
                !Boolean.TRUE.equals(contribution.getDeleted()))
            .forEach(contribution -> addParticipation(participations, project, null,
                contribution.getOrganisationUnit().getId(),
                List.of(contribution.getOrganisationUnit().getId()),
                FlexibleDate.toLocalDate(contribution.getDateFrom()),
                FlexibleDate.toLocalDateEnd(contribution.getDateTo())));

        return participations;
    }

    private void addParticipation(List<ProjectParticipationIndex> participations,
                                  Project project, Integer personId, Integer organisationUnitId,
                                  List<Integer> unitIds, LocalDate contributionFrom,
                                  LocalDate contributionTo) {
        var start = effectiveStart(project, contributionFrom);
        var end = effectiveEnd(project, contributionTo);
        if (Objects.nonNull(end) && end.isBefore(start)) {
            return;
        }

        var hierarchyIds = new LinkedHashSet<Integer>();
        unitIds.forEach(unitId -> addWithSuperHierarchy(hierarchyIds, unitId));

        participations.add(new ProjectParticipationIndex(personId, organisationUnitId, start, end,
            new ArrayList<>(hierarchyIds)));
    }

    public List<FundingInvestigatorIndex> investigators(Project project) {
        return project.getPersons().stream()
            .filter(contribution -> Objects.nonNull(contribution.getPerson()) &&
                !Boolean.TRUE.equals(contribution.getDeleted()) &&
                INVESTIGATOR_TYPES.contains(contribution.getContributionType()))
            .map(contribution -> new FundingInvestigatorIndex(
                contribution.getPerson().getId(),
                contribution.getContributionType().name(),
                contribution.getInstitutions().stream()
                    .map(OrganisationUnit::getId)
                    .toList()))
            .toList();
    }

    private LocalDate effectiveStart(Project project, LocalDate contributionFrom) {
        var projectStart = FlexibleDate.toLocalDate(project.getDateFrom());
        if (Objects.isNull(contributionFrom) || contributionFrom.isBefore(projectStart)) {
            return projectStart;
        }

        return contributionFrom;
    }

    private LocalDate effectiveEnd(Project project, LocalDate contributionTo) {
        var projectEnd = FlexibleDate.toLocalDateEnd(project.getDateTo());
        if (Objects.isNull(projectEnd)) {
            return contributionTo;
        }

        if (Objects.isNull(contributionTo) || contributionTo.isAfter(projectEnd)) {
            return projectEnd;
        }

        return contributionTo;
    }
}
