package rs.teslaris.core.util.institution;

import java.time.LocalDate;
import java.util.Collection;
import java.util.HashSet;
import java.util.Objects;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import rs.teslaris.core.model.commontypes.FlexibleDate;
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
                                                 FlexibleDate fallbackDateFrom,
                                                 FlexibleDate fallbackDateTo) {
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

            var periodFrom = Objects.nonNull(contribution.dateFrom()) ? contribution.dateFrom() :
                fallbackDateFrom;
            var periodTo = Objects.nonNull(contribution.dateTo()) ? contribution.dateTo() :
                fallbackDateTo;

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

    /**
     * Publications are associated through employment in the publication year, as in the
     * publication index.
     */
    public OrganisationUnitAssociation calculateForPublication(
        Collection<Contribution> contributions, Integer publicationYear) {
        var specified = new HashSet<Integer>();
        var employmentInPublicationYear = new HashSet<Integer>();
        var currentEmployment = new HashSet<Integer>();

        var today = LocalDate.now();
        for (var contribution : contributions) {
            contribution.institutionIds().stream()
                .filter(Objects::nonNull)
                .forEach(specified::add);

            if (Objects.isNull(contribution.personId()) || contribution.personId() <= 0) {
                continue;
            }

            for (var employment : involvementRepository.findEmploymentsForPerson(
                contribution.personId())) {
                var organisationUnitId = employment.getOrganisationUnit().getId();

                if (isCurrent(employment, today)) {
                    addWithSuperHierarchy(currentEmployment, organisationUnitId);
                }

                if (isEmployedInYear(employment, publicationYear, today)) {
                    addWithSuperHierarchy(employmentInPublicationYear, organisationUnitId);
                }
            }
        }

        return new OrganisationUnitAssociation(new HashSet<>(), specified,
            employmentInPublicationYear, currentEmployment);
    }

    private boolean isEmployedInYear(Employment employment, Integer year, LocalDate today) {
        if (Objects.isNull(year) || year <= 0) {
            return false;
        }

        if (isCurrent(employment, today)) {
            return year >= FlexibleDate.getYearNumber(employment.getDateFrom());
        }

        return FlexibleDate.isDatePresentAndValid(employment.getDateFrom()) &&
            year >= employment.getDateFrom().getYear() &&
            year <= employment.getDateTo().getYear();
    }

    private Collection<Employment> findEmployments(Integer personId) {
        return involvementRepository.findEmploymentsForPerson(personId).stream()
            .filter(employment -> InvolvementType.EMPLOYED_AT.equals(
                employment.getInvolvementType()))
            .toList();
    }

    private boolean isCurrent(Employment employment, LocalDate today) {
        return FlexibleDate.endsAfter(employment.getDateTo(), today);
    }

    private boolean overlaps(Employment employment, FlexibleDate periodFrom,
                             FlexibleDate periodTo) {
        var periodStart = FlexibleDate.toLocalDate(periodFrom);
        if (Objects.isNull(periodStart) ||
            Objects.isNull(FlexibleDate.toLocalDate(employment.getDateFrom()))) {
            return false;
        }

        return FlexibleDate.isRangeOrdered(employment.getDateFrom(), periodTo) &&
            !FlexibleDate.endsBefore(employment.getDateTo(), periodStart);
    }

    private void addWithSuperHierarchy(Set<Integer> institutionIds, Integer organisationUnitId) {
        institutionIds.add(organisationUnitId);
        institutionIds.addAll(
            organisationUnitService.getSuperOUsHierarchyRecursive(organisationUnitId));
    }

    public record Contribution(
        Integer personId,
        Set<Integer> institutionIds,
        FlexibleDate dateFrom,
        FlexibleDate dateTo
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
