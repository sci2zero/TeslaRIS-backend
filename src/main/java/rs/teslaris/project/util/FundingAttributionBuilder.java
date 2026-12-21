package rs.teslaris.project.util;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import rs.teslaris.core.dto.person.InvolvementPeriodDTO;
import rs.teslaris.core.model.commontypes.FlexibleDate;
import rs.teslaris.core.model.institution.OrganisationUnit;
import rs.teslaris.core.model.person.InvolvementType;
import rs.teslaris.core.model.project.PersonProjectInvestigationRole;
import rs.teslaris.core.repository.person.InvolvementRepository;
import rs.teslaris.core.service.interfaces.institution.OrganisationUnitService;
import rs.teslaris.project.indexmodel.funding.FundingAttributionIndex;
import rs.teslaris.project.indexmodel.funding.FundingPartIndex;
import rs.teslaris.project.model.funding.Funding;
import rs.teslaris.project.model.funding.FundingPart;

@Component
@RequiredArgsConstructor
public class FundingAttributionBuilder {

    private static final Set<InvolvementType> EMPLOYMENT_TYPES = Set.of(
        InvolvementType.EMPLOYED_AT, InvolvementType.HIRED_BY);

    private final ProjectScopeCalculator projectScopeCalculator;

    private final InvolvementRepository involvementRepository;

    private final OrganisationUnitService organisationUnitService;


    public List<FundingPartIndex> parts(Funding funding) {
        return funding.getFundingParts().stream()
            .filter(part -> !Boolean.TRUE.equals(part.getDeleted()))
            .map(this::partIndex)
            .toList();
    }

    public List<FundingAttributionIndex> attributions(Funding funding,
                                                      List<FundingPartIndex> parts) {
        var fundingStart = FlexibleDate.toLocalDate(funding.getDateFrom());
        if (Objects.isNull(funding.getProject()) || Objects.isNull(fundingStart)) {
            return new ArrayList<>();
        }

        var attributableParts = parts.stream()
            .filter(part -> Objects.nonNull(part.getFundingPartId()) &&
                Objects.nonNull(part.getCurrencyCode()))
            .toList();
        var attributions = new LinkedHashMap<String, FundingAttributionIndex>();
        var employments = new HashMap<Integer, List<InvolvementPeriodDTO>>();

        for (var investigator : projectScopeCalculator.investigators(funding.getProject())) {
            var creditingUnits = creditingUnits(investigator.getPersonId(),
                investigator.getInstitutionIds(), fundingStart, employments);

            var reachableUnits = new HashSet<Integer>();
            creditingUnits.forEach(unitId -> reachableUnits.addAll(
                organisationUnitService.getOrganisationUnitIdsFromSubHierarchy(unitId)));

            attributableParts.stream()
                .filter(part -> reachableUnits.contains(part.getOrganisationUnitId()))
                .forEach(part -> addAttribution(attributions, investigator.getPersonId(), part,
                    creditingUnits));
        }

        funding.getFundingParts().stream()
            .filter(this::isDirectPart)
            .forEach(part -> attributableParts.stream()
                .filter(index -> part.getId().equals(index.getFundingPartId()))
                .findFirst()
                .ifPresent(index -> {
                    var contribution = part.getPersonContribution();
                    var personId = contribution.getPerson().getId();
                    var institutionIds = contribution.getInstitutions().stream()
                        .map(OrganisationUnit::getId)
                        .toList();

                    addAttribution(attributions, personId, index,
                        creditingUnits(personId, institutionIds, fundingStart,
                            employments));
                }));

        return new ArrayList<>(attributions.values());
    }

    private FundingPartIndex partIndex(FundingPart part) {
        var amount = part.getAmount();
        var unitContribution = part.getOrganisationUnitContribution();
        var unitId = Objects.nonNull(unitContribution) &&
            Objects.nonNull(unitContribution.getOrganisationUnit()) ?
            unitContribution.getOrganisationUnit().getId() : null;
        var personContribution = part.getPersonContribution();

        var hierarchyIds = new LinkedHashSet<Integer>();
        if (Objects.nonNull(unitId)) {
            projectScopeCalculator.addWithSuperHierarchy(hierarchyIds, unitId);
        }

        return new FundingPartIndex(
            part.getId(),
            Objects.nonNull(amount) ? amount.getAmount() : null,
            Objects.nonNull(amount) && Objects.nonNull(amount.getCurrency()) ?
                amount.getCurrency().getCode() : null,
            unitId,
            Objects.nonNull(personContribution) &&
                Objects.nonNull(personContribution.getPerson()) ?
                personContribution.getPerson().getId() : null,
            Objects.nonNull(personContribution) &&
                Objects.nonNull(personContribution.getInvestigationRole()) ?
                personContribution.getInvestigationRole().name() : null,
            new ArrayList<>(hierarchyIds));
    }

    private boolean isDirectPart(FundingPart part) {
        var contribution = part.getPersonContribution();
        return !Boolean.TRUE.equals(part.getDeleted()) && Objects.nonNull(contribution) &&
            Objects.nonNull(contribution.getPerson()) &&
            Objects.nonNull(contribution.getInvestigationRole()) &&
            !PersonProjectInvestigationRole.OTHER.equals(contribution.getInvestigationRole());
    }

    private List<Integer> creditingUnits(Integer personId, List<Integer> institutionIds,
                                         LocalDate fundingDateFrom,
                                         Map<Integer, List<InvolvementPeriodDTO>> employments) {
        if (!institutionIds.isEmpty()) {
            return institutionIds;
        }

        return employments.computeIfAbsent(personId,
                id -> involvementRepository.findInvolvementPeriods(id, EMPLOYMENT_TYPES))
            .stream()
            .filter(employment -> employment.isValidOn(fundingDateFrom))
            .map(InvolvementPeriodDTO::organisationUnitId)
            .distinct()
            .toList();
    }

    private void addAttribution(Map<String, FundingAttributionIndex> attributions,
                                Integer personId, FundingPartIndex part,
                                List<Integer> creditingUnits) {
        var attribution = attributions.computeIfAbsent(
            personId + ":" + part.getFundingPartId(),
            key -> new FundingAttributionIndex(personId, part.getFundingPartId(),
                part.getAmount(), part.getCurrencyCode(), new ArrayList<>()));

        var hierarchyIds = new LinkedHashSet<>(attribution.getOrganisationUnitHierarchyIds());
        creditingUnits.forEach(
            unitId -> projectScopeCalculator.addWithSuperHierarchy(hierarchyIds, unitId));
        attribution.setOrganisationUnitHierarchyIds(new ArrayList<>(hierarchyIds));
    }
}
