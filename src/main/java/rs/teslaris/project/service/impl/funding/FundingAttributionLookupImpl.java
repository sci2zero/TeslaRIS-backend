package rs.teslaris.project.service.impl.funding;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rs.teslaris.core.converter.commontypes.MultilingualContentConverter;
import rs.teslaris.core.dto.funding.FundingDrillDownRowDTO;
import rs.teslaris.core.dto.funding.FundingPartAttributionDTO;
import rs.teslaris.core.dto.person.InvolvementPeriodDTO;
import rs.teslaris.core.model.person.InvolvementType;
import rs.teslaris.core.model.project.PersonProjectContributionType;
import rs.teslaris.core.model.project.PersonProjectInvestigationRole;
import rs.teslaris.core.repository.person.InvolvementRepository;
import rs.teslaris.core.service.interfaces.funding.FundingAttributionLookup;
import rs.teslaris.core.service.interfaces.institution.OrganisationUnitService;
import rs.teslaris.core.util.visibility.PublicVisibility;
import rs.teslaris.project.dto.funding.OrganisationUnitFundingPartDTO;
import rs.teslaris.project.model.funding.FundingPart;
import rs.teslaris.project.model.project.Project;
import rs.teslaris.project.repository.funding.FundingPartRepository;
import rs.teslaris.project.repository.project.PersonProjectContributionRepository;
import rs.teslaris.project.repository.project.ProjectRepository;

@Service
@RequiredArgsConstructor
public class FundingAttributionLookupImpl implements FundingAttributionLookup {

    private static final Set<PersonProjectContributionType> INVESTIGATOR_TYPES = Set.of(
        PersonProjectContributionType.PRINCIPLE_INVESTIGATOR,
        PersonProjectContributionType.CO_PRINCIPLE_INVESTIGATOR);

    private static final Set<InvolvementType> EMPLOYMENT_TYPES = Set.of(
        InvolvementType.EMPLOYED_AT, InvolvementType.HIRED_BY);

    private final FundingPartRepository fundingPartRepository;

    private final PersonProjectContributionRepository personProjectContributionRepository;

    private final InvolvementRepository involvementRepository;

    private final ProjectRepository projectRepository;

    private final OrganisationUnitService organisationUnitService;


    @Override
    @Transactional(readOnly = true)
    public List<FundingPartAttributionDTO> findForPerson(Integer personId) {
        var includeHidden = !PublicVisibility.isAnonymousRequest();
        var attributions = new LinkedHashMap<Integer, FundingPartAttributionDTO>();

        findInvestigatorAttributions(personId, includeHidden)
            .forEach(part -> attributions.putIfAbsent(part.fundingPartId(), part));

        fundingPartRepository.findDirectAttributionsForPerson(personId,
                PersonProjectInvestigationRole.OTHER, includeHidden)
            .forEach(part -> attributions.putIfAbsent(part.fundingPartId(), part));

        return new ArrayList<>(attributions.values());
    }

    @Override
    @Transactional(readOnly = true)
    public List<FundingPartAttributionDTO> findForOrganisationUnit(Integer organisationUnitId) {
        var organisationUnitIds =
            organisationUnitService.getOrganisationUnitIdsFromSubHierarchy(organisationUnitId);

        return fundingPartRepository.findAttributionsForOrganisationUnits(organisationUnitIds,
            !PublicVisibility.isAnonymousRequest());
    }

    @Override
    @Transactional(readOnly = true)
    public List<FundingDrillDownRowDTO> findDrillDownRows(
        Collection<FundingPartAttributionDTO> parts) {
        if (parts.isEmpty()) {
            return List.of();
        }

        var fundingParts = fundingPartRepository.findAllById(
                parts.stream().map(FundingPartAttributionDTO::fundingPartId).toList()).stream()
            .collect(Collectors.toMap(FundingPart::getId, Function.identity()));

        var projects = projectRepository.findAllById(
                parts.stream().map(FundingPartAttributionDTO::projectId).collect(
                    Collectors.toSet())).stream()
            .collect(Collectors.toMap(Project::getId, Function.identity()));

        return parts.stream()
            .filter(part -> fundingParts.containsKey(part.fundingPartId()))
            .map(part -> {
                var fundingPart = fundingParts.get(part.fundingPartId());
                var project = projects.get(part.projectId());

                return new FundingDrillDownRowDTO(
                    part.fundingPartId(),
                    part.fundingId(),
                    MultilingualContentConverter.getMultilingualContentDTO(
                        fundingPart.getFunding().getName()),
                    part.projectId(),
                    Objects.nonNull(project) ?
                        MultilingualContentConverter.getMultilingualContentDTO(
                            project.getName()) : List.of(),
                    MultilingualContentConverter.getMultilingualContentDTO(
                        fundingPart.getDescription()),
                    part.amount(),
                    part.currencyCode());
            })
            .sorted(Comparator.comparing(FundingDrillDownRowDTO::currencyCode)
                .thenComparing(FundingDrillDownRowDTO::amount, Comparator.reverseOrder()))
            .toList();
    }

    private List<FundingPartAttributionDTO> findInvestigatorAttributions(Integer personId,
                                                                         boolean includeHidden) {
        var contributions = personProjectContributionRepository.findContributionInstitutions(
            personId, INVESTIGATOR_TYPES, includeHidden);
        if (contributions.isEmpty()) {
            return List.of();
        }

        var institutionsByProject = new HashMap<Integer, Set<Integer>>();
        var institutionsByContribution = new HashMap<Integer, Set<Integer>>();
        var projectByContribution = new HashMap<Integer, Integer>();
        for (var contribution : contributions) {
            projectByContribution.put(contribution.contributionId(), contribution.projectId());
            var institutions = institutionsByContribution.computeIfAbsent(
                contribution.contributionId(), id -> new HashSet<>());

            if (Objects.nonNull(contribution.institutionId())) {
                institutions.add(contribution.institutionId());
                institutionsByProject.computeIfAbsent(contribution.projectId(),
                    id -> new HashSet<>()).add(contribution.institutionId());
            }
        }

        var projectsWithoutInstitution = institutionsByContribution.entrySet().stream()
            .filter(entry -> entry.getValue().isEmpty())
            .map(entry -> projectByContribution.get(entry.getKey()))
            .collect(Collectors.toSet());

        List<InvolvementPeriodDTO> employments = projectsWithoutInstitution.isEmpty() ?
            List.of() : involvementRepository.findInvolvementPeriods(personId, EMPLOYMENT_TYPES);

        var subHierarchies = new HashMap<Integer, Set<Integer>>();
        var attributions = new ArrayList<FundingPartAttributionDTO>();
        for (var part : fundingPartRepository.findOrganisationUnitPartsForProjects(
            new HashSet<>(projectByContribution.values()), includeHidden)) {
            var baseUnits = new HashSet<>(
                institutionsByProject.getOrDefault(part.projectId(), Set.of()));

            if (projectsWithoutInstitution.contains(part.projectId())) {
                employments.stream()
                    .filter(employment -> employment.isValidOn(part.fundingDateFrom()))
                    .forEach(employment -> baseUnits.add(employment.organisationUnitId()));
            }

            if (isInAnySubHierarchy(part, baseUnits, subHierarchies)) {
                attributions.add(part.toAttribution());
            }
        }

        return attributions;
    }

    private boolean isInAnySubHierarchy(OrganisationUnitFundingPartDTO part,
                                        Set<Integer> baseUnits,
                                        Map<Integer, Set<Integer>> subHierarchies) {
        return baseUnits.stream().anyMatch(unitId ->
            subHierarchies.computeIfAbsent(unitId, id -> new HashSet<>(
                    organisationUnitService.getOrganisationUnitIdsFromSubHierarchy(id)))
                .contains(part.organisationUnitId()));
    }
}
