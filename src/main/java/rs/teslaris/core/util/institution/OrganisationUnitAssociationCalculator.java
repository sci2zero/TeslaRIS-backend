package rs.teslaris.core.util.institution;

import java.time.LocalDate;
import java.util.Collection;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import rs.teslaris.core.model.person.Employment;
import rs.teslaris.core.model.person.InvolvementType;
import rs.teslaris.core.repository.person.InvolvementRepository;
import rs.teslaris.core.service.interfaces.institution.OrganisationUnitService;

/**
 * The institutions an entity with person and organisation unit contributions is associated with,
 * split by the association criteria of OrganisationUnitAssociationConfiguration.
 */
@Component
@RequiredArgsConstructor
public class OrganisationUnitAssociationCalculator {

    private final InvolvementRepository involvementRepository;

    private final OrganisationUnitService organisationUnitService;


    public OrganisationUnitAssociation calculate(Collection<Integer> directOrganisationUnitIds,
                                                 Collection<Contribution> contributions,
                                                 LocalDate fallbackDateFrom,
                                                 LocalDate fallbackDateTo) {
        var direct = new HashSet<Integer>();
        var specified = new HashSet<Integer>();
        var employmentDuringContribution = new HashSet<Integer>();
        var currentEmployment = new HashSet<Integer>();

        directOrganisationUnitIds.stream()
            .filter(Objects::nonNull)
            .forEach(organisationUnitId -> addWithSuperHierarchy(direct, organisationUnitId));

        var today = LocalDate.now();
        for (var contribution : contributions) {
            contribution.institutionIds().stream()
                .filter(Objects::nonNull)
                .forEach(specified::add);

            if (Objects.isNull(contribution.personId()) || contribution.personId() <= 0) {
                continue;
            }

            var periodFrom = Objects.requireNonNullElse(contribution.dateFrom(), fallbackDateFrom);
            var periodTo = Objects.requireNonNullElse(contribution.dateTo(), fallbackDateTo);

            for (var employment : findEmployments(contribution.personId())) {
                var organisationUnitId = employment.getOrganisationUnit().getId();

                if (isCurrent(employment, today)) {
                    addWithSuperHierarchy(currentEmployment, organisationUnitId);
                }

                if (overlaps(employment, periodFrom, periodTo)) {
                    addWithSuperHierarchy(employmentDuringContribution, organisationUnitId);
                }
            }
        }

        return new OrganisationUnitAssociation(direct, specified, employmentDuringContribution,
            currentEmployment);
    }

    private Collection<Employment> findEmployments(Integer personId) {
        return involvementRepository.findEmploymentsForPerson(personId).stream()
            .filter(employment -> InvolvementType.EMPLOYED_AT.equals(
                employment.getInvolvementType()))
            .toList();
    }

    private boolean isCurrent(Employment employment, LocalDate today) {
        return Objects.isNull(employment.getDateTo()) || employment.getDateTo().isAfter(today);
    }

    private boolean overlaps(Employment employment, LocalDate periodFrom, LocalDate periodTo) {
        if (Objects.isNull(periodFrom) || Objects.isNull(employment.getDateFrom())) {
            return false;
        }

        var startsBeforePeriodEnds =
            Objects.isNull(periodTo) || !employment.getDateFrom().isAfter(periodTo);
        var endsAfterPeriodStarts =
            Objects.isNull(employment.getDateTo()) || !employment.getDateTo().isBefore(periodFrom);

        return startsBeforePeriodEnds && endsAfterPeriodStarts;
    }

    private void addWithSuperHierarchy(Set<Integer> institutionIds, Integer organisationUnitId) {
        institutionIds.add(organisationUnitId);
        institutionIds.addAll(
            organisationUnitService.getSuperOUsHierarchyRecursive(organisationUnitId));
    }

    public record Contribution(
        Integer personId,
        Set<Integer> institutionIds,
        LocalDate dateFrom,
        LocalDate dateTo
    ) {
    }

    public record OrganisationUnitAssociation(
        Set<Integer> direct,
        Set<Integer> specified,
        Set<Integer> employmentDuringContribution,
        Set<Integer> currentEmployment
    ) {
    }
}
