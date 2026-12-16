package rs.teslaris.exporter.service.impl;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.BiFunction;
import java.util.function.Function;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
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
import rs.teslaris.exporter.model.common.CommonExportState;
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
        var state = mongoTemplate.findById(entityType, CommonExportState.class);
        var exportAll = allTime || Objects.isNull(state);
        var since = exportAll ? new Date(0) :
            Date.from(state.getLastSuccessfulRun().toInstant().minus(RUN_OVERLAP));
        var retriedIds = exportAll || state.getFailedIds().isEmpty() ? NO_IDS :
            state.getFailedIds();
        var failedIds = new TreeSet<Integer>();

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
                    var query = new Query();
                    query.addCriteria(Criteria.where("database_id").is(databaseId));

                    if (Objects.nonNull(exportPublicationType)) {
                        query.addCriteria(
                            Criteria.where("type").is(exportPublicationType.name()));
                    }

                    var exportEntry = converter.apply(entity, true);

                    if (isTombstone(exportEntry) &&
                        markExistingRecordDeleted(query, exportClass)) {
                        continue;
                    }

                    var removalQuery = Query.of(query).limit(1);
                    mongoTemplate.remove(removalQuery, exportClass);
                    mongoTemplate.save(exportEntry);
                } catch (DataAccessResourceFailureException e) {
                    throw e;
                } catch (Exception e) {
                    failedIds.add(databaseId);
                    log.warn("Skipped {} with ID {}{} in common export. Reason: {}",
                        exportClass.getSimpleName(), databaseId,
                        Objects.nonNull(exportPublicationType) ?
                            " (" + exportPublicationType.name() + ")" : "",
                        e.getMessage(), e);
                }
            }

            pageNumber++;
            hasNextPage = chunk.size() == chunkSize;
        }

        saveState(entityType, runStart, failedIds);
    }

    private void saveState(String entityType, Date runStart, Set<Integer> failedIds) {
        if (failedIds.size() >= Math.max(failedRunThreshold, 1)) {
            log.error("Common export of {} failed, because {} records were skipped and the limit " +
                    "is {}. The next run covers the same period again. Skipped IDs: {}", entityType,
                failedIds.size(), failedRunThreshold, failedIds);
            return;
        }

        mongoTemplate.save(
            new CommonExportState(entityType, runStart, new ArrayList<>(failedIds)));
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
