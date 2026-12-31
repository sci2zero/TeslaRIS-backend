package rs.teslaris.exporter.service.impl;

import static rs.teslaris.exporter.util.skgif.SKGIFVisibilityCriteria.addVisibilityCriteria;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;
import rs.teslaris.core.model.skgif.SKGIFListResponse;
import rs.teslaris.core.model.skgif.SKGIFMeta;
import rs.teslaris.core.model.skgif.SKGIFSingleResponse;
import rs.teslaris.core.model.skgif.SearchResultPage;
import rs.teslaris.core.model.skgif.SearchResultPartOf;
import rs.teslaris.core.util.exceptionhandling.exception.NotFoundException;
import rs.teslaris.exporter.model.common.BaseExportEntity;
import rs.teslaris.exporter.model.common.ExportDocument;
import rs.teslaris.exporter.model.common.ExportFunding;
import rs.teslaris.exporter.model.common.ExportPublicationType;
import rs.teslaris.exporter.model.converter.skgif.AgentConverter;
import rs.teslaris.exporter.model.converter.skgif.GrantConverter;
import rs.teslaris.exporter.model.converter.skgif.ResearchProductConverter;
import rs.teslaris.exporter.model.converter.skgif.TopicConverter;
import rs.teslaris.exporter.model.converter.skgif.VenueConverter;
import rs.teslaris.exporter.service.interfaces.SKGIFExportService;
import rs.teslaris.exporter.util.skgif.GrantFilteringUtil;
import rs.teslaris.exporter.util.skgif.OrganisationFilteringUtil;
import rs.teslaris.exporter.util.skgif.PersonFilteringUtil;
import rs.teslaris.exporter.util.skgif.ResearchProductFilteringUtil;
import rs.teslaris.exporter.util.skgif.SKGIFFilterCriteria;
import rs.teslaris.exporter.util.skgif.SKGIFLocalIdentifier;
import rs.teslaris.exporter.util.skgif.TopicFilteringUtil;
import rs.teslaris.exporter.util.skgif.VenueFilteringUtil;

@Service
@RequiredArgsConstructor
@Slf4j
public class SKGIFExportServiceImpl implements SKGIFExportService {

    private final MongoTemplate mongoTemplate;

    @Value("${export.base.url}")
    private String baseUrl;


    @Override
    public <T extends BaseExportEntity> SKGIFSingleResponse<?> getEntityById(
        Class<T> entityClass, Integer localIdentifier, boolean isVenue,
        ExportPublicationType venueType) {
        var conversionMethod = getConversionMethod(entityClass, isVenue);

        var query = new Query();
        query.addCriteria(Criteria.where("database_id").is(localIdentifier));
        addVisibilityCriteria(query, entityClass);

        if (isVenue && Objects.nonNull(venueType)) {
            query.addCriteria(Criteria.where("type").is(venueType));
        } else {
            addDocumentTypeConstraints(query, entityClass, isVenue);
        }

        var records = mongoTemplate.find(query, entityClass);

        if (records.isEmpty()) {
            throw new NotFoundException("Record with ID " + localIdentifier + " does not exist.");
        }

        removeHiddenFundings(records, isVenue);

        SKGIFSingleResponse<?> response;
        try {
            var convertedEntity =
                conversionMethod.invoke(null, records.getFirst());
            response = new SKGIFSingleResponse<>((List<Object>) convertedEntity, baseUrl);
        } catch (IllegalAccessException | InvocationTargetException e) {
            throw new RuntimeException(e);
        }

        return response;
    }

    @Override
    public <T extends BaseExportEntity> SKGIFListResponse<?> getEntitiesFiltered(
        Class<T> entityClass,
        String filter,
        boolean isVenue,
        SKGIFFilterCriteria criteria,
        LocalDate dateFrom,
        LocalDate dateTo,
        Pageable pageable,
        String requestUrl) {
        var conversionMethod = getConversionMethod(entityClass, isVenue);

        var query = new Query();
        addVisibilityCriteria(query, entityClass);

        if (!criteria.containsTypeFilter()) {
            addDocumentTypeConstraints(query, entityClass, isVenue);
        }

        addQueryFilters(entityClass, query, criteria, isVenue, dateFrom, dateTo);

        var totalCount = mongoTemplate.count(query, entityClass);

        query.with(pageable);
        var records = mongoTemplate.find(query, entityClass);
        removeHiddenFundings(records, isVenue);

        var convertedRecords = records.stream().map(record -> {
            try {
                return ((List<Object>) conversionMethod.invoke(null, record)).getFirst();
            } catch (IllegalAccessException | InvocationTargetException e) {
                var cause = Objects.nonNull(e.getCause()) ? e.getCause() : e;
                log.error("Error while converting SKG-IF entity {}: {}", record.getDatabaseId(),
                    cause.toString());
                return null;
            }
        }).filter(Objects::nonNull).toList();

        var response = new SKGIFListResponse<>(baseUrl);
        response.setMeta(getMetaInformation(requestUrl, pageable, totalCount));
        response.setGraph(convertedRecords);
        return response;
    }

    private void removeHiddenFundings(List<? extends BaseExportEntity> records, boolean isVenue) {
        if (isVenue) {
            return;
        }

        var documents = records.stream()
            .filter(ExportDocument.class::isInstance)
            .map(ExportDocument.class::cast)
            .filter(document -> Objects.nonNull(document.getFundingIds()))
            .toList();

        var fundingIds = documents.stream()
            .flatMap(document -> document.getFundingIds().stream())
            .collect(Collectors.toSet());

        if (fundingIds.isEmpty()) {
            return;
        }

        var visibleQuery = new Query();
        addVisibilityCriteria(visibleQuery, ExportFunding.class);
        visibleQuery.addCriteria(Criteria.where("database_id").in(fundingIds));
        visibleQuery.fields().include("database_id");

        var visibleFundingIds = new HashSet<>(findFundingIds(visibleQuery));

        documents.forEach(document -> document.setFundingIds(
            document.getFundingIds().stream().filter(visibleFundingIds::contains).toList()));
    }

    private List<Integer> findFundingIds(Query query) {
        return mongoTemplate.find(query, ExportFunding.class).stream()
            .map(BaseExportEntity::getDatabaseId)
            .filter(Objects::nonNull)
            .toList();
    }

    private Class<?> getConverterClass(Class<? extends BaseExportEntity> entityClass,
                                       boolean isVenue) {
        return switch (entityClass.getSimpleName()) {
            case "ExportPerson", "ExportOrganisationUnit" -> AgentConverter.class;
            case "ExportDocument" ->
                isVenue ? VenueConverter.class : ResearchProductConverter.class;
            case "ExportFunding" -> GrantConverter.class;
            case "ExportResearchArea" -> TopicConverter.class;
            default -> throw new IllegalArgumentException("No converter for: " + entityClass);
        };
    }

    private Method getConversionMethod(Class<? extends BaseExportEntity> entityClass,
                                       boolean isVenue) {
        var converterClass = getConverterClass(entityClass, isVenue);

        try {
            return converterClass.getMethod("toSKGIF", entityClass);
        } catch (NoSuchMethodException e) {
            throw new RuntimeException(e);
        }
    }

    private void addDocumentTypeConstraints(Query query, Class<?> entityClass, boolean isVenue) {
        if (entityClass.equals(ExportDocument.class)) {
            var venueTypes = SKGIFLocalIdentifier.VENUE_TYPES;
            if (isVenue) {
                query.addCriteria(Criteria.where("type").in(venueTypes));
            } else {
                query.addCriteria(Criteria.where("type").nin(venueTypes));
            }
        }
    }

    private void addQueryFilters(Class<? extends BaseExportEntity> entityClass, Query query,
                                 SKGIFFilterCriteria criteria, boolean isVenue, LocalDate dateFrom,
                                 LocalDate dateTo) {
        if (!criteria.containsLastUpdatedFilter() &&
            (Objects.nonNull(dateFrom) || Objects.nonNull(dateTo))) {

            Criteria dateCriteria = Criteria.where("last_updated");

            if (Objects.nonNull(dateFrom)) {
                dateCriteria = dateCriteria.gte(
                    Date.from(dateFrom.atStartOfDay(ZoneId.systemDefault()).toInstant()));
            }

            if (Objects.nonNull(dateTo)) {
                dateCriteria = dateCriteria.lte(
                    Date.from(dateTo.atStartOfDay(ZoneId.systemDefault()).toInstant()));
            }

            query.addCriteria(dateCriteria);
        }

        switch (entityClass.getSimpleName()) {
            case "ExportPerson":
                PersonFilteringUtil.addQueryFilters(criteria, query);
                break;
            case "ExportOrganisationUnit":
                OrganisationFilteringUtil.addQueryFilters(criteria, query);
                break;
            case "ExportDocument":
                if (isVenue) {
                    VenueFilteringUtil.addQueryFilters(criteria, query);
                } else {
                    addGrantSideFilters(query, criteria);
                    ResearchProductFilteringUtil.addQueryFilters(criteria, query);
                }
                break;
            case "ExportFunding":
                GrantFilteringUtil.addQueryFilters(criteria, query);
                break;
            case "ExportResearchArea":
                TopicFilteringUtil.addQueryFilters(criteria, query);
                break;
            default:
                throw new IllegalArgumentException("No filter handler for: " + entityClass);
        }
    }

    /**
     * Resolves the product filters that name a grant, so that a hidden grant matches no product.
     * The matching grants are looked up first, then the products are filtered by their IDs.
     */
    private void addGrantSideFilters(Query query, SKGIFFilterCriteria criteria) {
        var grantFilters = new HashMap<String, String>();

        criteria.getFilters().forEach((key, value) -> {
            switch (key) {
                case "funding.grant_number" -> grantFilters.put("grant_number", value);
                case "funding.identifiers.id" -> grantFilters.put("identifiers.value", value);
                case "funding.identifiers.scheme" -> grantFilters.put("identifiers.scheme", value);
                default -> {
                }
            }
        });

        var fundingIdentifier = criteria.getFilters().get("funding.local_identifier");

        if (grantFilters.isEmpty() && Objects.isNull(fundingIdentifier)) {
            return;
        }

        var grantQuery = new Query();
        grantQuery.addCriteria(Criteria.where("deleted").is(false));
        GrantFilteringUtil.addQueryFilters(SKGIFFilterCriteria.forFilters(grantFilters),
            grantQuery);

        if (Objects.nonNull(fundingIdentifier)) {
            grantQuery.addCriteria(Criteria.where("database_id").is(
                SKGIFLocalIdentifier.parse(fundingIdentifier, SKGIFLocalIdentifier.GRANT)));
        }

        query.addCriteria(Criteria.where("funding_ids").in(findFundingIds(grantQuery)));
    }

    private SKGIFMeta getMetaInformation(String requestUrl, Pageable pageable, Long totalCount) {
        var meta = new SKGIFMeta();

        var urlParts = requestUrl.split("\\?", 2);
        var path = urlParts[0];
        var retainedParams = new ArrayList<String>();

        if (urlParts.length == 2) {
            for (var param : urlParts[1].split("&")) {
                var paramName = param.split("=", 2)[0];
                if (!paramName.equals("page") && !paramName.equals("page_size")) {
                    retainedParams.add(param);
                }
            }
        }

        var currentPage = pageable.getPageNumber();
        var pageSize = pageable.getPageSize();
        var lastPage =
            totalCount == 0 ? 0 : ((int) Math.ceil((double) totalCount / pageSize)) - 1;

        meta.setLocalIdentifier(buildPageUrl(path, retainedParams, currentPage, pageSize));

        if (currentPage > 0) {
            meta.setPrevPage(new SearchResultPage(
                buildPageUrl(path, retainedParams, currentPage - 1, pageSize)));
        }

        if (currentPage < lastPage) {
            meta.setNextPage(new SearchResultPage(
                buildPageUrl(path, retainedParams, currentPage + 1, pageSize)));
        }

        var partOf = new SearchResultPartOf();
        partOf.setLocalIdentifier(buildUrl(path, retainedParams));
        partOf.setTotalItems(totalCount);
        partOf.setFirstPage(
            new SearchResultPage(buildPageUrl(path, retainedParams, 0, pageSize)));
        partOf.setLastPage(
            new SearchResultPage(buildPageUrl(path, retainedParams, lastPage, pageSize)));
        meta.setPartOf(partOf);

        return meta;
    }

    private String buildPageUrl(String path, List<String> retainedParams, int page,
                                int pageSize) {
        var params = new ArrayList<>(retainedParams);
        params.add("page=" + page);
        params.add("page_size=" + pageSize);

        return buildUrl(path, params);
    }

    private String buildUrl(String path, List<String> params) {
        return params.isEmpty() ? path : path + "?" + String.join("&", params);
    }
}
