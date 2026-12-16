package rs.teslaris.revisioner.service.impl;

import co.elastic.clients.elasticsearch._types.FieldValue;
import co.elastic.clients.elasticsearch._types.query_dsl.BoolQuery;
import co.elastic.clients.elasticsearch._types.query_dsl.MatchAllQuery;
import co.elastic.clients.elasticsearch._types.query_dsl.Query;
import co.elastic.clients.elasticsearch._types.query_dsl.RangeQuery;
import co.elastic.clients.elasticsearch._types.query_dsl.TermsQuery;
import co.elastic.clients.json.JsonData;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import rs.teslaris.core.indexmodel.BookSeriesIndex;
import rs.teslaris.core.indexmodel.DocumentPublicationIndex;
import rs.teslaris.core.indexmodel.EntityType;
import rs.teslaris.core.indexmodel.EventIndex;
import rs.teslaris.core.indexmodel.JournalIndex;
import rs.teslaris.core.indexmodel.OrganisationUnitIndex;
import rs.teslaris.core.indexmodel.PersonIndex;
import rs.teslaris.core.indexmodel.PublisherIndex;
import rs.teslaris.core.model.commontypes.RecurrenceType;
import rs.teslaris.core.model.commontypes.ScheduledTaskMetadata;
import rs.teslaris.core.model.commontypes.ScheduledTaskType;
import rs.teslaris.core.service.interfaces.commontypes.SearchService;
import rs.teslaris.core.service.interfaces.commontypes.TaskManagerService;
import rs.teslaris.core.service.interfaces.institution.OrganisationUnitService;
import rs.teslaris.core.util.functional.Pair;
import rs.teslaris.revisioner.model.QualityAssessmentTarget;
import rs.teslaris.revisioner.service.interfaces.DataQualityService;
import rs.teslaris.revisioner.service.interfaces.QualityAssessmentBackfillService;
import rs.teslaris.revisioner.service.interfaces.RevisionService;
import rs.teslaris.revisioner.util.dataquality.DataQualityAggregator;

@Service
@RequiredArgsConstructor
@Slf4j
public class QualityAssessmentBackfillServiceImpl implements QualityAssessmentBackfillService {

    private static final int PAGE_SIZE = 100;

    private static final List<String> DOCUMENT_PERSON_FIELDS = List.of(
        "author_ids", "editor_ids", "reviewer_ids", "board_member_ids", "advisor_ids",
        "presenter_ids", "translator_ids", "assistant_staff_ids", "arguer_ids", "owner_ids",
        "associated_editor_ids", "invited_editor_ids"
    );

    private final RevisionService revisionService;

    private final DataQualityService dataQualityService;

    private final OrganisationUnitService organisationUnitService;

    private final DataQualityAggregator dataQualityAggregator;

    private final SearchService<PersonIndex> personSearchService;

    private final SearchService<OrganisationUnitIndex> organisationUnitSearchService;

    private final SearchService<EventIndex> eventSearchService;

    private final SearchService<DocumentPublicationIndex> documentSearchService;

    private final SearchService<JournalIndex> journalSearchService;

    private final SearchService<BookSeriesIndex> bookSeriesSearchService;

    private final SearchService<PublisherIndex> publisherSearchService;

    private final TaskManagerService taskManagerService;


    @Override
    public void scheduleBackfill(Instant timeToRun, List<QualityAssessmentTarget> targets,
                                 List<Integer> personIds, List<Integer> organisationUnitIds,
                                 String profileName, boolean rewriteExistingAssessments,
                                 Integer userId, RecurrenceType recurrence) {
        var taskId = taskManagerService.scheduleTask(
            "Quality_Assessment_Backfill-" +
                targets.stream().map(Enum::name).collect(Collectors.joining("_")) +
                "-" + UUID.randomUUID(), timeToRun,
            () -> performBackfill(targets, personIds, organisationUnitIds, profileName,
                rewriteExistingAssessments),
            userId, recurrence);

        taskManagerService.saveTaskMetadata(
            new ScheduledTaskMetadata(taskId, timeToRun,
                ScheduledTaskType.QUALITY_ASSESSMENT_BACKFILL, new HashMap<>() {{
                put("entityTypes", targets.stream().map(Enum::name).toList());
                put("personIds", personIds);
                put("organisationUnitIds", organisationUnitIds);
                put("profileName", profileName);
                put("rewriteExistingAssessments", rewriteExistingAssessments);
                put("userId", userId);
            }}, recurrence));
    }

    @Override
    public void performBackfill(List<QualityAssessmentTarget> targets, List<Integer> personIds,
                                List<Integer> organisationUnitIds, String profileName,
                                boolean rewriteExistingAssessments) {
        if (Objects.isNull(targets) || targets.isEmpty()) {
            log.warn("No target index specified, nothing to backfill.");
            return;
        }

        var outcomes = new EnumMap<BackfillOutcome, Integer>(BackfillOutcome.class);

        targets.forEach(target -> {
            log.info("Backfilling quality assessments for {} records.", target);

            switch (target) {
                case PERSON -> scan("person", PersonIndex.class, personSearchService,
                    List.of("databaseId"), List.of("employment_institutions_id"),
                    personIds, organisationUnitIds,
                    index -> new Pair<>(EntityType.PERSON.name(), index.getDatabaseId()),
                    profileName, rewriteExistingAssessments, outcomes);
                case ORGANISATION_UNIT -> scan("organisation_unit", OrganisationUnitIndex.class,
                    organisationUnitSearchService,
                    List.of(), List.of("databaseId"),
                    personIds, organisationUnitIds,
                    index -> new Pair<>(EntityType.ORGANISATION_UNIT.name(),
                        index.getDatabaseId()),
                    profileName, rewriteExistingAssessments, outcomes);
                case EVENT -> scan("events", EventIndex.class, eventSearchService,
                    List.of("related_person_ids"), List.of("related_institution_ids"),
                    personIds, organisationUnitIds,
                    index -> new Pair<>(
                        Objects.nonNull(index.getEventType()) ? index.getEventType().name() : null,
                        index.getDatabaseId()),
                    profileName, rewriteExistingAssessments, outcomes);
                case DOCUMENT -> scan("document_publication", DocumentPublicationIndex.class,
                    documentSearchService,
                    DOCUMENT_PERSON_FIELDS, List.of("organisation_unit_ids"),
                    personIds, organisationUnitIds,
                    index -> new Pair<>(index.getType(), index.getDatabaseId()),
                    profileName, rewriteExistingAssessments, outcomes);
                case JOURNAL -> scan("journal", JournalIndex.class, journalSearchService,
                    List.of(), List.of("related_institution_ids"),
                    personIds, organisationUnitIds,
                    index -> new Pair<>(EntityType.JOURNAL.name(), index.getDatabaseId()),
                    profileName, rewriteExistingAssessments, outcomes);
                case BOOK_SERIES -> scan("book_series", BookSeriesIndex.class,
                    bookSeriesSearchService,
                    List.of(), List.of(),
                    personIds, organisationUnitIds,
                    index -> new Pair<>(EntityType.BOOK_SERIES.name(), index.getDatabaseId()),
                    profileName, rewriteExistingAssessments, outcomes);
                case PUBLISHER -> scan("publisher", PublisherIndex.class, publisherSearchService,
                    List.of(), List.of(),
                    personIds, organisationUnitIds,
                    index -> new Pair<>(EntityType.PUBLISHER.name(), index.getDatabaseId()),
                    profileName, rewriteExistingAssessments, outcomes);
                // Project and funding index models live in the project module, which this one may
                // not depend on, so their records are walked by databaseId alone.
                case PROJECT -> scanDatabaseIds("project", EntityType.PROJECT.name(),
                    List.of("person_ids"), List.of("organisation_unit_ids"),
                    personIds, organisationUnitIds,
                    profileName, rewriteExistingAssessments, outcomes);
                // A funding index carries no person or institution of its own, so a person or
                // organisation unit filter cannot narrow it and it is scanned in full.
                case FUNDING -> scanDatabaseIds("funding", EntityType.FUNDING.name(),
                    List.of(), List.of(),
                    personIds, organisationUnitIds,
                    profileName, rewriteExistingAssessments, outcomes);
            }
        });

        log.info("Finished backfilling quality assessments. Revisions created: {}, existing " +
                "revisions scheduled for assessment: {}, skipped: {}, failed: {}.",
            outcomes.getOrDefault(BackfillOutcome.REVISION_CREATED, 0),
            outcomes.getOrDefault(BackfillOutcome.ASSESSMENT_SCHEDULED, 0),
            outcomes.getOrDefault(BackfillOutcome.SKIPPED, 0),
            outcomes.getOrDefault(BackfillOutcome.FAILED, 0));
    }

    /**
     * Indexes without an attribute linking them to the requested persons or organisation units are
     * scanned in full, as there is no way to narrow them down.
     * <p>
     * Paging walks a {@code databaseId} watermark rather than an increasing page number, so a full
     * scan never pays the cost of deep pagination.
     */
    private <T> void scan(String indexName, Class<T> indexClass, SearchService<T> searchService,
                          List<String> personFields, List<String> organisationUnitFields,
                          List<Integer> personIds, List<Integer> organisationUnitIds,
                          Function<T, Pair<String, Integer>> entityResolver, String profileName,
                          boolean rewriteExistingAssessments,
                          Map<BackfillOutcome, Integer> outcomes) {
        var pageable = PageRequest.of(0, PAGE_SIZE, Sort.by(Sort.Direction.ASC, "databaseId"));
        var organisationUnitScopeIds = resolveOrganisationUnitScope(organisationUnitIds);
        Integer lastSeenId = null;

        while (true) {
            var query = buildQuery(personFields, organisationUnitFields, personIds,
                organisationUnitScopeIds, lastSeenId);

            var content = searchService.runQuery(query, pageable, indexClass, indexName)
                .getContent();

            if (content.isEmpty()) {
                break;
            }

            for (var indexEntry : content) {
                var entity = entityResolver.apply(indexEntry);

                if (Objects.isNull(entity.b)) {
                    continue;
                }

                lastSeenId = entity.b;

                if (Objects.nonNull(entity.a)) {
                    outcomes.merge(process(entity.a, entity.b, profileName,
                        rewriteExistingAssessments), 1, Integer::sum);
                }
            }

            if (content.size() < PAGE_SIZE || Objects.isNull(lastSeenId)) {
                break;
            }
        }
    }

    /**
     * The same watermark walk as {@link #scan}, for an index whose index model this module may not
     * import. Every record of such an index is of one entity type, so there is nothing to resolve
     * per hit and {@code databaseId} is the only field needed.
     */
    private void scanDatabaseIds(String indexName, String entityType, List<String> personFields,
                                 List<String> organisationUnitFields, List<Integer> personIds,
                                 List<Integer> organisationUnitIds, String profileName,
                                 boolean rewriteExistingAssessments,
                                 Map<BackfillOutcome, Integer> outcomes) {
        var organisationUnitScopeIds = resolveOrganisationUnitScope(organisationUnitIds);
        Integer lastSeenId = null;

        while (true) {
            var query = buildQuery(personFields, organisationUnitFields, personIds,
                organisationUnitScopeIds, lastSeenId);

            var databaseIds = dataQualityAggregator.scanDatabaseIds(indexName, query, PAGE_SIZE);

            if (databaseIds.isEmpty()) {
                break;
            }

            for (var databaseId : databaseIds) {
                lastSeenId = databaseId;
                outcomes.merge(process(entityType, databaseId, profileName,
                    rewriteExistingAssessments), 1, Integer::sum);
            }

            if (databaseIds.size() < PAGE_SIZE) {
                break;
            }
        }
    }

    private List<Integer> resolveOrganisationUnitScope(List<Integer> organisationUnitIds) {
        if (Objects.isNull(organisationUnitIds) || organisationUnitIds.isEmpty()) {
            return List.of();
        }

        var scopeIds = new HashSet<Integer>();
        organisationUnitIds.forEach(organisationUnitId -> scopeIds.addAll(
            organisationUnitService.getOrganisationUnitIdsFromSubHierarchy(organisationUnitId)));

        return scopeIds.stream().toList();
    }

    private Query buildQuery(List<String> personFields, List<String> organisationUnitFields,
                             List<Integer> personIds, List<Integer> organisationUnitIds,
                             Integer lastSeenId) {
        var idFilters = new ArrayList<Query>();

        if (Objects.nonNull(personIds) && !personIds.isEmpty()) {
            personFields.forEach(field -> idFilters.add(termsQuery(field, personIds)));
        }

        if (!organisationUnitIds.isEmpty()) {
            organisationUnitFields.forEach(
                field -> idFilters.add(termsQuery(field, organisationUnitIds)));
        }

        var clauses = new ArrayList<Query>();

        if (!idFilters.isEmpty()) {
            clauses.add(
                BoolQuery.of(b -> b.should(idFilters).minimumShouldMatch("1"))._toQuery());
        }

        if (Objects.nonNull(lastSeenId)) {
            clauses.add(RangeQuery.of(r -> r
                .field("databaseId")
                .gt(JsonData.of(lastSeenId))
            )._toQuery());
        }

        if (clauses.isEmpty()) {
            return MatchAllQuery.of(matchAll -> matchAll)._toQuery();
        }

        return BoolQuery.of(b -> b.must(clauses))._toQuery();
    }

    private Query termsQuery(String field, List<Integer> ids) {
        return TermsQuery.of(terms -> terms
            .field(field)
            .terms(values -> values.value(ids.stream().map(FieldValue::of).toList()))
        )._toQuery();
    }

    private BackfillOutcome process(String entityType, Integer entityId, String profileName,
                                    boolean rewriteExistingAssessments) {
        try {
            if (revisionService.createRevisionFromCurrentState(entityType, entityId, profileName)) {
                return BackfillOutcome.REVISION_CREATED;
            }

            var scheduled = rewriteExistingAssessments
                ? dataQualityService.reassessLatestRevision(entityType, entityId, profileName)
                : dataQualityService.assessLatestRevisionIfMissing(entityType, entityId,
                profileName);

            return scheduled ? BackfillOutcome.ASSESSMENT_SCHEDULED : BackfillOutcome.SKIPPED;
        } catch (Exception e) {
            log.warn("Unable to backfill quality assessment for entity '{}' (ID={}). Reason: {}",
                entityType, entityId, e.getMessage());

            return BackfillOutcome.FAILED;
        }
    }

    private enum BackfillOutcome {
        REVISION_CREATED,
        ASSESSMENT_SCHEDULED,
        SKIPPED,
        FAILED
    }
}
