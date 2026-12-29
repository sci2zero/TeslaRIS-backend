package rs.teslaris.importer.service.impl;

import jakarta.annotation.Nullable;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.bson.types.ObjectId;
import org.jetbrains.annotations.NotNull;
import org.slf4j.MDC;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.mongodb.core.FindAndModifyOptions;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rs.teslaris.core.annotation.Traceable;
import rs.teslaris.core.converter.commontypes.FlexibleDateConverter;
import rs.teslaris.core.converter.person.PersonConverter;
import rs.teslaris.core.dto.commontypes.FlexibleDateDTO;
import rs.teslaris.core.dto.commontypes.GeoLocationDTO;
import rs.teslaris.core.dto.commontypes.MultilingualContentDTO;
import rs.teslaris.core.dto.document.ConferenceDTO;
import rs.teslaris.core.dto.document.Importable;
import rs.teslaris.core.dto.document.JournalDTO;
import rs.teslaris.core.dto.document.JournalPublicationResponseDTO;
import rs.teslaris.core.dto.document.ProceedingsDTO;
import rs.teslaris.core.dto.document.ProceedingsPublicationDTO;
import rs.teslaris.core.dto.document.PublicationSeriesDTO;
import rs.teslaris.core.dto.institution.OrganisationUnitDTO;
import rs.teslaris.core.dto.institution.OrganisationUnitRequestDTO;
import rs.teslaris.core.dto.person.ContactDTO;
import rs.teslaris.core.dto.person.ImportPersonDTO;
import rs.teslaris.core.dto.person.PersonNameDTO;
import rs.teslaris.core.dto.person.PersonResponseDTO;
import rs.teslaris.core.indexmodel.DocumentPublicationIndex;
import rs.teslaris.core.indexmodel.DocumentPublicationType;
import rs.teslaris.core.indexrepository.DocumentPublicationIndexRepository;
import rs.teslaris.core.model.commontypes.ApproveStatus;
import rs.teslaris.core.model.commontypes.FlexibleDate;
import rs.teslaris.core.model.document.ArticleCollectionSeriesType;
import rs.teslaris.core.model.document.Conference;
import rs.teslaris.core.model.document.Document;
import rs.teslaris.core.model.document.PublicationSeries;
import rs.teslaris.core.model.person.Employment;
import rs.teslaris.core.model.person.InvolvementType;
import rs.teslaris.core.model.person.PersonName;
import rs.teslaris.core.model.person.PersonNameType;
import rs.teslaris.core.model.user.User;
import rs.teslaris.core.model.user.UserRole;
import rs.teslaris.core.repository.document.JournalPublicationRepository;
import rs.teslaris.core.repository.document.ProceedingsPublicationRepository;
import rs.teslaris.core.service.interfaces.commontypes.CountryService;
import rs.teslaris.core.service.interfaces.commontypes.LanguageTagService;
import rs.teslaris.core.service.interfaces.document.ConferenceService;
import rs.teslaris.core.service.interfaces.document.DocumentPublicationService;
import rs.teslaris.core.service.interfaces.document.JournalService;
import rs.teslaris.core.service.interfaces.document.ProceedingsService;
import rs.teslaris.core.service.interfaces.document.PublicationSeriesService;
import rs.teslaris.core.service.interfaces.institution.OrganisationUnitService;
import rs.teslaris.core.service.interfaces.person.PersonService;
import rs.teslaris.core.util.email.EmailUtil;
import rs.teslaris.core.util.exceptionhandling.exception.NotFoundException;
import rs.teslaris.core.util.exceptionhandling.exception.RecordAlreadyLoadedException;
import rs.teslaris.core.util.search.StringUtil;
import rs.teslaris.core.util.session.SessionUtil;
import rs.teslaris.core.util.session.TraceMDCKeys;
import rs.teslaris.importer.dto.IgnoredImportDTO;
import rs.teslaris.importer.model.common.DocumentImport;
import rs.teslaris.importer.model.common.Event;
import rs.teslaris.importer.model.common.MultilingualContent;
import rs.teslaris.importer.model.common.OrganisationUnit;
import rs.teslaris.importer.model.common.Person;
import rs.teslaris.importer.model.common.PersonDocumentContribution;
import rs.teslaris.importer.model.converter.load.publication.JournalPublicationConverter;
import rs.teslaris.importer.model.converter.load.publication.ProceedingsPublicationConverter;
import rs.teslaris.importer.service.interfaces.CommonLoader;
import rs.teslaris.importer.service.interfaces.LoadingConfigurationService;
import rs.teslaris.importer.utility.DataSet;
import rs.teslaris.importer.utility.LoadProgressReport;
import rs.teslaris.importer.utility.ProgressReportUtility;

@Service
@RequiredArgsConstructor
@Traceable
@Transactional
@Slf4j
public class CommonLoaderImpl implements CommonLoader {

    private static final Pattern YEAR_PATTERN = Pattern.compile("\\d{4}");

    private static final Object institutionLock = new Object();

    private static final Object institutionIdentifiersLock = new Object();

    private static final Object personLock = new Object();

    private static final Object journalLock = new Object();

    private static final Object eventLock = new Object();

    private final MongoTemplate mongoTemplate;

    private final JournalPublicationConverter journalPublicationConverter;

    private final ProceedingsPublicationConverter proceedingsPublicationConverter;

    private final OrganisationUnitService organisationUnitService;

    private final JournalService journalService;

    private final ConferenceService conferenceService;

    private final ProceedingsService proceedingsService;

    private final LanguageTagService languageTagService;

    private final PublicationSeriesService publicationSeriesService;

    private final CountryService countryService;

    private final PersonService personService;

    private final LoadingConfigurationService loadingConfigurationService;

    private final DocumentPublicationService documentPublicationService;

    private final DocumentPublicationIndexRepository documentPublicationIndexRepository;

    private final JournalPublicationRepository journalPublicationRepository;

    private final ProceedingsPublicationRepository proceedingsPublicationRepository;

    private final EmailUtil emailUtil;


    @Override
    public <R> R loadRecordsWizard(Integer userId, Integer institutionId, String recordId) {
        int maxRetries = 10;
        int retryCount = 0;

        while (retryCount < maxRetries) {
            Query query = new Query();
            if (Objects.nonNull(institutionId)) {
                query.addCriteria(Criteria.where("import_institutions_id").in(institutionId));
            } else {
                query.addCriteria(Criteria.where("import_users_id").in(userId));
            }
            query.addCriteria(Criteria.where("is_loaded").is(false));

            if (StringUtil.valueExists(recordId)) {
                query.addCriteria(
                    Criteria.where("_id").gte(new ObjectId(recordId)));
            } else {
                var progressReport =
                    ProgressReportUtility.getProgressReport(DataSet.DOCUMENT_IMPORTS, userId,
                        institutionId,
                        mongoTemplate);
                if (Objects.nonNull(progressReport)) {
                    query.addCriteria(
                        Criteria.where("_id").gte(progressReport.getLastLoadedId()));
                } else {
                    query.addCriteria(Criteria.where("identifier").gte(""));
                }
            }

            query.limit(1);

            try {
                return findAndConvertEntity(query, userId, institutionId);
            } catch (IllegalStateException e) {
                log.error(
                    "Illegal state detected while performing import. {} Skipping and removing user from record if applicable...",
                    e.getMessage());
                emailUtil.sendUnhandledExceptionEmail(
                    "IMPORT ERROR",
                    MDC.get(TraceMDCKeys.UNHANDLED_TRACING_CONTEXT_ID),
                    "GET", "/load-wizard", e, true);
                skipRecord(userId, institutionId, true);
            }

            retryCount++;
        }

        return null; // should never return this
    }

    @Override
    public <R> R loadSkippedRecordsWizard(Integer userId, Integer institutionId) {
        ProgressReportUtility.resetProgressReport(DataSet.DOCUMENT_IMPORTS, userId, institutionId,
            mongoTemplate);
        return loadRecordsWizard(userId, institutionId, null);
    }

    @Override
    public void skipRecord(Integer userId, Integer institutionId, Boolean removeFromRecord) {
        var progressReport =
            Objects.requireNonNullElse(
                ProgressReportUtility.getProgressReport(DataSet.DOCUMENT_IMPORTS, userId,
                    institutionId, mongoTemplate),
                new LoadProgressReport("1", new ObjectId(ProgressReportUtility.DEFAULT_HEX_ID),
                    userId,
                    institutionId,
                    DataSet.DOCUMENT_IMPORTS));

        if (removeFromRecord && SessionUtil.isUserLoggedIn() &&
            Objects.requireNonNull(SessionUtil.getLoggedInUser()).getAuthority().getName()
                .equals(UserRole.RESEARCHER.name())) {
            Query currentRecordQuery = new Query();
            currentRecordQuery.addCriteria(
                Criteria.where("_id")
                    .is(new ObjectId(progressReport.getLastLoadedId().toHexString())));

            var currentRecord = mongoTemplate.findOne(currentRecordQuery, DocumentImport.class);
            if (Objects.nonNull(currentRecord)) {
                currentRecord.getImportUsersId().remove(userId);

                mongoTemplate.save(currentRecord);
            }
        }

        Query nextRecordQuery = new Query();
        if (Objects.nonNull(institutionId)) {
            nextRecordQuery.addCriteria(Criteria.where("import_institutions_id").in(institutionId));
        } else {
            nextRecordQuery.addCriteria(Criteria.where("import_users_id").in(userId));
        }
        nextRecordQuery.addCriteria(Criteria.where("is_loaded").is(false));
        nextRecordQuery.addCriteria(
            Criteria.where("_id").gt(new ObjectId(progressReport.getLastLoadedId().toHexString())));

        var nextRecord = mongoTemplate.findOne(nextRecordQuery, DocumentImport.class);
        if (Objects.nonNull(nextRecord)) {
            Method getIdMethod, getIdentifierMethod;
            try {
                getIdentifierMethod = DocumentImport.class.getMethod("getIdentifier");
                getIdMethod = DocumentImport.class.getMethod("getId");
                progressReport.setLastLoadedIdentifier(
                    (String) getIdentifierMethod.invoke(nextRecord));
                progressReport.setLastLoadedId(
                    new ObjectId((String) getIdMethod.invoke(nextRecord)));
            } catch (NoSuchMethodException | InvocationTargetException | IllegalAccessException e) {
                return;
            }
        } else {
            progressReport.setLastLoadedIdentifier("");
            progressReport.setLastLoadedId(new ObjectId(ProgressReportUtility.DEFAULT_HEX_ID));
        }

        ProgressReportUtility.deleteProgressReport(
            DataSet.DOCUMENT_IMPORTS, userId, institutionId, mongoTemplate);
        mongoTemplate.save(progressReport);
    }

    @Override
    public void ignoreRecord(Integer userId, Integer institutionId) {
        var progressReport =
            ProgressReportUtility.getProgressReport(DataSet.DOCUMENT_IMPORTS, userId,
                institutionId, mongoTemplate);
        if (Objects.isNull(progressReport)) {
            throw new NotFoundException("No entity is being loaded at the moment.");
        }

        var query = new Query(Criteria.where("_id")
            .is(new ObjectId(progressReport.getLastLoadedId().toHexString())));
        var update = new Update()
            .set("loaded", true)
            .set("ignored", true);

        var result = mongoTemplate.updateFirst(query, update, DocumentImport.class);
        if (result.getMatchedCount() == 0) {
            throw new NotFoundException("No entity is being loaded at the moment.");
        }

        log.info("Import record {} permanently ignored by user {}.",
            progressReport.getLastLoadedIdentifier(), userId);

        skipRecord(userId, institutionId, false);
    }

    @Override
    public Page<IgnoredImportDTO> findIgnoredRecords(Integer institutionId, Pageable pageable) {
        var query = new Query(Criteria.where("is_ignored").is(true));
        if (Objects.nonNull(institutionId)) {
            query.addCriteria(Criteria.where("import_institutions_id").in(institutionId));
        }

        var total = mongoTemplate.count(query, DocumentImport.class);

        query.fields()
            .include("title")
            .include("contributors")
            .include("publication_type")
            .include("document_date")
            .include("doi");
        query.with(PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(),
            Sort.by(Sort.Direction.DESC, "_id")));

        var content = mongoTemplate.find(query, DocumentImport.class).stream()
            .map(this::toIgnoredImportDTO)
            .toList();

        return new PageImpl<>(content, pageable, total);
    }

    @Override
    public void restoreIgnoredRecord(String recordId) {
        if (!ObjectId.isValid(recordId)) {
            throw new NotFoundException("Ignored import record with given ID does not exist.");
        }

        var query = new Query(Criteria.where("_id").is(new ObjectId(recordId))
            .and("is_ignored").is(true));
        var update = new Update()
            .set("loaded", false)
            .set("ignored", false);

        var result = mongoTemplate.updateFirst(query, update, DocumentImport.class);
        if (result.getMatchedCount() == 0) {
            throw new NotFoundException("Ignored import record with given ID does not exist.");
        }

        log.info("Ignored import record {} restored for loading.", recordId);
    }

    private IgnoredImportDTO toIgnoredImportDTO(DocumentImport record) {
        var titles = Objects.requireNonNullElse(record.getTitle(),
            new ArrayList<MultilingualContent>());

        var titleSr = titles.stream()
            .filter(title -> "SR".equalsIgnoreCase(title.getLanguageTag()))
            .map(MultilingualContent::getContent)
            .findFirst()
            .orElse(null);
        var titleOther = titles.stream()
            .filter(title -> !"SR".equalsIgnoreCase(title.getLanguageTag()))
            .map(MultilingualContent::getContent)
            .findFirst()
            .orElse(titleSr);

        var authorNames = Objects.requireNonNullElse(record.getContributions(),
                new ArrayList<PersonDocumentContribution>())
            .stream()
            .sorted(Comparator.comparing(PersonDocumentContribution::getOrderNumber,
                Comparator.nullsLast(Comparator.naturalOrder())))
            .map(contribution -> Objects.nonNull(contribution.getPerson()) ?
                contribution.getPerson().getName() : null)
            .filter(Objects::nonNull)
            .map(name -> Stream.of(name.getFirstName(), name.getMiddleName(), name.getLastName())
                .filter(StringUtil::valueExists)
                .collect(Collectors.joining(" ")))
            .filter(name -> !name.isBlank())
            .collect(Collectors.joining("; "));

        return new IgnoredImportDTO(
            record.getId(),
            Objects.requireNonNullElse(titleSr, Objects.requireNonNullElse(titleOther, "")),
            Objects.requireNonNullElse(titleOther, ""),
            authorNames,
            Objects.nonNull(record.getPublicationType()) ? record.getPublicationType().name() :
                null,
            extractYear(record.getDocumentDate()),
            record.getDoi());
    }

    @Nullable
    private Integer extractYear(String documentDate) {
        if (!StringUtil.valueExists(documentDate)) {
            return null;
        }

        var matcher = YEAR_PATTERN.matcher(documentDate);
        return matcher.find() ? Integer.parseInt(matcher.group()) : null;
    }

    @Override
    public void markRecordAsLoaded(Integer userId, Integer institutionId, Integer oldDocumentId,
                                   Integer newDocumentId) {
        var progressReport =
            Objects.requireNonNullElse(
                ProgressReportUtility.getProgressReport(DataSet.DOCUMENT_IMPORTS, userId,
                    institutionId,
                    mongoTemplate),
                new LoadProgressReport("1", new ObjectId(ProgressReportUtility.DEFAULT_HEX_ID),
                    userId,
                    institutionId,
                    DataSet.DOCUMENT_IMPORTS));

        Query query = new Query();
        query.addCriteria(
            Criteria.where("identifier").is(progressReport.getLastLoadedIdentifier()));
        if (Objects.nonNull(institutionId)) {
            query.addCriteria(Criteria.where("import_institutions_id").is(institutionId));
        } else {
            query.addCriteria(Criteria.where("import_users_id").is(userId));
        }
        query.addCriteria(Criteria.where("loaded").is(false));

        var entityClass = DataSet.getClassForValue(DataSet.DOCUMENT_IMPORTS.getStringValue());

        var updateOperation = new Update();
        updateOperation.set("loaded", true);

        var updatedRecord = mongoTemplate.findAndModify(query, updateOperation,
            new FindAndModifyOptions().returnNew(true).upsert(false),
            entityClass);

        if (Objects.isNull(updatedRecord)) {
            throw new RecordAlreadyLoadedException("recordAlreadyLoadedMessage");
        }

        updatePersonInvolvements((DocumentImport) updatedRecord);

        handleDeduplication(oldDocumentId, (DocumentImport) updatedRecord);

        migrateInternalIdentifiers(newDocumentId, (DocumentImport) updatedRecord);
    }

    @Override
    public Integer countRemainingDocumentsForLoading(Integer userId, Integer institutionId) {
        var countQuery = new Query();
        countQuery.addCriteria(Criteria.where("loaded").is(false));
        if (Objects.nonNull(institutionId)) {
            countQuery.addCriteria(Criteria.where("import_institutions_id").in(institutionId));
        } else {
            countQuery.addCriteria(Criteria.where("import_users_id").in(userId));
        }

        return Math.toIntExact(mongoTemplate.count(countQuery, DocumentImport.class));
    }

    @Override
    public OrganisationUnitDTO createInstitution(String importId, Integer userId,
                                                 Integer institutionId) {
        var isUnmanagedLoading = isLoadedAsUnmanagedEntity(userId, institutionId);
        var currentlyLoadedEntity = retrieveCurrentlyLoadedEntity(userId, institutionId);

        if (Objects.isNull(currentlyLoadedEntity)) {
            throw new NotFoundException("No entity is being loaded at the moment.");
        }

        for (var contribution : currentlyLoadedEntity.getContributions()) {
            for (var institution : contribution.getInstitutions()) {
                if (institution.getImportId().equals(importId) && Objects.isNull(
                    organisationUnitService.findOrganisationUnitByImportId(importId))) {

                    if (isUnmanagedLoading) {
                        return new OrganisationUnitDTO() {{
                            setName(new ArrayList<>());
                            setMultilingualContent(getName(), institution.getName());
                        }};
                    }

                    return createLoadedInstitution(institution);
                }
            }
        }

        throw new NotFoundException("Institution with given import ID is not loaded.");
    }

    @Override
    public PersonResponseDTO createPerson(String importId, Integer userId,
                                          Integer institutionId) {
        var isUnmanagedLoading = isLoadedAsUnmanagedEntity(userId, institutionId);
        var currentlyLoadedEntity = retrieveCurrentlyLoadedEntity(userId, institutionId);

        if (Objects.isNull(currentlyLoadedEntity)) {
            throw new NotFoundException("No entity is being loaded at the moment.");
        }

        for (var contribution : currentlyLoadedEntity.getContributions()) {
            if (contribution.getPerson().getImportId().equals(importId) &&
                Objects.isNull(personService.findPersonByImportIdentifier(importId))) {

                if (isUnmanagedLoading) {
                    return new PersonResponseDTO() {{
                        setPersonName(new PersonNameDTO(null,
                            contribution.getPerson().getName().getFirstName(),
                            contribution.getPerson().getName().getMiddleName(),
                            contribution.getPerson().getName().getLastName(), null, null,
                            PersonNameType.DISPLAY_NAME));
                    }};
                }

                var savedPerson = createLoadedPerson(contribution.getPerson());

                var pastContributionInstitutionIdentifiers = new HashSet<String>();
                contribution.getInstitutions().forEach(institution -> {
                    if (pastContributionInstitutionIdentifiers.contains(
                        institution.getImportId())) {
                        return;
                    }

                    var institutionIndex =
                        organisationUnitService.findOrganisationUnitByImportId(
                            institution.getImportId());

                    if (Objects.nonNull(institutionIndex)) {
                        var employmentInstitution =
                            organisationUnitService.findOne(institutionIndex.getDatabaseId());
                        var currentEmployment =
                            new Employment(null, null, ApproveStatus.APPROVED, new HashSet<>(),
                                InvolvementType.EMPLOYED_AT, new HashSet<>(), null,
                                employmentInstitution, false, new HashSet<>(), new HashSet<>(),
                                new HashSet<>(), new HashSet<>(), new HashSet<>(), null,
                                null, new HashSet<>(), null);
                        savedPerson.addInvolvement(currentEmployment);

                        pastContributionInstitutionIdentifiers.add(institution.getImportId());
                    }
                });

                personService.save(savedPerson);
                var personIndex = personService.indexPerson(savedPerson);
                personService.savePersonEmploymentHierarchyIds(savedPerson, personIndex);

                return PersonConverter.toDTO(savedPerson);
            }
        }

        throw new NotFoundException("Person with given import ID is not loaded.");
    }

    public void updatePersonInvolvements(DocumentImport currentlyLoadedEntity) {
        for (var contribution : currentlyLoadedEntity.getContributions()) {
            var scopusAuthorId = contribution.getPerson().getScopusAuthorId();

            var savedPersonIndex = personService.findPersonByImportIdentifier(scopusAuthorId);
            if (Objects.isNull(savedPersonIndex)) {
                continue; // does not exist because person is added as non-managed entity
            }

            var savedPerson = personService.findOne(savedPersonIndex.getDatabaseId());

            contribution.getInstitutions().forEach(institution -> {
                var institutionIndex =
                    organisationUnitService.findOrganisationUnitByImportId(
                        institution.getImportId());

                if (Objects.isNull(institutionIndex) ||
                    savedPerson.getInvolvements().stream().anyMatch(
                        i -> (i.getInvolvementType().equals(InvolvementType.EMPLOYED_AT) ||
                            i.getInvolvementType().equals(InvolvementType.HIRED_BY)) &&
                            Objects.nonNull(i.getOrganisationUnit()) &&
                            i.getOrganisationUnit().getId()
                                .equals(institutionIndex.getDatabaseId()))) {
                    return;
                }

                var employmentInstitution =
                    organisationUnitService.findOne(institutionIndex.getDatabaseId());
                var currentEmployment =
                    new Employment(null, null, ApproveStatus.APPROVED, new HashSet<>(),
                        InvolvementType.EMPLOYED_AT, new HashSet<>(), null,
                        employmentInstitution, false, new HashSet<>(), new HashSet<>(),
                        new HashSet<>(), new HashSet<>(), new HashSet<>(), null,
                        null, new HashSet<>(), null);
                savedPerson.addInvolvement(currentEmployment);
            });

            personService.save(savedPerson);

            var personIndex = personService.indexPerson(savedPerson);
            personService.savePersonEmploymentHierarchyIds(savedPerson, personIndex);
        }
    }

    /**
     * Stamps the document which the loaded record duplicates with the identifiers the record
     * carries. The identifier of the source the record came from always wins, while the
     * identifiers it picked up from other sources during enrichment only fill a gap. Sources
     * which have no dedicated identifier column keep their harvest key in the internal
     * identifiers only.
     */
    private void handleDeduplication(Integer oldDocumentId, DocumentImport updatedRecord) {
        if (Objects.isNull(oldDocumentId) || oldDocumentId <= 0) {
            return;
        }

        var potentialDuplicateIds = fetchPotentialDuplicateIds(updatedRecord);

        if (!potentialDuplicateIds.contains(oldDocumentId)) {
            return;
        }

        var oldDocument = documentPublicationService.findOne(oldDocumentId);
        var source = Objects.requireNonNullElse(updatedRecord.getSource(), "");

        var identifierSet = stampIdentifier(updatedRecord.getScopusId(),
            oldDocument.getScopusId(), oldDocument::setScopusId, "SCOPUS".equals(source));

        identifierSet |= stampIdentifier(updatedRecord.getOpenAlexId(),
            oldDocument.getOpenAlexId(), oldDocument::setOpenAlexId, "OPEN_ALEX".equals(source));

        identifierSet |= stampIdentifier(updatedRecord.getWebOfScienceId(),
            oldDocument.getWebOfScienceId(), oldDocument::setWebOfScienceId,
            "WEB_OF_SCIENCE".equals(source));

        if (identifierSet) {
            documentPublicationService.save(oldDocument);
        }
    }

    private boolean stampIdentifier(String harvestedIdentifier, String currentIdentifier,
                                    Consumer<String> setter, boolean fromMatchingSource) {
        if (!StringUtil.valueExists(harvestedIdentifier) ||
            (!fromMatchingSource && StringUtil.valueExists(currentIdentifier))) {
            return false;
        }

        var normalizedIdentifier = StringUtil.normalizeIdentifier(harvestedIdentifier);

        if (normalizedIdentifier.equals(currentIdentifier)) {
            return false;
        }

        setter.accept(normalizedIdentifier);
        return true;
    }

    private void migrateInternalIdentifiers(Integer newDocumentId, DocumentImport updatedRecord) {
        if (Objects.isNull(newDocumentId) || newDocumentId <= 0) {
            return;
        }

        var savedDocument = documentPublicationService.findOne(newDocumentId);
        var currentUser = SessionUtil.getLoggedInUser();
        if (Objects.isNull(currentUser)) {
            // Should never happen
            log.error(
                "CRITICAL: Unable to get current user when performing import, possible breach!");
            return;
        }

        if (!hasPermissionToModify(savedDocument, currentUser)) {
            return;
        }

        var internalIdentifiers = updatedRecord.getInternalIdentifiers();
        if (Objects.nonNull(internalIdentifiers) && !internalIdentifiers.isEmpty()) {
            savedDocument.getInternalIdentifiers().addAll(internalIdentifiers);
            documentPublicationService.save(savedDocument);
        }
    }

    private boolean hasPermissionToModify(Document savedDocument, User currentUser) {
        return isResearcherWithAccess(savedDocument, currentUser) ||
            isInstitutionalEditorWithAccess(savedDocument, currentUser);
    }

    private boolean isResearcherWithAccess(Document document, User user) {
        if (!UserRole.RESEARCHER.name().equals(user.getAuthority().getName())) {
            return false;
        }

        var personId = user.getPerson().getId();
        return document.getContributors().stream()
            .filter(c -> Objects.nonNull(c.getPerson()))
            .anyMatch(c -> c.getPerson().getId().equals(personId));
    }

    private boolean isInstitutionalEditorWithAccess(Document document, User user) {
        if (!UserRole.INSTITUTIONAL_EDITOR.name().equals(user.getAuthority().getName())) {
            return false;
        }

        if (Objects.isNull(user.getOrganisationUnit())) {
            return true; // Not bound to an institution, so not restricted to one either.
        }

        var institutionIds = organisationUnitService.getOrganisationUnitIdsFromSubHierarchy(
            user.getOrganisationUnit().getId());

        return document.getContributors().stream()
            .flatMap(c -> c.getInstitutions().stream())
            .map(rs.teslaris.core.model.institution.OrganisationUnit::getId)
            .anyMatch(institutionIds::contains);
    }

    private List<Integer> fetchPotentialDuplicateIds(DocumentImport record) {
        var doi = Objects.requireNonNullElse(record.getDoi(), "");
        var scopus =
            Objects.requireNonNullElse(record.getScopusId(), "");
        var openAlex =
            Objects.requireNonNullElse(record.getOpenAlexId(), "");
        var wos =
            Objects.requireNonNullElse(record.getWebOfScienceId(), "");
        var titles = record.getTitle().stream().map(
            MultilingualContent::getContent).toList();

        return documentPublicationService.findDocumentDuplicates(titles, doi, scopus, openAlex, wos,
                record.getInternalIdentifiers().stream().toList())
            .getContent()
            .stream().map(
                DocumentPublicationIndex::getDatabaseId).toList();
    }

    @Override
    public void prepareOldDocumentForOverwriting(Integer userId, Integer institutionId,
                                                 Integer oldDocumentId) {
        var currentlyLoadedEntity = retrieveCurrentlyLoadedEntity(userId, institutionId);

        if (Objects.isNull(currentlyLoadedEntity)) {
            throw new NotFoundException("No entity is being loaded at the moment.");
        }

        var potentialDuplicateIds = fetchPotentialDuplicateIds(currentlyLoadedEntity);
        if (potentialDuplicateIds.contains(oldDocumentId)) {
            var document = documentPublicationService.findOne(oldDocumentId);

            switch (currentlyLoadedEntity.getSource()) {
                case "SCOPUS":
                    document.setScopusId("");
                    break;
                case "OPEN_ALEX":
                    document.setOpenAlexId("");
                    break;
                case "WEB_OF_SCIENCE":
                    document.setWebOfScienceId("");
                    break;
            }

            documentPublicationService.save(document);
        }
    }

    @Override
    public Importable readEnrichmentMetadata(Integer documentId) {
        var index =
            documentPublicationIndexRepository.findDocumentPublicationIndexByDatabaseId(documentId);

        if (index.isEmpty()) {
            return new JournalPublicationResponseDTO();
        }

        if (index.get().getType().equals(DocumentPublicationType.JOURNAL_PUBLICATION.name())) {
            return rs.teslaris.core.converter.document.JournalPublicationConverter.toDTO(
                journalPublicationRepository.findById(documentId).get());
        } else if (index.get().getType()
            .equals(DocumentPublicationType.PROCEEDINGS_PUBLICATION.name())) {
            return rs.teslaris.core.converter.document.ProceedingsPublicationConverter.toDTO(
                proceedingsPublicationRepository.findById(documentId).get());
        }

        return new ProceedingsPublicationDTO();
    }

    @Override
    public PublicationSeriesDTO createJournal(String eIssn, String printIssn, Integer userId,
                                              Integer institutionId) {
        var currentlyLoadedEntity = retrieveCurrentlyLoadedEntity(userId, institutionId);

        if (Objects.isNull(currentlyLoadedEntity)) {
            throw new NotFoundException("No entity is being loaded at the moment.");
        }

        if ((Objects.nonNull(currentlyLoadedEntity.getEIssn()) &&
            currentlyLoadedEntity.getEIssn().equals(eIssn)) ||
            (Objects.nonNull(currentlyLoadedEntity.getPrintIssn()) &&
                currentlyLoadedEntity.getPrintIssn().equals(printIssn)) ||
            (Objects.isNull(currentlyLoadedEntity.getEIssn()) &&
                Objects.isNull(currentlyLoadedEntity.getPrintIssn()) &&
                eIssn.equals("NONE") && printIssn.equals("NONE"))) {
            return createJournal(currentlyLoadedEntity);
        }

        throw new NotFoundException("Journal with given ISSN is not loaded.");
    }

    @Override
    public ProceedingsDTO createProceedings(Integer userId, Integer institutionId) {
        var currentlyLoadedEntity = retrieveCurrentlyLoadedEntity(userId, institutionId);

        if (Objects.isNull(currentlyLoadedEntity)) {
            throw new NotFoundException("No entity is being loaded at the moment.");
        }

        var createdConference = createConference(currentlyLoadedEntity.getEvent());
        return createProceedings(currentlyLoadedEntity, createdConference.getId(),
            Objects.nonNull(createdConference.getDateFrom()) ?
                String.valueOf(createdConference.getDateFrom().getYear()) : "");
    }

    @Override
    public void updateManuallySelectedPersonIdentifiers(String importId, Integer selectedPersonId,
                                                        Integer userId, Integer institutionId) {
        var currentlyLoadedEntity = retrieveCurrentlyLoadedEntity(userId, institutionId);

        if (Objects.isNull(currentlyLoadedEntity)) {
            throw new NotFoundException("No entity is being loaded at the moment.");
        }

        for (var contribution : currentlyLoadedEntity.getContributions()) {
            var person = contribution.getPerson();
            if (importId.equals(person.getImportId())) {
                var savedPerson = personService.findOne(selectedPersonId);

                copyMissingPersonIdentifiers(person, savedPerson);
                personService.save(savedPerson);

                var personIndex = personService.indexPerson(savedPerson);
                personService.savePersonEmploymentHierarchyIds(savedPerson, personIndex);
                return;
            }
        }

        throw new NotFoundException(
            "Person with import ID " + importId + " not found among contributions.");
    }

    @Override
    public void updateManuallySelectedInstitutionIdentifiers(String importId,
                                                             Integer selectedInstitutionId,
                                                             Integer userId,
                                                             Integer institutionId) {
        var currentlyLoadedEntity = retrieveCurrentlyLoadedEntity(userId, institutionId);

        if (Objects.isNull(currentlyLoadedEntity)) {
            throw new NotFoundException("No entity is being loaded at the moment.");
        }

        for (var contribution : currentlyLoadedEntity.getContributions()) {
            for (var institution : contribution.getInstitutions()) {
                if (institution.getImportId().equals(importId)) {
                    synchronized (institutionIdentifiersLock) {
                        var savedInstitution =
                            organisationUnitService.findOne(selectedInstitutionId);

                        copyMissingInstitutionIdentifiers(institution, savedInstitution);
                        organisationUnitService.save(savedInstitution);
                        organisationUnitService.indexOrganisationUnit(savedInstitution,
                            savedInstitution.getId());
                    }

                    return;
                }
            }
        }

        throw new NotFoundException(
            "Institution with import ID " + importId +
                " not found among contribution affiliations.");
    }

    @Override
    public void updateManuallySelectedPublicationSeriesIdentifiers(String eIssn, String printIssn,
                                                                   Integer selectedPubSeriesId,
                                                                   Integer userId,
                                                                   Integer institutionId) {
        var currentlyLoadedEntity = retrieveCurrentlyLoadedEntity(userId, institutionId);

        if (Objects.isNull(currentlyLoadedEntity)) {
            throw new NotFoundException("No entity is being loaded at the moment.");
        }

        if ((Objects.nonNull(currentlyLoadedEntity.getEIssn()) &&
            currentlyLoadedEntity.getEIssn().equals(eIssn)) ||
            (Objects.nonNull(currentlyLoadedEntity.getPrintIssn()) &&
                currentlyLoadedEntity.getPrintIssn().equals(printIssn)) ||
            (Objects.isNull(currentlyLoadedEntity.getEIssn()) &&
                Objects.isNull(currentlyLoadedEntity.getPrintIssn()) &&
                eIssn.equals("NONE") && printIssn.equals("NONE"))) {

            var journal = journalService.findJournalById(selectedPubSeriesId);

            copyMissingPubSeriesIdentifiers(currentlyLoadedEntity, journal);
            publicationSeriesService.save(journal);
            journalService.indexJournal(journal);

            return;
        }

        throw new NotFoundException("Journal with given ISSN is not loaded.");
    }

    @Override
    public void updateManuallySelectedConferenceIdentifiers(Integer selectedConferenceId,
                                                            Integer userId, Integer institutionId) {
        var currentlyLoadedEntity = retrieveCurrentlyLoadedEntity(userId, institutionId);

        if (Objects.isNull(currentlyLoadedEntity)) {
            throw new NotFoundException("No entity is being loaded at the moment.");
        }

        var conference = conferenceService.findConferenceById(selectedConferenceId);

        if (Objects.nonNull(currentlyLoadedEntity.getEvent())) {
            copyMissingEventIdentifiers(currentlyLoadedEntity.getEvent(), conference);
            conferenceService.save(conference);
            conferenceService.indexConference(conference);
        }
    }

    private void copyMissingPersonIdentifiers(Person from,
                                              rs.teslaris.core.model.person.Person to) {
        if (Objects.nonNull(from.getOpenAlexId()) &&
            (Objects.isNull(to.getOpenAlexId()) || to.getOpenAlexId().isBlank())) {
            to.setOpenAlexId(from.getOpenAlexId());
        }

        if (Objects.nonNull(from.getOrcid()) &&
            (Objects.isNull(to.getOrcid()) || to.getOrcid().isBlank())) {
            to.setOrcid(from.getOrcid());
        }

        if (Objects.nonNull(from.getScopusAuthorId()) &&
            (Objects.isNull(to.getScopusAuthorId()) || to.getScopusAuthorId().isBlank())) {
            to.setScopusAuthorId(from.getScopusAuthorId());
        }

        if (Objects.nonNull(from.getWebOfScienceResearcherId()) &&
            (Objects.isNull(to.getWebOfScienceResearcherId()) ||
                to.getWebOfScienceResearcherId().isBlank())) {
            to.setWebOfScienceResearcherId(from.getWebOfScienceResearcherId());
        }
    }

    private void copyMissingInstitutionIdentifiers(OrganisationUnit from,
                                                   rs.teslaris.core.model.institution.OrganisationUnit to) {
        if (Objects.nonNull(from.getOpenAlexId()) &&
            (Objects.isNull(to.getOpenAlexId()) || to.getOpenAlexId().isBlank())) {
            to.setOpenAlexId(from.getOpenAlexId());
        }

        if (Objects.nonNull(from.getScopusAfid()) &&
            (Objects.isNull(to.getScopusAfid()) || to.getScopusAfid().isBlank())) {
            to.setScopusAfid(from.getScopusAfid());
        }

        if (Objects.nonNull(from.getRor()) &&
            (Objects.isNull(to.getRor()) || to.getRor().isBlank())) {
            to.setRor(from.getRor());
        }
    }

    private void copyMissingPubSeriesIdentifiers(DocumentImport from,
                                                 PublicationSeries to) {
        if (Objects.nonNull(from.getJournalOpenAlexId()) &&
            (Objects.isNull(to.getOpenAlexId()) || to.getOpenAlexId().isBlank())) {
            to.setOpenAlexId(from.getJournalOpenAlexId());
        }

        if (Objects.nonNull(from.getEIssn()) &&
            (Objects.isNull(to.getEISSN()) || to.getEISSN().isBlank())) {
            to.setEISSN(from.getEIssn());
        }

        if (Objects.nonNull(from.getPrintIssn()) &&
            (Objects.isNull(to.getPrintISSN()) || to.getPrintISSN().isBlank())) {
            to.setPrintISSN(from.getPrintIssn());
        }
    }

    private void copyMissingEventIdentifiers(Event from,
                                             Conference to) {
        if (Objects.nonNull(from.getOpenAlexId()) &&
            (Objects.isNull(to.getOpenAlexId()) || to.getOpenAlexId().isBlank())) {
            to.setOpenAlexId(from.getOpenAlexId());
        }

        if (Objects.nonNull(from.getConfId()) &&
            (Objects.isNull(to.getConfId()) || to.getConfId().isBlank())) {
            to.setConfId(from.getConfId());
        }
    }

    private DocumentImport retrieveCurrentlyLoadedEntity(Integer userId, Integer institutionId) {
        Query query = new Query();
        if (Objects.nonNull(institutionId)) {
            query.addCriteria(Criteria.where("import_institutions_id").in(institutionId));
        } else {
            query.addCriteria(Criteria.where("import_users_id").in(userId));
        }
        query.addCriteria(Criteria.where("is_loaded").is(false));

        var progressReport =
            ProgressReportUtility.getProgressReport(DataSet.DOCUMENT_IMPORTS, userId, institutionId,
                mongoTemplate);
        if (progressReport != null) {
            query.addCriteria(
                Criteria.where("identifier").is(progressReport.getLastLoadedIdentifier()));
        } else {
            throw new NotFoundException("No entity is being loaded at the moment.");
        }

        return mongoTemplate.findOne(query, DocumentImport.class, "documentImports");
    }

    private PublicationSeriesDTO createJournal(DocumentImport documentImport) {
        // Lock hint
        var potentialMatch = searchPotentialMatches(documentImport);
        if (Objects.nonNull(potentialMatch)) {
            return potentialMatch;
        }

        var journalDTO = new JournalDTO();

        journalDTO.setTitle(new ArrayList<>());
        setMultilingualContent(journalDTO.getTitle(), documentImport.getPublishedIn());
        journalDTO.setType(ArticleCollectionSeriesType.JOURNAL);

        journalDTO.setEissn(documentImport.getEIssn());
        journalDTO.setPrintISSN(documentImport.getPrintIssn());
        journalDTO.setOpenAlexId(documentImport.getJournalOpenAlexId());

        journalDTO.setContributions(new ArrayList<>());
        journalDTO.setNameAbbreviation(new ArrayList<>());
        journalDTO.setLanguageIds(new HashSet<>());

        synchronized (journalLock) {
            potentialMatch = searchPotentialMatches(documentImport);
            if (Objects.nonNull(potentialMatch)) {
                return potentialMatch;
            }

            var createdJournal = journalService.createJournal(journalDTO, true);
            journalDTO.setId(createdJournal.getId());

            return journalDTO;
        }
    }

    private ProceedingsDTO createProceedings(DocumentImport proceedingsPublication,
                                             Integer eventId, String year) {
        var proceedingsDTO = new ProceedingsDTO();
        proceedingsDTO.setEventId(eventId);
        proceedingsDTO.setDocumentDate(
            new FlexibleDateDTO(Integer.parseInt(year), null, null, null));

        proceedingsDTO.setTitle(new ArrayList<>());
        setMultilingualContent(proceedingsDTO.getTitle(), proceedingsPublication.getPublishedIn());

        proceedingsDTO.setSubTitle(new ArrayList<>());
        proceedingsDTO.setDescription(new ArrayList<>());
        proceedingsDTO.setKeywords(new ArrayList<>());
        proceedingsDTO.setContributions(new ArrayList<>());
        proceedingsDTO.setUris(new HashSet<>());
        proceedingsDTO.setLanguageIds(new ArrayList<>());

        var publicationSeries =
            publicationSeriesService.findPublicationSeriesByIssn(proceedingsPublication.getEIssn(),
                proceedingsPublication.getPrintIssn());

        if (Objects.nonNull(publicationSeries)) {
            proceedingsDTO.setPublicationSeriesId(publicationSeries.getId());
        }

        var createdProceedings = proceedingsService.createProceedings(proceedingsDTO, true);
        proceedingsDTO.setId(createdProceedings.getId());
        return proceedingsDTO;
    }

    private Conference createConference(Event conference) {
        // Lock hint
        var potentialMatch = searchPotentialMatches(conference);
        if (Objects.nonNull(potentialMatch)) {
            return potentialMatch;
        }

        var conferenceDTO = new ConferenceDTO();

        conferenceDTO.setName(new ArrayList<>());
        setMultilingualContent(conferenceDTO.getName(), conference.getName());

        conferenceDTO.setNameAbbreviation(new ArrayList<>());
        setMultilingualContent(conferenceDTO.getNameAbbreviation(),
            conference.getNameAbbreviation());

        conferenceDTO.setDescription(new ArrayList<>());
        setMultilingualContent(conferenceDTO.getDescription(), conference.getDescription());

        conferenceDTO.setKeywords(new ArrayList<>());
        setMultilingualContent(conferenceDTO.getKeywords(), conference.getKeywords());

        conferenceDTO.setPlace(new ArrayList<>());
        setMultilingualContent(conferenceDTO.getPlace(), conference.getPlace());

        for (var stateMC : conference.getState()) {
            var country = countryService.findCountryByName(stateMC.getContent());
            if (country.isPresent()) {
                conferenceDTO.setCountryId(country.get().getId());
                break;
            }
        }

        conferenceDTO.setSerialEvent(conference.getSerialEvent());
        var period = FlexibleDate.fromPeriod(conference.getDateFrom(), conference.getDateTo());
        conferenceDTO.setDateFrom(FlexibleDateConverter.toDTO(period[0]));
        conferenceDTO.setDateTo(FlexibleDateConverter.toDTO(period[1]));
        conferenceDTO.setOpenAlexId(conference.getOpenAlexId());

        synchronized (eventLock) {
            potentialMatch = searchPotentialMatches(conference);
            if (Objects.nonNull(potentialMatch)) {
                return potentialMatch;
            }

            return conferenceService.createConference(conferenceDTO, true);
        }
    }

    private void setMultilingualContent(List<MultilingualContentDTO> targetList,
                                        List<MultilingualContent> sourceList) {
        if (Objects.isNull(sourceList)) {
            return;
        }

        sourceList.forEach(sourceItem -> {
            if (Objects.isNull(sourceItem.getContent())) {
                return;
            }

            var languageTag =
                languageTagService.findLanguageTagByValue(sourceItem.getLanguageTag());
            targetList.add(
                new MultilingualContentDTO(languageTag.getId(), sourceItem.getLanguageTag(),
                    sourceItem.getContent(), sourceItem.getPriority()));
        });
    }

    private OrganisationUnitDTO createLoadedInstitution(OrganisationUnit institution) {
        // Lock hint
        var potentialMatch = searchPotentialMatches(institution);
        if (Objects.nonNull(potentialMatch)) {
            return potentialMatch;
        }

        var organisationUnitDTO = new OrganisationUnitRequestDTO();

        organisationUnitDTO.setName(new ArrayList<>());
        setMultilingualContent(organisationUnitDTO.getName(), institution.getName());

        organisationUnitDTO.setNameAbbreviation(new ArrayList<>());
        setMultilingualContent(organisationUnitDTO.getNameAbbreviation(),
            institution.getNameAbbreviation());

        organisationUnitDTO.setScopusAfid(institution.getScopusAfid());
        organisationUnitDTO.setOpenAlexId(institution.getOpenAlexId());
        organisationUnitDTO.setKeyword(new ArrayList<>());
        organisationUnitDTO.setResearchAreasId(new ArrayList<>());
        organisationUnitDTO.setContact(new ContactDTO());
        organisationUnitDTO.setLocation(new GeoLocationDTO());

        synchronized (institutionLock) {
            potentialMatch = searchPotentialMatches(institution);
            if (Objects.nonNull(potentialMatch)) {
                return potentialMatch;
            }

            return organisationUnitService.createOrganisationUnit(organisationUnitDTO, true);
        }
    }

    private rs.teslaris.core.model.person.Person createLoadedPerson(Person person) {
        // Lock hint
        var potentialMatch = searchPotentialMatches(person);
        if (Objects.nonNull(potentialMatch)) {
            return potentialMatch;
        }

        var basicPersonDTO = getBasicPersonDTO(person);

        synchronized (personLock) {
            potentialMatch = searchPotentialMatches(person);
            if (Objects.nonNull(potentialMatch)) {
                return potentialMatch;
            }

            return personService.importPersonWithBasicInfo(basicPersonDTO, true);
        }
    }

    @Nullable
    private OrganisationUnitDTO searchPotentialMatches(OrganisationUnit institution) {
        var potentialMatch =
            organisationUnitService.findOrganisationUnitByImportId(institution.getImportId());
        if (Objects.nonNull(potentialMatch)) {
            var existingRecordResponse = new OrganisationUnitDTO();
            existingRecordResponse.setName(List.of(new MultilingualContentDTO(-1, "",
                potentialMatch.getNameSr(), 1)));
            existingRecordResponse.setId(potentialMatch.getDatabaseId());
            return existingRecordResponse;
        }

        return null;
    }

    @Nullable
    private rs.teslaris.core.model.person.Person searchPotentialMatches(Person person) {
        var potentialMatch =
            personService.findPersonByImportIdentifier(person.getScopusAuthorId());
        if (Objects.nonNull(potentialMatch)) {
            var existingRecordResponse = new rs.teslaris.core.model.person.Person();
            existingRecordResponse.setName(
                new PersonName(potentialMatch.getName().trim(), "", "", null, null,
                    PersonNameType.DISPLAY_NAME));
            existingRecordResponse.setId(potentialMatch.getDatabaseId());
            return existingRecordResponse;
        }

        return null;
    }

    @Nullable
    private PublicationSeriesDTO searchPotentialMatches(DocumentImport documentImport) {
        var potentialMatch =
            journalService.readJournalByIdentifiers(documentImport.getEIssn(),
                documentImport.getPrintIssn(), documentImport.getJournalOpenAlexId());
        if (Objects.nonNull(potentialMatch)) {
            var existingRecordResponse = new PublicationSeriesDTO();
            existingRecordResponse.setTitle(
                List.of(new MultilingualContentDTO(-1, "", potentialMatch.getTitleOther(), 1)));
            existingRecordResponse.setId(potentialMatch.getDatabaseId());
            return existingRecordResponse;
        }

        return null;
    }

    @Nullable
    private Conference searchPotentialMatches(Event conference) {
        var potentialMatch =
            conferenceService.findConferenceByConfId(conference.getConfId());
        if (Objects.nonNull(potentialMatch)) {
            var existingRecordResponse = new Conference();
            existingRecordResponse.setName(potentialMatch.getName());
            existingRecordResponse.setId(potentialMatch.getId());
            return existingRecordResponse;
        }

        return null;
    }

    @NotNull
    private ImportPersonDTO getBasicPersonDTO(Person person) {
        var basicPersonDTO = new ImportPersonDTO();

        var personNameDTO = new PersonNameDTO();
        personNameDTO.setFirstname(person.getName().getFirstName());
        personNameDTO.setOtherName(person.getName().getMiddleName());
        personNameDTO.setLastname(person.getName().getLastName());
        basicPersonDTO.setPersonName(personNameDTO);

        basicPersonDTO.setScopusAuthorId(person.getScopusAuthorId());
        basicPersonDTO.setOrcid(person.getOrcid());
        basicPersonDTO.setOpenAlexId(person.getOpenAlexId());
        return basicPersonDTO;
    }

    @Nullable
    private <R> R findAndConvertEntity(Query query, Integer userId, Integer institutionId) {
        var entity = mongoTemplate.findOne(query, DocumentImport.class, "documentImports");

        if (Objects.isNull(entity)) {
            return null;
        }

        if (Objects.isNull(entity.getPublicationType())) {
            throw new IllegalStateException(
                "Import entity (" + entity.getId() + ") must have a publication type.");
        }

        if (entity.getPublicationType().equals(DocumentPublicationType.JOURNAL_PUBLICATION) &&
            (Objects.isNull(entity.getPublishedIn()) || entity.getPublishedIn().isEmpty())) {
            throw new IllegalStateException(
                "Journal publication (" + entity.getId() + ") without journal detected.");
        }

        if (entity.getPublicationType().equals(DocumentPublicationType.PROCEEDINGS_PUBLICATION) &&
            (Objects.isNull(entity.getEvent()) || entity.getEvent().getName().isEmpty())) {
            throw new IllegalStateException(
                "Proceedings publication (" + entity.getId() + ") without proceedings detected.");
        }

        Method getIdMethod, getIdentifierMethod;

        try {
            getIdentifierMethod = DocumentImport.class.getMethod("getIdentifier");
            getIdMethod = DocumentImport.class.getMethod("getId");
        } catch (NoSuchMethodException e) {
            return null;
        }

        try {
            ProgressReportUtility.updateProgressReport(DataSet.DOCUMENT_IMPORTS,
                (String) getIdentifierMethod.invoke(entity),
                (String) getIdMethod.invoke(entity), userId, institutionId,
                mongoTemplate);
        } catch (IllegalAccessException | InvocationTargetException e) {
            return null;
        }

        return switch (entity.getPublicationType()) {
            case JOURNAL_PUBLICATION -> (R) journalPublicationConverter.toImportDTO(entity);
            case PROCEEDINGS_PUBLICATION -> (R) proceedingsPublicationConverter.toImportDTO(entity);
            default -> null;
        };
    }

    private boolean isLoadedAsUnmanagedEntity(Integer userId, Integer institutionId) {
        if (Objects.isNull(institutionId)) {
            return loadingConfigurationService.getLoadingConfigurationForResearcherUser(userId)
                .getLoadedEntitiesAreUnmanaged();
        } else {
            return loadingConfigurationService.getLoadingConfigurationForAdminUser(institutionId)
                .getLoadedEntitiesAreUnmanaged();
        }
    }
}
