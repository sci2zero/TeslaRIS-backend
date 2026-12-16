package rs.teslaris.exporter.service.impl;

import java.lang.reflect.InvocationTargetException;
import java.sql.Date;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.logging.log4j.util.Strings;
import org.jetbrains.annotations.NotNull;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rs.teslaris.core.annotation.Traceable;
import rs.teslaris.core.model.oaipmh.common.Description;
import rs.teslaris.core.model.oaipmh.common.GetRecord;
import rs.teslaris.core.model.oaipmh.common.Header;
import rs.teslaris.core.model.oaipmh.common.Identify;
import rs.teslaris.core.model.oaipmh.common.ListMetadataFormats;
import rs.teslaris.core.model.oaipmh.common.ListRecords;
import rs.teslaris.core.model.oaipmh.common.ListSets;
import rs.teslaris.core.model.oaipmh.common.Metadata;
import rs.teslaris.core.model.oaipmh.common.MetadataFormat;
import rs.teslaris.core.model.oaipmh.common.Name;
import rs.teslaris.core.model.oaipmh.common.OAIIdentifier;
import rs.teslaris.core.model.oaipmh.common.OAIPMHResponse;
import rs.teslaris.core.model.oaipmh.common.Record;
import rs.teslaris.core.model.oaipmh.common.ResumptionToken;
import rs.teslaris.core.model.oaipmh.common.ServiceDescription;
import rs.teslaris.core.model.oaipmh.common.ServiceDescriptionContent;
import rs.teslaris.core.model.oaipmh.common.Set;
import rs.teslaris.core.model.oaipmh.common.Toolkit;
import rs.teslaris.core.model.oaipmh.event.EventConvertable;
import rs.teslaris.core.model.oaipmh.funding.FundingConvertable;
import rs.teslaris.core.model.oaipmh.organisationunit.OrgUnitConvertable;
import rs.teslaris.core.model.oaipmh.patent.PatentConvertable;
import rs.teslaris.core.model.oaipmh.person.PersonConvertable;
import rs.teslaris.core.model.oaipmh.product.ProductConvertable;
import rs.teslaris.core.model.oaipmh.project.ProjectConvertable;
import rs.teslaris.core.model.oaipmh.publication.PublicationConvertable;
import rs.teslaris.core.service.interfaces.institution.OrganisationUnitService;
import rs.teslaris.core.util.exceptionhandling.exception.ConverterDoesNotExistException;
import rs.teslaris.core.util.exceptionhandling.exception.LoadingException;
import rs.teslaris.core.util.oaipmh.OAIPMHParseUtility;
import rs.teslaris.core.util.persistence.IdentifierUtil;
import rs.teslaris.core.util.search.CollectionOperations;
import rs.teslaris.exporter.model.common.BaseExportEntity;
import rs.teslaris.exporter.model.common.ExportDocument;
import rs.teslaris.exporter.model.common.ExportPublicationType;
import rs.teslaris.exporter.model.converter.ExportConverterBase;
import rs.teslaris.exporter.model.converter.ExportDocumentConverter;
import rs.teslaris.exporter.service.interfaces.OutboundExportService;
import rs.teslaris.exporter.util.ExportDataFormat;
import rs.teslaris.exporter.util.ExportHandlersConfigurationLoader;
import rs.teslaris.exporter.util.OAIErrorFactory;
import rs.teslaris.exporter.util.ResumptionTokenStash;

@Service
@RequiredArgsConstructor
@Traceable
@Slf4j
public class OutboundExportServiceImpl implements OutboundExportService {

    private final MongoTemplate mongoTemplate;

    private final OrganisationUnitService organisationUnitService;

    private final int PAGE_SIZE = 10;

    private final String EXPORT_ENTITY_BASE_PACKAGE = "rs.teslaris.exporter.model.common.";

    private final String EXPORT_CONVERTER_BASE_PACKAGE =
        "rs.teslaris.exporter.model.converter.";

    @Value("${export.base.url}")
    private String baseUrl;

    @Value("${export.repo.name}")
    private String repositoryName;

    @Value("${export.admin.email}")
    private String adminEmail;

    @Value("${frontend.application.address}")
    private String frontendUrl;


    @Override
    @Transactional(readOnly = true)
    public ListRecords listRequestedRecords(String handler, String metadataPrefix,
                                            String from, String until, String requestedSet,
                                            OAIPMHResponse response, int page,
                                            boolean identifiersOnly) {
        if (Objects.isNull(metadataPrefix) || metadataPrefix.isBlank() ||
            Objects.isNull(from) || from.isBlank() ||
            Objects.isNull(until) || until.isBlank()) {
            response.setError(OAIErrorFactory.constructBadArgumentError());
            return null;
        }

        var handlerConfiguration =
            ExportHandlersConfigurationLoader.getHandlerByIdentifier(handler);
        if (handlerConfiguration.isEmpty() || handlerConfiguration.get().sets().isEmpty()) {
            throw new LoadingException("No handler with identifier " + handler);
        }

        if (handlerConfiguration.get().metadataFormats().stream()
            .noneMatch(format -> format.equals(metadataPrefix))) {
            response.setError(OAIErrorFactory.constructFormatError(metadataPrefix));
            return null;
        }

        if (Objects.isNull(requestedSet) || requestedSet.isBlank()) {
            requestedSet = handlerConfiguration.get().sets().stream()
                .filter(
                    set -> Objects.nonNull(set.isDefaultSet()) && set.isDefaultSet().equals(true))
                .findFirst().orElse(
                    handlerConfiguration.get().sets().getFirst()
                ).setSpec();
        }

        String finalRequestedSet = requestedSet;
        var matchedSet = handlerConfiguration.get().sets().stream()
            .filter(set -> set.setSpec().equals(finalRequestedSet))
            .findFirst();

        if (matchedSet.isEmpty() || Objects.isNull(matchedSet.get().commonEntityClass()) ||
            matchedSet.get().commonEntityClass().equals("NONE")) {
            response.setError(OAIErrorFactory.constructNoRecordsMatchError());
            return null;
        }

        Class<?> recordClass;
        Class<?> converterClass;

        try {
            recordClass =
                Class.forName(EXPORT_ENTITY_BASE_PACKAGE + matchedSet.get().commonEntityClass());
            converterClass = Class.forName(
                EXPORT_CONVERTER_BASE_PACKAGE +
                    (Objects.nonNull(matchedSet.get().converterClass()) ?
                        matchedSet.get().converterClass() :
                        (matchedSet.get().commonEntityClass() + "Converter")));
        } catch (ClassNotFoundException e) {
            response.setError(OAIErrorFactory.constructNoRecordsMatchError());
            return null;
        }

        var listRecords = new ListRecords();
        if (identifiersOnly) {
            listRecords.setHeader(new ArrayList<>());
        } else {
            listRecords.setRecords(new ArrayList<>());
        }

        var publicationTypeFilters = parsePublicationTypeFilters(matchedSet.get());
        var concreteTypeFilters = parseConcreteTypeFilters(matchedSet.get());
        var additionalFilters = parseAdditionalFilters(matchedSet.get());

        var recordsPage =
            findRequestedRecords(recordClass, from, until, page, handlerConfiguration.get(),
                publicationTypeFilters, concreteTypeFilters, additionalFilters,
                matchedSet.get().includeActiveEmployments(),
                matchedSet.get().includeYearOfPublicationEmployments());

        if (recordsPage.getTotalElements() == 0) {
            response.setError(OAIErrorFactory.constructNoRecordsMatchError());
            return null;
        }

        for (var fetchedRecordEntity : recordsPage.getContent()) {
            var header = constructOaiResponseHeader(
                handlerConfiguration.get(),
                (BaseExportEntity) fetchedRecordEntity,
                constructRecordIdentifier(
                    handlerConfiguration.get(),
                    (BaseExportEntity) fetchedRecordEntity,
                    repositoryName,
                    matchedSet.get()
                ),
                matchedSet.get().identifierSetSpec()
            );

            if (identifiersOnly) {
                listRecords.getHeader().add(header);
            } else {
                var record = new Record();
                listRecords.getRecords().add(record);
                record.setHeader(header);

                if (Objects.nonNull(record.getHeader().getStatus()) &&
                    record.getHeader().getStatus().equalsIgnoreCase("deleted")) {
                    continue;
                }

                var metadata = new Metadata();
                try {
                    setMetadataFieldsInGivenFormat(matchedSet.get().identifierSetSpec(),
                        recordClass,
                        converterClass, ExportDataFormat.fromStringValue(metadataPrefix), metadata,
                        fetchedRecordEntity, handlerConfiguration.get());
                } catch (ConverterDoesNotExistException e) {
                    // A record that does not convert must not hide the rest of the page.
                    log.error("Skipping record {} in format {}. Reason: {}",
                        header.getIdentifier(), metadataPrefix, e.getMessage());
                    listRecords.getRecords().remove(record);
                    continue;
                }

                record.setMetadata(metadata);
            }
        }

        if (!recordsPage.isLast()) {
            listRecords.setResumptionToken(
                constructResumptionToken(from, until, page, requestedSet, metadataPrefix,
                    recordsPage.getTotalElements(), handlerConfiguration.get()));
        }

        return listRecords;
    }

    @Override
    @Transactional(readOnly = true)
    public GetRecord listRequestedRecord(String handler, String metadataPrefix,
                                         String identifier, OAIPMHResponse response) {
        if (Objects.isNull(metadataPrefix) || metadataPrefix.isBlank() ||
            Objects.isNull(identifier) || identifier.isBlank()) {
            response.setError(OAIErrorFactory.constructBadArgumentError());
            return null;
        }

        var handlerConfiguration =
            ExportHandlersConfigurationLoader.getHandlerByIdentifier(handler);
        if (handlerConfiguration.isEmpty()) {
            throw new LoadingException("No handler with identifier " + handler);
        }

        if (handlerConfiguration.get().metadataFormats().stream()
            .noneMatch(format -> format.equals(metadataPrefix))) {
            response.setError(OAIErrorFactory.constructFormatError(metadataPrefix));
            return null;
        }

        var getRecord = new GetRecord();
        var record = new Record();
        getRecord.setRecord(record);
        var metadata = new Metadata();
        var metadataFormat = ExportDataFormat.fromStringValue(metadataPrefix);

        Class<?> recordClass;
        Class<?> converterClass;

        String set;
        ExportHandlersConfigurationLoader.Set setConfiguration;
        var includeActiveEmployments = false;
        var includeYearOfPublicationEmployments = false;
        if (identifier.contains("/")) {
            try {
                set = identifier.split("/")[0];
                if (set.contains(":")) {
                    set = set.split(":")[2];
                }
            } catch (IndexOutOfBoundsException e) {
                response.setError(OAIErrorFactory.constructNotFoundOrForbiddenError(identifier));
                return null;
            }

            var parsedSetValue = set;
            var matchedSet = handlerConfiguration.get().sets().stream()
                .filter(configuredSet -> configuredSet.identifierSetSpec().equals(parsedSetValue))
                .findFirst();

            if (matchedSet.isEmpty() || Objects.isNull(matchedSet.get().commonEntityClass()) ||
                matchedSet.get().commonEntityClass().equals("NONE")) {
                response.setError(OAIErrorFactory.constructNotFoundOrForbiddenError(identifier));
                return null;
            }

            setConfiguration = matchedSet.get();
            includeActiveEmployments =
                Objects.requireNonNullElse(
                    matchedSet.get().includeActiveEmployments(), false);
            includeYearOfPublicationEmployments =
                Objects.requireNonNullElse(
                    matchedSet.get().includeYearOfPublicationEmployments(), false);

            try {
                recordClass = Class.forName(
                    EXPORT_ENTITY_BASE_PACKAGE + matchedSet.get().commonEntityClass());
                converterClass = Class.forName(
                    EXPORT_CONVERTER_BASE_PACKAGE +
                        (Objects.nonNull(matchedSet.get().converterClass()) ?
                            matchedSet.get().converterClass() :
                            (matchedSet.get().commonEntityClass() + "Converter")));
            } catch (ClassNotFoundException e) {
                response.setError(OAIErrorFactory.constructNoRecordsMatchError());
                return null;
            }
        } else {
            set = "Publications";
            recordClass = ExportDocument.class;
            converterClass = ExportDocumentConverter.class;
            setConfiguration = handlerConfiguration.get().sets().stream()
                .filter(configuredSet -> configuredSet.identifierSetSpec().equals("Publications"))
                .findFirst().orElse(null);
        }

        var requestedRecordOptional =
            findRequestedRecord(identifier, recordClass, handlerConfiguration.get(),
                setConfiguration, includeActiveEmployments, includeYearOfPublicationEmployments);
        if (requestedRecordOptional.isEmpty()) {
            response.setError(OAIErrorFactory.constructNotFoundOrForbiddenError(identifier));
            return null;
        }

        record.setHeader(constructOaiResponseHeader(handlerConfiguration.get(),
            (BaseExportEntity) requestedRecordOptional.get(), identifier, set));

        if (Objects.nonNull(record.getHeader().getStatus()) &&
            record.getHeader().getStatus().equalsIgnoreCase("deleted")) {
            return getRecord;
        }

        try {
            setMetadataFieldsInGivenFormat(set, recordClass, converterClass, metadataFormat,
                metadata, requestedRecordOptional.get(), handlerConfiguration.get());
        } catch (ConverterDoesNotExistException e) {
            log.error("Record {} in format {} did not convert. Reason: {}", identifier,
                metadataPrefix, e.getMessage());
            response.setError(OAIErrorFactory.constructNoRecordsMatchError());
            return null;
        }

        record.setMetadata(metadata);
        return getRecord;
    }

    private Header constructOaiResponseHeader(
        ExportHandlersConfigurationLoader.Handler handlerConfig, BaseExportEntity exportEntity,
        String identifier, String identifierSetSpec) {
        var header = new Header();
        if (exportEntity.getDeleted() || (exportEntity instanceof ExportDocument &&
            Objects.nonNull(((ExportDocument) exportEntity).getSubstitutedBy()))) {
            header.setStatus("deleted");
        }
        header.setIdentifier(identifier);
        header.setDatestamp(DateTimeFormatter.ISO_INSTANT.format(
            exportEntity.getLastUpdated().toInstant()));

        handlerConfig.sets().forEach(setConfigs -> {
            if (setConfigs.identifierSetSpec().equals(identifierSetSpec) ||
                setConfigs.setSpec().equals(identifierSetSpec)) {
                header.setSetSpec(setConfigs.setSpec());
            }
        });

        return header;
    }

    private <E> void setMetadataFieldsInGivenFormat(String set, Class<?> recordClass,
                                                    Class<?> converterClass,
                                                    ExportDataFormat metadataFormat,
                                                    Metadata metadata, E requestedRecord,
                                                    ExportHandlersConfigurationLoader.Handler handler)
        throws ConverterDoesNotExistException {
        var conversionFunctionName = switch (metadataFormat) {
            case OAI_CERIF_OPENAIRE -> "toOpenaireModel";
            case DUBLIN_CORE -> "toDCModel";
            case ETD_MS -> "toETDMSModel";
            case DSPACE_INTERNAL_MODEL -> "toDIMModel";
            case MARC21 -> "toMARC21Model";
        };

        try {
            var typeSuffixAware =
                List.of("Publications", "Theses", "Products", "IntellectualProperty")
                    .contains(set);
            var conversionMethod = typeSuffixAware ?
                converterClass.getMethod(conversionFunctionName, recordClass,
                    boolean.class, List.class, Map.class) :
                converterClass.getMethod(conversionFunctionName, recordClass,
                    boolean.class, List.class);

            boolean supportLegacyIdentifiers = handler.supportLegacyIdentifiers();
            List<String> supportedLanguages =
                CollectionOperations.containsValues(handler.supportedLanguages()) ?
                    handler.supportedLanguages().stream().map(String::toLowerCase).toList() :
                    Collections.emptyList();

            Object convertedEntity = typeSuffixAware ?
                conversionMethod.invoke(null, requestedRecord, supportLegacyIdentifiers,
                    supportedLanguages, handler.getTypeToIdentifierSuffixMapping()) :
                conversionMethod.invoke(null, requestedRecord, supportLegacyIdentifiers,
                    supportedLanguages);

            ExportConverterBase.applyCustomMappings(convertedEntity, metadataFormat,
                organisationUnitService, handler);

            ExportConverterBase.performExceptionalHandlingWhereAbsolutelyNecessary(convertedEntity,
                metadataFormat, recordClass, handler);

            switch (set) {
                case "Publications", "Theses":
                    metadata.setPublication((PublicationConvertable) convertedEntity);
                    break;
                case "Products":
                    metadata.setProduct((ProductConvertable) convertedEntity);
                    break;
                case "IntellectualProperty":
                    metadata.setPatent((PatentConvertable) convertedEntity);
                    break;
                case "Persons":
                    metadata.setPerson((PersonConvertable) convertedEntity);
                    break;
                case "Events":
                    metadata.setEvent((EventConvertable) convertedEntity);
                    break;
                case "Orgunits":
                    metadata.setOrgUnit((OrgUnitConvertable) convertedEntity);
                    break;
                case "Projects":
                    metadata.setProject((ProjectConvertable) convertedEntity);
                    break;
                case "Fundings":
                    metadata.setFunding((FundingConvertable) convertedEntity);
                    break;
            }
        } catch (NoSuchMethodException e) {
            throw new ConverterDoesNotExistException(
                converterClass.getName() + "." + conversionFunctionName + " is not implemented.");
        } catch (IllegalAccessException | InvocationTargetException | RuntimeException e) {
            var cause = Objects.nonNull(e.getCause()) ? e.getCause() : e;
            throw new ConverterDoesNotExistException(
                converterClass.getName() + "." + conversionFunctionName + " failed with " + cause);
        }
    }

    private <E> Optional<E> findRequestedRecord(String identifier, Class<E> entityClass,
                                                ExportHandlersConfigurationLoader.Handler handlerConfiguration,
                                                ExportHandlersConfigurationLoader.Set setConfiguration,
                                                Boolean includeActiveEmployments,
                                                Boolean includeYearOfPublicationEmployments) {
        var query = new Query();

        var setTypes = parsePublicationTypeFilters(setConfiguration);

        identifier = identifier.substring(identifier.indexOf('/') + 1);
        var suffixStart = identifier.lastIndexOf('_');

        if (suffixStart > identifier.lastIndexOf(')')) {
            var suffix = identifier.substring(suffixStart + 1);
            identifier = identifier.substring(0, suffixStart);
            var requiredType = handlerConfiguration.getIdentifierSuffixToTypeMapping()
                .getOrDefault("_" + suffix, null);
            if (Objects.nonNull(requiredType)) {
                var suffixTypes = Arrays.stream(requiredType.split(","))
                    .map(ExportPublicationType::fromStringValue)
                    .collect(Collectors.toCollection(ArrayList::new));
                if (!setTypes.isEmpty()) {
                    suffixTypes.retainAll(setTypes);
                }

                query.addCriteria(Criteria.where("type").in(suffixTypes));
            } else if (!setTypes.isEmpty()) {
                query.addCriteria(Criteria.where("type").in(setTypes));
            }
        } else {
            var excludedTypes = handlerConfiguration
                .getTypeToIdentifierSuffixMapping()
                .keySet()
                .stream()
                .map(ExportPublicationType::fromStringValue)
                .collect(Collectors.toList());

            if (setTypes.isEmpty()) {
                query.addCriteria(Criteria.where("type").nin(excludedTypes));
            } else {
                var allowedTypes = new ArrayList<>(setTypes);
                allowedTypes.removeAll(excludedTypes);
                query.addCriteria(Criteria.where("type").in(allowedTypes));
            }
        }

        if (identifier.contains(IdentifierUtil.legacyIdentifierPrefix)) {
            query.addCriteria(
                Criteria.where("old_id").in(OAIPMHParseUtility.parseBISISID(identifier)));
        } else if (identifier.contains(IdentifierUtil.identifierPrefix)) {
            query.addCriteria(
                Criteria.where("database_id").is(OAIPMHParseUtility.parseBISISID(identifier)));
        } else {
            // TODO: We could also throw an error here or simply join with upper clause
            query.addCriteria(
                Criteria.where("database_id").is(OAIPMHParseUtility.parseBISISID(identifier)));
        }

        Criteria institutionCriteria;

        if (handlerConfiguration.exportOnlyActiveEmployees()) {
            institutionCriteria = Criteria.where("actively_related_institution_ids")
                .in(getAllOUSubUnitsIds(
                    Integer.parseInt(handlerConfiguration.internalInstitutionId())));
        } else {
            var ouIds = getAllOUSubUnitsIds(
                Integer.parseInt(handlerConfiguration.internalInstitutionId()));

            var employmentCriteria = new ArrayList<Criteria>();
            employmentCriteria.add(
                Criteria.where("related_institution_ids").in(ouIds)
            );

            if (Boolean.TRUE.equals(includeActiveEmployments)) {
                employmentCriteria.add(
                    Criteria.where("actively_related_institution_ids").in(ouIds)
                );
            }

            if (Boolean.TRUE.equals(includeYearOfPublicationEmployments)) {
                employmentCriteria.add(
                    Criteria.where("year_of_publication_institution_ids").in(ouIds)
                );
            }

            if (employmentCriteria.size() == 1) {
                institutionCriteria = employmentCriteria.getFirst(); // no need for OR
            } else {
                institutionCriteria = new Criteria().orOperator(
                    employmentCriteria.toArray(new Criteria[0])
                );
            }
        }

        var contentCriteria = new ArrayList<Criteria>();
        contentCriteria.add(institutionCriteria);
        contentCriteria.addAll(
            constructSetFilterCriteria(parseConcreteTypeFilters(setConfiguration),
                parseAdditionalFilters(setConfiguration)));

        // A tombstone carries no relations, so a list and this record agree about a deletion.
        query.addCriteria(new Criteria().orOperator(
            contentCriteria.size() == 1 ? contentCriteria.getFirst() :
                new Criteria().andOperator(contentCriteria.toArray(new Criteria[0])),
            Criteria.where("deleted").is(true)
        ));
        query.limit(1);

        return Optional.ofNullable(mongoTemplate.findOne(query, entityClass));
    }

    private <E> Page<E> findRequestedRecords(
        Class<E> entityClass, String from, String until, int page,
        ExportHandlersConfigurationLoader.Handler handlerConfiguration,
        List<ExportPublicationType> publicationTypeFilters,
        HashMap<String, List<String>> concreteTypeFilters,
        HashMap<String, String> additionalFilters,
        Boolean includeActiveEmployments,
        Boolean includeYearOfPublicationEmployments) {
        List<Criteria> rootCriteria = new ArrayList<>();
        List<Criteria> contentCriteria = new ArrayList<>();

        rootCriteria.add(
            Criteria.where("last_updated")
                .gte(Date.valueOf(LocalDate.parse(from, DateTimeFormatter.ISO_DATE)))
                .lte(Date.valueOf(LocalDate.parse(until, DateTimeFormatter.ISO_DATE)))
        );

        var ouIds = getAllOUSubUnitsIds(
            Integer.parseInt(handlerConfiguration.internalInstitutionId()));

        if (handlerConfiguration.exportOnlyActiveEmployees()) {
            contentCriteria.add(
                Criteria.where("actively_related_institution_ids").in(ouIds)
            );
        } else {
            var employmentCriteria = new ArrayList<Criteria>();

            employmentCriteria.add(
                Criteria.where("related_institution_ids").in(ouIds)
            );

            if (Boolean.TRUE.equals(includeActiveEmployments)) {
                employmentCriteria.add(
                    Criteria.where("actively_related_institution_ids").in(ouIds)
                );
            }

            if (Boolean.TRUE.equals(includeYearOfPublicationEmployments)) {
                employmentCriteria.add(
                    Criteria.where("year_of_publication_institution_ids").in(ouIds)
                );
            }

            if (employmentCriteria.size() == 1) {
                contentCriteria.add(employmentCriteria.getFirst());
            } else {
                contentCriteria.add(new Criteria().orOperator(
                    employmentCriteria.toArray(new Criteria[0])
                ));
            }
        }

        if (!publicationTypeFilters.isEmpty()) {
            rootCriteria.add(Criteria.where("type").in(publicationTypeFilters));
        }

        contentCriteria.addAll(
            constructSetFilterCriteria(concreteTypeFilters, additionalFilters));

        // A tombstone carries no metadata, so the harvester still learns of the deletion.
        if (!contentCriteria.isEmpty()) {
            rootCriteria.add(new Criteria().orOperator(
                new Criteria().andOperator(contentCriteria.toArray(new Criteria[0])),
                Criteria.where("deleted").is(true)
            ));
        }

        Query query = new Query();
        query.addCriteria(new Criteria().andOperator(
            rootCriteria.toArray(new Criteria[0])
        ));

        var totalCount = mongoTemplate.count(query, entityClass);

        var pageRequest = PageRequest.of(page, PAGE_SIZE);
        query.with(pageRequest);

        var records = mongoTemplate.find(query, entityClass);

        return new PageImpl<>(records, pageRequest, totalCount);
    }

    private List<ExportPublicationType> parsePublicationTypeFilters(
        ExportHandlersConfigurationLoader.Set setConfiguration) {
        var publicationTypeFilters = new ArrayList<ExportPublicationType>();
        if (Objects.isNull(setConfiguration) ||
            Objects.isNull(setConfiguration.publicationTypes())) {
            return publicationTypeFilters;
        }

        Arrays.stream(setConfiguration.publicationTypes().split(",")).forEach(stringType ->
            publicationTypeFilters.add(ExportPublicationType.fromStringValue(stringType)));

        return publicationTypeFilters;
    }

    private HashMap<String, List<String>> parseConcreteTypeFilters(
        ExportHandlersConfigurationLoader.Set setConfiguration) {
        var concreteTypeFilters = new HashMap<String, List<String>>();
        if (Objects.isNull(setConfiguration) ||
            Objects.isNull(setConfiguration.concreteTypeFilters())) {
            return concreteTypeFilters;
        }

        Arrays.stream(setConfiguration.concreteTypeFilters().split(";")).forEach(filter -> {
            var filterParts = filter.split(":");
            var stringTypes = filterParts[1].split(",");
            concreteTypeFilters.put(filterParts[0], Arrays.stream(stringTypes).toList());
        });

        return concreteTypeFilters;
    }

    private HashMap<String, String> parseAdditionalFilters(
        ExportHandlersConfigurationLoader.Set setConfiguration) {
        var additionalFilters = new HashMap<String, String>();
        if (Objects.isNull(setConfiguration) ||
            Objects.isNull(setConfiguration.additionalFilters())) {
            return additionalFilters;
        }

        Arrays.stream(setConfiguration.additionalFilters().split(";")).forEach(filter -> {
            var filterParts = filter.split("=", 2);
            additionalFilters.put(filterParts[0], filterParts[1]);
        });

        return additionalFilters;
    }

    private List<Criteria> constructSetFilterCriteria(
        Map<String, List<String>> concreteTypeFilters, Map<String, String> additionalFilters) {
        var criteria = new ArrayList<Criteria>();

        additionalFilters.forEach(
            (field, value) -> criteria.add(additionalFilterCriteria(field, value)));

        if (!concreteTypeFilters.isEmpty()) {
            List<Criteria> fieldBlocks = new ArrayList<>();

            concreteTypeFilters.forEach((field, types) -> {
                fieldBlocks.add(new Criteria().orOperator(
                    Criteria.where(field).in(types),
                    Criteria.where(field).exists(false)
                ));
            });

            criteria.add(new Criteria().andOperator(
                fieldBlocks.toArray(new Criteria[0])
            ));
        }

        return criteria;
    }

    /**
     * Builds one filter of the set. A field name that ends with a question mark marks the filter
     * as optional, so a record that does not have the field at all still matches. Use it for a
     * field that a snapshot of an earlier build cannot have, and never for a field that decides
     * whether a record may be published.
     */
    private Criteria additionalFilterCriteria(String field, String value) {
        var optional = field.endsWith("?");
        var name = optional ? field.substring(0, field.length() - 1) : field;

        var criteria = value.startsWith("bool:") ?
            Criteria.where(name).is(Boolean.parseBoolean(value.substring(5))) :
            Criteria.where(name).is(value);

        if (!optional) {
            return criteria;
        }

        return new Criteria().orOperator(criteria, Criteria.where(name).exists(false));
    }

    private HashSet<Integer> getAllOUSubUnitsIds(Integer organisationUnitId) {
        return new HashSet<>(
            organisationUnitService.getOrganisationUnitIdsFromSubHierarchy(organisationUnitId));
    }

    @Override
    public Identify identifyHandler(String handler) {
        var handlerConfiguration =
            ExportHandlersConfigurationLoader.getHandlerByIdentifier(handler);
        if (handlerConfiguration.isEmpty()) {
            throw new LoadingException("No handler with identifier " + handler);
        }

        var identify = new Identify();
        identify.setBaseURL(baseUrl + "/api/export/" + handler);
        identify.setRepositoryName(repositoryName);
        identify.setProtocolVersion("2.0");
        identify.setAdminEmail(adminEmail);

        var earliestDocument = findEarliestDocument(
            Integer.parseInt(handlerConfiguration.get().internalInstitutionId()));
        earliestDocument.ifPresent(
            exportDocument -> identify.setEarliestDatestamp(
                exportDocument.getLastUpdated().toInstant().atZone(java.time.ZoneId.systemDefault())
                    .toLocalDate().toString()));

        identify.setDeletedRecord("persistent");
        identify.setGranularity("YYYY-MM-DD");
        identify.setCompression(List.of("gzip", "deflate"));

        var service = getServiceDescription(identify, handlerConfiguration.get());

        var oaiIdentifier = new OAIIdentifier();
        oaiIdentifier.setScheme("oai");
        oaiIdentifier.setRepositoryIdentifier(repositoryName.replace(" ", "."));
        oaiIdentifier.setDelimiter(":");
        oaiIdentifier.setSampleIdentifier(
            "oai:" + repositoryName.replace(" ", ".") + ":Publications/" +
                IdentifierUtil.identifierPrefix + "1000");

        var toolkit = new Toolkit();
        toolkit.setTitle("Sci2Zero Alliance Custom implementation");
        toolkit.setAuthor(
            new Toolkit.Author("Sci2Zero team", "info@sci2zero.org", "Science 2.0 Alliance"));
        toolkit.setVersion("1.1.0");

        var serviceDescription = new Description();
        serviceDescription.setService(service);
        var identifierDescription = new Description();
        identifierDescription.setOaiIdentifier(oaiIdentifier);
        var toolkitDescription = new Description();
        toolkitDescription.setToolkit(toolkit);

        identify.getDescription()
            .addAll(List.of(serviceDescription, identifierDescription, toolkitDescription));

        return identify;
    }

    private Optional<ExportDocument> findEarliestDocument(int internalInstitutionId) {
        Query query = new Query();
        query.addCriteria(Criteria.where("relatedInstitutionIds").in(internalInstitutionId));
        query.with(Sort.by(Sort.Direction.ASC, "last_updated"));
        query.limit(1);

        ExportDocument earliestDocument = mongoTemplate.findOne(query, ExportDocument.class);
        return Optional.ofNullable(earliestDocument);
    }

    @NotNull
    private ServiceDescription getServiceDescription(Identify identify,
                                                     ExportHandlersConfigurationLoader.Handler handler) {
        var service = new ServiceDescription();
        service.setCompatibility(
            "https://www.openaire.eu/cerif-profile/vocab/OpenAIRE_Service_Compatibility#1.1");
        service.setAcronym(repositoryName.replace(" ", "."));
        service.setName(new Name(handler.handlerLanguage(), handler.handlerName()));
        service.setDescription(
            new ServiceDescriptionContent(handler.handlerLanguage(), handler.handlerDescription()));
        service.setWebsiteURL(frontendUrl);
        service.setOaiPMHBaseURL(identify.getBaseURL());
        return service;
    }

    @Override
    public ListSets listSetsForHandler(String handler) {
        var handlerConfiguration =
            ExportHandlersConfigurationLoader.getHandlerByIdentifier(handler);
        if (handlerConfiguration.isEmpty()) {
            throw new LoadingException("No handler with identifier " + handler);
        }

        var listSets = new ListSets();
        handlerConfiguration.get().sets().forEach(set -> {
            var newSet = new Set();
            newSet.setSetName(set.setName());
            newSet.setSetSpec(set.setSpec());
            listSets.getSet().add(newSet);
        });

        return listSets;
    }

    @Override
    public ListMetadataFormats listMetadataFormatsForHandler(String handler) {
        var handlerConfiguration =
            ExportHandlersConfigurationLoader.getHandlerByIdentifier(handler);
        if (handlerConfiguration.isEmpty()) {
            throw new LoadingException("No handler with identifier " + handler);
        }

        var listMetadataFormats = new ListMetadataFormats();
        handlerConfiguration.get().metadataFormats().forEach(format -> {
            var newMetadataFormat = new MetadataFormat();
            newMetadataFormat.setMetadataPrefix(format);
            setCommonMetadataFormatFields(format, newMetadataFormat);
            listMetadataFormats.getMetadataFormat().add(newMetadataFormat);
        });

        return listMetadataFormats;
    }

    private void setCommonMetadataFormatFields(String format, MetadataFormat metadataFormat) {
        var exportFormatEnum = ExportDataFormat.fromStringValue(format);
        metadataFormat.setSchema(exportFormatEnum.getSchema());
        metadataFormat.setMetadataNamespace(exportFormatEnum.getNamespace());
    }

    private ResumptionToken constructResumptionToken(String from, String until, int page,
                                                     String set, String format,
                                                     long completeListSize,
                                                     ExportHandlersConfigurationLoader.Handler handler) {
        var tokenId = UUID.randomUUID().toString();
        var newToken =
            new ResumptionToken(
                Strings.join(List.of(from, until, set, String.valueOf(page + 1), format, tokenId),
                    '!'),
                Date.from(
                    LocalDateTime.now()
                        .plus(Duration.ofMinutes((handler.tokenExpirationTimeMinutes())))
                        .atZone(ZoneId.systemDefault())
                        .toInstant()),
                page * PAGE_SIZE, completeListSize);

        mongoTemplate.save(
            new ResumptionTokenStash(null, newToken.getValue(), newToken.getExpirationDate()));
        return newToken;
    }

    private String constructRecordIdentifier(
        ExportHandlersConfigurationLoader.Handler handlerConfig,
        BaseExportEntity entity,
        String repositoryName,
        ExportHandlersConfigurationLoader.Set matchedSet) {
        String basePrefix = "oai:" + repositoryName.replace(" ", ".") + ":";

        String setSpecPrefix = !matchedSet.identifierSetSpec().isBlank()
            ? matchedSet.identifierSetSpec() + "/"
            : "";

        String identifierPrefix =
            (handlerConfig.supportLegacyIdentifiers() && !entity.getOldIds().isEmpty())
                ? IdentifierUtil.legacyIdentifierPrefix
                : IdentifierUtil.identifierPrefix;

        var entityId = getEntityIdentifier(handlerConfig, entity);

        var identifierTypeSuffix = "";
        if (entity instanceof ExportDocument) {
            identifierTypeSuffix = handlerConfig.getTypeToIdentifierSuffixMapping()
                .getOrDefault(((ExportDocument) entity).getType().name(), "");
        }

        return basePrefix + setSpecPrefix + identifierPrefix + entityId + identifierTypeSuffix;
    }

    private Integer getEntityIdentifier(ExportHandlersConfigurationLoader.Handler handlerConfig,
                                        BaseExportEntity entity) {
        if (handlerConfig.supportLegacyIdentifiers() && !entity.getOldIds().isEmpty()) {
            return entity.getOldIds().stream().findFirst().get();
        }
        return entity.getDatabaseId();
    }
}
