package rs.teslaris.project.service.impl.funding;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch._types.ElasticsearchException;
import co.elastic.clients.elasticsearch._types.FieldValue;
import co.elastic.clients.elasticsearch._types.query_dsl.Query;
import co.elastic.clients.elasticsearch.core.search.Hit;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.IOException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rs.teslaris.core.converter.commontypes.MultilingualContentConverter;
import rs.teslaris.core.dto.funding.FundingDrillDownRowDTO;
import rs.teslaris.core.dto.funding.FundingPartAttributionDTO;
import rs.teslaris.core.service.interfaces.funding.FundingAttributionLookup;
import rs.teslaris.core.service.interfaces.institution.OrganisationUnitService;
import rs.teslaris.core.util.search.IndexSourceReader;
import rs.teslaris.core.util.visibility.PublicVisibility;
import rs.teslaris.core.util.visibility.PublicVisibilityQueries;
import rs.teslaris.project.model.funding.FundingPart;
import rs.teslaris.project.model.project.Project;
import rs.teslaris.project.repository.funding.FundingPartRepository;
import rs.teslaris.project.repository.project.ProjectRepository;

@Service
@RequiredArgsConstructor
@Slf4j
public class FundingAttributionLookupImpl implements FundingAttributionLookup {

    private static final int MAX_FUNDINGS = 10000;

    private final ElasticsearchClient elasticsearchClient;

    private final FundingPartRepository fundingPartRepository;

    private final ProjectRepository projectRepository;

    private final OrganisationUnitService organisationUnitService;


    @Override
    public List<FundingPartAttributionDTO> findForPerson(Integer personId) {
        var query = Query.of(q -> q.bool(b -> b
            .must(m -> m.exists(e -> e.field("date_from")))
            .must(m -> m.nested(n -> n
                .path("attributions")
                .query(nq -> nq.term(t -> t
                    .field("attributions.person_id")
                    .value(personId)))))));

        var attributions = new LinkedHashMap<Integer, FundingPartAttributionDTO>();
        for (var funding : searchFundings(query)) {
            var dateFrom = IndexSourceReader.readDate(funding, "date_from");

            IndexSourceReader.readObjects(funding, "attributions").stream()
                .filter(attribution -> personId.equals(
                    IndexSourceReader.readInteger(attribution, "person_id")))
                .forEach(attribution -> toAttribution(funding, dateFrom, attribution)
                    .ifPresent(result -> attributions.putIfAbsent(
                        result.fundingPartId(), result)));
        }

        return withoutHiddenProjects(new ArrayList<>(attributions.values()));
    }

    @Override
    public List<FundingPartAttributionDTO> findForOrganisationUnit(Integer organisationUnitId) {
        var organisationUnitIds = new HashSet<>(
            organisationUnitService.getOrganisationUnitIdsFromSubHierarchy(organisationUnitId));
        if (organisationUnitIds.isEmpty()) {
            return List.of();
        }

        var unitValues = organisationUnitIds.stream().map(FieldValue::of).toList();
        var query = Query.of(q -> q.bool(b -> b
            .must(m -> m.exists(e -> e.field("date_from")))
            .must(m -> m.nested(n -> n
                .path("parts")
                .query(nq -> nq.terms(t -> t
                    .field("parts.organisation_unit_id")
                    .terms(v -> v.value(unitValues))))))));

        var attributions = new LinkedHashMap<Integer, FundingPartAttributionDTO>();
        for (var funding : searchFundings(query)) {
            var dateFrom = IndexSourceReader.readDate(funding, "date_from");

            IndexSourceReader.readObjects(funding, "parts").stream()
                .filter(part -> organisationUnitIds.contains(
                    IndexSourceReader.readInteger(part, "organisation_unit_id")))
                .forEach(part -> toAttribution(funding, dateFrom, part)
                    .ifPresent(attribution -> attributions.putIfAbsent(
                        attribution.fundingPartId(), attribution)));
        }

        return withoutHiddenProjects(new ArrayList<>(attributions.values()));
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

    private List<ObjectNode> searchFundings(Query query) {
        try {
            var response = elasticsearchClient.search(s -> s
                    .index("funding")
                    .size(MAX_FUNDINGS)
                    .query(PublicVisibilityQueries.restrictForAnonymous(query))
                    .source(sc -> sc.filter(f -> f.includes("databaseId", "project_id",
                        "date_from", "parts", "attributions"))),
                ObjectNode.class);

            return response.hits().hits().stream()
                .map(Hit::source)
                .filter(Objects::nonNull)
                .toList();
        } catch (IOException | ElasticsearchException e) {
            log.error("Error while fetching attributed fundings. Reason: {}", e.getMessage());
            return List.of();
        }
    }

    private Optional<FundingPartAttributionDTO> toAttribution(JsonNode funding,
                                                              LocalDate dateFrom,
                                                              JsonNode part) {
        var partId = IndexSourceReader.readInteger(part, "funding_part_id");
        var currencyCode = IndexSourceReader.readText(part, "currency_code");
        if (Objects.isNull(partId) || Objects.isNull(dateFrom) || Objects.isNull(currencyCode)) {
            return Optional.empty();
        }

        return Optional.of(new FundingPartAttributionDTO(
            partId,
            IndexSourceReader.readInteger(funding, "databaseId"),
            IndexSourceReader.readInteger(funding, "project_id"),
            dateFrom,
            IndexSourceReader.readDouble(part, "amount"),
            currencyCode));
    }

    private List<FundingPartAttributionDTO> withoutHiddenProjects(
        List<FundingPartAttributionDTO> attributions) {
        if (attributions.isEmpty() || !PublicVisibility.isAnonymousRequest()) {
            return attributions;
        }

        var projectIds = attributions.stream()
            .map(FundingPartAttributionDTO::projectId)
            .filter(Objects::nonNull)
            .distinct()
            .toList();
        if (projectIds.isEmpty()) {
            return attributions;
        }

        var visibleProjectIds = new HashSet<Integer>();
        try {
            var response = elasticsearchClient.search(s -> s
                    .index("project")
                    .size(projectIds.size())
                    .query(q -> q.bool(b -> b
                        .must(m -> m.terms(t -> t
                            .field("databaseId")
                            .terms(v -> v.value(projectIds.stream()
                                .map(FieldValue::of)
                                .toList()))))
                        .filter(PublicVisibilityQueries.publiclyVisible())))
                    .source(sc -> sc.filter(f -> f.includes("databaseId"))),
                ObjectNode.class);

            response.hits().hits().stream()
                .map(Hit::source)
                .filter(Objects::nonNull)
                .map(source -> IndexSourceReader.readInteger(source, "databaseId"))
                .filter(Objects::nonNull)
                .forEach(visibleProjectIds::add);
        } catch (IOException | ElasticsearchException e) {
            log.error("Error while checking project visibility. Reason: {}", e.getMessage());
            return List.of();
        }

        return attributions.stream()
            .filter(attribution -> Objects.isNull(attribution.projectId()) ||
                visibleProjectIds.contains(attribution.projectId()))
            .toList();
    }
}
