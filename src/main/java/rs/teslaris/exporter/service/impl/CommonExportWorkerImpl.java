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
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.Update;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import rs.teslaris.exporter.model.common.BaseExportEntity;
import rs.teslaris.exporter.model.common.ExportDocument;
import rs.teslaris.exporter.model.common.ExportFunding;
import rs.teslaris.exporter.model.common.ExportProject;
import rs.teslaris.exporter.model.common.ExportPublicationType;

@Service
@RequiredArgsConstructor
@Slf4j
public class CommonExportWorkerImpl {

    private static final Set<String> FUNDED_RELATION_TYPES = Set.of("RESULT", "REPORT");
    private final MongoTemplate mongoTemplate;
    /**
     * Until when (epoch millis) export record deletions are skipped because Mongo was found
     * unreachable. Without it, every visibility change waits out the full server selection timeout
     * and logs the same failure again.
     */
    private final AtomicLong mongoUnavailableUntil = new AtomicLong(0);
    @Value("${mongo.unavailable-retry-after-seconds:300}")
    private long mongoUnavailableRetryAfterSeconds;


    @Transactional(propagation = Propagation.REQUIRED, readOnly = true)
    public <T, E> void exportEntities(
        BiFunction<Pageable, Boolean, Page<T>> repositoryFunction,
        BiFunction<T, Boolean, E> converter,
        Class<E> exportClass,
        Function<T, Integer> idGetter,
        boolean allTime,
        ExportPublicationType exportPublicationType
    ) {
        int pageNumber = 0;
        int chunkSize = 100;
        boolean hasNextPage = true;

        while (hasNextPage) {
            List<T> chunk =
                repositoryFunction.apply(PageRequest.of(pageNumber, chunkSize), allTime)
                    .getContent();

            for (T entity : chunk) {
                var query = new Query();
                query.addCriteria(Criteria.where("database_id").is(idGetter.apply(entity)));

                if (Objects.nonNull(exportPublicationType)) {
                    query.addCriteria(Criteria.where("type").is(exportPublicationType.name()));
                }

                query.limit(1);

                var exportEntry = converter.apply(entity, true);

                mongoTemplate.remove(query, exportClass);
                mongoTemplate.save(exportEntry);
            }

            pageNumber++;
            hasNextPage = chunk.size() == chunkSize;
        }
    }

    /**
     * Marks the export record of a record that is no longer public as deleted, instead of
     * removing it, so the push and OAI-PMH both learn that it is gone. The new timestamp makes
     * the next push send the deletion.
     */
    /**
     * Writes the grants of each document into its snapshot, taking the fundings of the document
     * when the project records them and all of the project's fundings when it does not. Runs after
     * the document, project and funding export sets, because any of the three changes the links.
     */
    public long linkDocumentFundings() {
        var fundingsByProject = new HashMap<Integer, List<Integer>>();
        for (var funding : mongoTemplate.find(notDeleted(), ExportFunding.class)) {
            if (Objects.isNull(funding.getProject()) ||
                Objects.isNull(funding.getProject().getDatabaseId())) {
                continue;
            }

            fundingsByProject.computeIfAbsent(funding.getProject().getDatabaseId(),
                projectId -> new ArrayList<>()).add(funding.getDatabaseId());
        }

        var fundingsByDocument = new HashMap<Integer, Set<Integer>>();
        for (var project : mongoTemplate.find(notDeleted(), ExportProject.class)) {
            var projectFundings =
                fundingsByProject.getOrDefault(project.getDatabaseId(), List.of());

            if (Objects.isNull(project.getDocuments())) {
                continue;
            }

            for (var document : project.getDocuments()) {
                if (!FUNDED_RELATION_TYPES.contains(document.getRelationType()) ||
                    Objects.isNull(document.getDocumentId())) {
                    continue;
                }

                var fundingIds = Objects.nonNull(document.getFundingIds()) &&
                    !document.getFundingIds().isEmpty() ? document.getFundingIds() :
                    projectFundings;

                if (!fundingIds.isEmpty()) {
                    fundingsByDocument.computeIfAbsent(document.getDocumentId(),
                        documentId -> new TreeSet<>()).addAll(fundingIds);
                }
            }
        }

        var staleQuery = new Query();
        staleQuery.addCriteria(Criteria.where("funding_ids.0").exists(true));
        staleQuery.addCriteria(
            Criteria.where("database_id").nin(fundingsByDocument.keySet()));
        mongoTemplate.updateMulti(staleQuery, new Update().set("funding_ids", List.of()),
            ExportDocument.class);

        var linked = 0L;
        for (var entry : fundingsByDocument.entrySet()) {
            var query = new Query();
            query.addCriteria(Criteria.where("database_id").is(entry.getKey()));

            linked += mongoTemplate.updateMulti(query,
                new Update().set("funding_ids", List.copyOf(entry.getValue())),
                ExportDocument.class).getModifiedCount();
        }

        return linked;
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
