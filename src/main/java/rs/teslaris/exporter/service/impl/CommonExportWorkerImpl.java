package rs.teslaris.exporter.service.impl;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.BiFunction;
import java.util.function.Function;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import rs.teslaris.exporter.model.common.BaseExportEntity;
import rs.teslaris.exporter.model.common.CommonExportFailure;
import rs.teslaris.exporter.model.common.CommonExportState;
import rs.teslaris.exporter.model.common.CommonExportStatus;
import rs.teslaris.exporter.model.common.ExportFunding;
import rs.teslaris.exporter.model.common.ExportProject;
import rs.teslaris.exporter.model.common.ExportPublicationType;
import rs.teslaris.exporter.util.ModifiedEntitySource;

@Service
@RequiredArgsConstructor
@Slf4j
public class CommonExportWorkerImpl {

    private static final Duration RUN_OVERLAP = Duration.ofHours(1);

    private static final List<Integer> NO_IDS = List.of(-1);

    private static final int MAX_STORED_FAILURES = 1000;

    private static final int MAX_REASON_LENGTH = 500;

    private static final int MAX_LOGGED_STACK_TRACES = 5;

    private final MongoTemplate mongoTemplate;

    /**
     * Until when (epoch millis) export record deletions are skipped because Mongo was found
     * unreachable. Without it, every visibility change waits out the full server selection timeout
     * and logs the same failure again.
     */
    private final AtomicLong mongoUnavailableUntil = new AtomicLong(0);

    @Value("${mongo.unavailable-retry-after-seconds:300}")
    private long mongoUnavailableRetryAfterSeconds;

    @Value("${export-to-common.failed-run-threshold:10}")
    private int failedRunThreshold;


    @Transactional(propagation = Propagation.REQUIRED, readOnly = true)
    public <T, E> void exportEntities(
        ModifiedEntitySource<T> repositoryFunction,
        BiFunction<T, Boolean, E> converter,
        Class<E> exportClass,
        Function<T, Integer> idGetter,
        boolean allTime,
        ExportPublicationType exportPublicationType,
        String entityType
    ) {
        var runStart = new Date();
        var state = Objects.requireNonNullElseGet(
            mongoTemplate.findById(entityType, CommonExportState.class),
            () -> new CommonExportState(entityType, null, new ArrayList<>()));
        var exportAll = allTime || isFullExportNeeded(state);
        var since = exportAll ? new Date(0) :
            Date.from(state.getLastSuccessfulRun().toInstant().minus(RUN_OVERLAP));
        var retriedIds = exportAll || state.getFailedIds().isEmpty() ? NO_IDS :
            state.getFailedIds();
        var previouslyFailedIds = Set.copyOf(state.getFailedIds());
        var failureReasons = new TreeMap<Integer, String>();
        var exportedCount = 0;

        saveRunStart(entityType, runStart, exportAll);

        try {
            int pageNumber = 0;
            int chunkSize = 100;
            boolean hasNextPage = true;

            while (hasNextPage) {
                List<T> chunk =
                    repositoryFunction.findAllModified(PageRequest.of(pageNumber, chunkSize),
                        exportAll, since, retriedIds).getContent();

                for (T entity : chunk) {
                    var databaseId = idGetter.apply(entity);

                    try {
                        exportEntity(entity, databaseId, converter, exportClass,
                            exportPublicationType, previouslyFailedIds.contains(databaseId));
                        exportedCount++;
                    } catch (DataAccessResourceFailureException e) {
                        throw e;
                    } catch (Exception e) {
                        failureReasons.put(databaseId, getReason(e));
                        logSkippedRecord(exportClass, databaseId, exportPublicationType, e,
                            failureReasons.size() <= MAX_LOGGED_STACK_TRACES);
                    }
                }

                pageNumber++;
                hasNextPage = chunk.size() == chunkSize;
            }
        } catch (RuntimeException e) {
            saveInterruptedRun(entityType, exportedCount, e);
            throw e;
        }

        saveFinishedRun(state, runStart, exportAll, exportedCount, failureReasons);
    }

    private <T, E> void exportEntity(T entity, Integer databaseId,
                                     BiFunction<T, Boolean, E> converter, Class<E> exportClass,
                                     ExportPublicationType exportPublicationType,
                                     boolean previouslyFailed) {
        var query = new Query();
        query.addCriteria(Criteria.where("database_id").is(databaseId));

        if (Objects.nonNull(exportPublicationType)) {
            query.addCriteria(Criteria.where("type").is(exportPublicationType.name()));
        }

        var exportEntry = converter.apply(entity, true);

        if (isTombstone(exportEntry) && markExistingRecordDeleted(query, exportClass)) {
            return;
        }

        var removalQuery = Query.of(query).limit(1);
        removalQuery.fields().include("last_updated");
        var previousEntry = mongoTemplate.findAndRemove(removalQuery, exportClass);
        setExportDate(exportEntry, previousEntry, previouslyFailed);
        mongoTemplate.save(exportEntry);
    }

    private void setExportDate(Object exportEntry, Object previousEntry,
                               boolean previouslyFailed) {
        if (!(exportEntry instanceof BaseExportEntity exportEntity)) {
            return;
        }

        if (previouslyFailed) {
            exportEntity.setLastUpdated(new Date());
            return;
        }

        // Harvesters must not see an older date than before.
        if (previousEntry instanceof BaseExportEntity previousEntity &&
            Objects.nonNull(previousEntity.getLastUpdated()) &&
            (Objects.isNull(exportEntity.getLastUpdated()) ||
                previousEntity.getLastUpdated().after(exportEntity.getLastUpdated()))) {
            exportEntity.setLastUpdated(previousEntity.getLastUpdated());
        }
    }

    private boolean isFullExportNeeded(CommonExportState state) {
        var fullExportInterrupted = state.isFullExport() &&
            (state.getStatus() == CommonExportStatus.RUNNING ||
                Objects.nonNull(state.getRunError()));

        return Objects.isNull(state.getLastSuccessfulRun()) || fullExportInterrupted ||
            state.getFailedIds().size() > MAX_STORED_FAILURES;
    }

    private void logSkippedRecord(Class<?> exportClass, Integer databaseId,
                                  ExportPublicationType exportPublicationType, Exception e,
                                  boolean withStackTrace) {
        var type = Objects.nonNull(exportPublicationType) ?
            " (" + exportPublicationType.name() + ")" : "";

        if (withStackTrace) {
            log.warn("Skipped {} with ID {}{} in common export. Reason: {}",
                exportClass.getSimpleName(), databaseId, type, getReason(e), e);
        } else {
            log.warn("Skipped {} with ID {}{} in common export. Reason: {}",
                exportClass.getSimpleName(), databaseId, type, getReason(e));
        }
    }

    private String getReason(Exception e) {
        return StringUtils.abbreviate(
            Objects.requireNonNullElse(e.getMessage(), e.getClass().getSimpleName()),
            MAX_REASON_LENGTH);
    }

    private void saveRunStart(String entityType, Date runStart, boolean exportAll) {
        var update = new Update()
            .set("status", CommonExportStatus.RUNNING.name())
            .set("started_at", runStart)
            .set("full_export", exportAll)
            .unset("finished_at")
            .unset("run_error");

        mongoTemplate.upsert(stateQuery(entityType), update, CommonExportState.class);
    }

    private void saveInterruptedRun(String entityType, int exportedCount, RuntimeException cause) {
        var update = new Update()
            .set("status", CommonExportStatus.FAILED.name())
            .set("finished_at", new Date())
            .set("exported_count", exportedCount)
            .set("run_error", getReason(cause));

        try {
            mongoTemplate.updateFirst(stateQuery(entityType), update, CommonExportState.class);
        } catch (DataAccessException e) {
            log.warn("Unable to save the interrupted common export of {}. Reason: {}", entityType,
                e.getMessage());
        }
    }

    private Query stateQuery(String entityType) {
        var query = new Query();
        query.addCriteria(Criteria.where("_id").is(entityType));
        return query;
    }

    private void saveFinishedRun(CommonExportState state, Date runStart, boolean exportAll,
                                 int exportedCount, Map<Integer, String> failureReasons) {
        var failedCount = failureReasons.size();
        var failed = failedCount >= Math.max(failedRunThreshold, 1);

        if (failed) {
            log.error("Common export of {} failed, because {} records were skipped and the limit " +
                    "is {}. The next run exports them again. Skipped IDs: {}",
                state.getEntityType(), failedCount, failedRunThreshold, failureReasons.keySet());
            state.setStatus(CommonExportStatus.FAILED);
        } else {
            state.setStatus(failedCount == 0 ? CommonExportStatus.SUCCESSFUL :
                CommonExportStatus.SUCCESSFUL_WITH_FAILURES);
            state.setLastSuccessfulRun(runStart);
        }

        var failingSince = new HashMap<Integer, Date>();
        state.getFailures().forEach(
            failure -> failingSince.put(failure.getDatabaseId(), failure.getFailingSince()));

        state.setFailures(failureReasons.entrySet().stream()
            .limit(MAX_STORED_FAILURES)
            .map(failure -> new CommonExportFailure(failure.getKey(), failure.getValue(),
                failingSince.getOrDefault(failure.getKey(), runStart)))
            .toList());
        state.setFailedIds(new ArrayList<>(failureReasons.keySet()));
        state.setStartedAt(runStart);
        state.setFinishedAt(new Date());
        state.setFullExport(exportAll);
        state.setExportedCount(exportedCount);
        state.setFailedCount(failedCount);
        state.setRunError(null);

        mongoTemplate.save(state);
    }

    public long linkProjectFundings() {
        var fundingsByProject = new HashMap<Integer, Set<Integer>>();
        for (var funding : mongoTemplate.find(notDeleted(), ExportFunding.class)) {
            if (Objects.isNull(funding.getProject()) ||
                Objects.isNull(funding.getProject().getDatabaseId()) ||
                Objects.isNull(funding.getDatabaseId())) {
                continue;
            }

            fundingsByProject.computeIfAbsent(funding.getProject().getDatabaseId(),
                projectId -> new TreeSet<>()).add(funding.getDatabaseId());
        }

        var staleQuery = new Query();
        staleQuery.addCriteria(Criteria.where("funding_ids.0").exists(true));
        staleQuery.addCriteria(Criteria.where("database_id").nin(fundingsByProject.keySet()));
        mongoTemplate.updateMulti(staleQuery, new Update().set("funding_ids", List.of()),
            ExportProject.class);

        var linked = 0L;
        for (var entry : fundingsByProject.entrySet()) {
            var query = new Query();
            query.addCriteria(Criteria.where("database_id").is(entry.getKey()));

            linked += mongoTemplate.updateMulti(query,
                new Update().set("funding_ids", List.copyOf(entry.getValue())),
                ExportProject.class).getModifiedCount();
        }

        return linked;
    }

    private Query notDeleted() {
        var query = new Query();
        query.addCriteria(Criteria.where("deleted").is(false));
        return query;
    }

    private boolean isTombstone(Object exportEntry) {
        return exportEntry instanceof BaseExportEntity exportEntity &&
            Boolean.TRUE.equals(exportEntity.getDeleted());
    }

    /**
     * Keeps the metadata of a record that became a tombstone, because a target finds the record
     * by its metadata and a record without any is not even reported as deleted. Answers whether
     * the record of an earlier run is there, because a record that was never exported has no
     * metadata to keep.
     */
    private <E> boolean markExistingRecordDeleted(Query query, Class<E> exportClass) {
        var existingRecord = mongoTemplate.findOne(Query.of(query).limit(1), exportClass);
        if (Objects.isNull(existingRecord)) {
            return false;
        }

        if (isTombstone(existingRecord)) {
            return true;
        }

        mongoTemplate.updateFirst(query,
            new Update().set("deleted", true).set("last_updated", new Date()), exportClass);

        return true;
    }

    public <E> long markExportEntityDeleted(Integer databaseId, Class<E> exportClass,
                                            ExportPublicationType exportPublicationType) {
        var query = new Query();
        query.addCriteria(Criteria.where("database_id").is(databaseId));

        if (Objects.nonNull(exportPublicationType)) {
            query.addCriteria(Criteria.where("type").is(exportPublicationType.name()));
        }

        var unavailableUntil = mongoUnavailableUntil.get();
        if (System.currentTimeMillis() < unavailableUntil) {
            log.debug("Mongo is unreachable, skipping deletion of {} export record with ID {}.",
                exportClass.getSimpleName(), databaseId);
            return 0;
        }

        var update = new Update().set("deleted", true).set("last_updated", new Date());

        try {
            return mongoTemplate.updateMulti(query, update, exportClass).getModifiedCount();
        } catch (DataAccessResourceFailureException e) {
            var retryAt = System.currentTimeMillis() +
                Duration.ofSeconds(mongoUnavailableRetryAfterSeconds).toMillis();

            if (mongoUnavailableUntil.compareAndSet(unavailableUntil, retryAt)) {
                log.warn(
                    "Mongo is unreachable, export record deletions are skipped for the next {} " +
                        "seconds. Reason: {}", mongoUnavailableRetryAfterSeconds, e.getMessage());
            }

            return 0;
        }
    }

    /**
     * Tells whether the export record is a tombstone. Empty when there is no export record, or
     * when Mongo is unreachable.
     */
    public <E extends BaseExportEntity> Optional<Boolean> isExportEntityDeleted(
        Integer databaseId, Class<E> exportClass) {
        if (System.currentTimeMillis() < mongoUnavailableUntil.get()) {
            log.debug("Mongo is unreachable, skipping lookup of {} export record with ID {}.",
                exportClass.getSimpleName(), databaseId);
            return Optional.empty();
        }

        var query = new Query();
        query.addCriteria(Criteria.where("database_id").is(databaseId));

        try {
            return Optional.ofNullable(mongoTemplate.findOne(query, exportClass))
                .map(exportEntity -> Boolean.TRUE.equals(exportEntity.getDeleted()));
        } catch (DataAccessResourceFailureException e) {
            log.warn("Unable to read {} export record with ID {}. Reason: {}",
                exportClass.getSimpleName(), databaseId, e.getMessage());
            return Optional.empty();
        }
    }

    public <E> long deleteExportEntity(Integer databaseId, Class<E> exportClass,
                                       ExportPublicationType exportPublicationType) {
        var query = new Query();
        query.addCriteria(Criteria.where("database_id").is(databaseId));

        if (Objects.nonNull(exportPublicationType)) {
            query.addCriteria(Criteria.where("type").is(exportPublicationType.name()));
        }

        var unavailableUntil = mongoUnavailableUntil.get();
        if (System.currentTimeMillis() < unavailableUntil) {
            log.debug("Mongo is unreachable, skipping deletion of {} export record with ID {}.",
                exportClass.getSimpleName(), databaseId);
            return 0;
        }

        try {
            return mongoTemplate.remove(query, exportClass).getDeletedCount();
        } catch (DataAccessResourceFailureException e) {
            var retryAt = System.currentTimeMillis() +
                Duration.ofSeconds(mongoUnavailableRetryAfterSeconds).toMillis();

            // Concurrent callers that timed out together report it only once.
            if (mongoUnavailableUntil.compareAndSet(unavailableUntil, retryAt)) {
                log.warn(
                    "Mongo is unreachable, export record deletions are skipped for the next {} " +
                        "seconds. Reason: {}", mongoUnavailableRetryAfterSeconds, e.getMessage());
            }

            return 0;
        }
    }
}
