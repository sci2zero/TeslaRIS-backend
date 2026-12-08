package rs.teslaris.revisioner.service.impl;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.NullNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import jakarta.annotation.Nullable;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.codec.digest.DigestUtils;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.support.TransactionTemplate;
import rs.teslaris.core.applicationevent.RevisionCreateEvent;
import rs.teslaris.core.applicationevent.RevisionType;
import rs.teslaris.core.indexmodel.DocumentPublicationType;
import rs.teslaris.core.model.document.Thesis;
import rs.teslaris.core.repository.commontypes.AdvisoryLockRepository;
import rs.teslaris.core.revision.RevisionRestorer;
import rs.teslaris.core.service.interfaces.document.DocumentLookupService;
import rs.teslaris.core.util.exceptionhandling.exception.LoadingException;
import rs.teslaris.core.util.exceptionhandling.exception.NotFoundException;
import rs.teslaris.core.util.exceptionhandling.exception.RevisionRestoreException;
import rs.teslaris.core.util.restoration.DegradedReference;
import rs.teslaris.core.util.restoration.RestorationContext;
import rs.teslaris.revisioner.converter.RevisionConverter;
import rs.teslaris.revisioner.dto.RevisionDTO;
import rs.teslaris.revisioner.hydrator.RevisionHydrator;
import rs.teslaris.revisioner.model.DataQualityAssessmentEvent;
import rs.teslaris.revisioner.model.EntityRevision;
import rs.teslaris.revisioner.repository.EntityRevisionRepository;
import rs.teslaris.revisioner.service.interfaces.RevisionService;
import rs.teslaris.revisioner.util.AssessmentChainTracker;
import rs.teslaris.revisioner.util.CompressionUtil;
import rs.teslaris.revisioner.util.ObjectMapperProvider;
import rs.teslaris.revisioner.util.RevisionConfigurationLoader;
import rs.teslaris.revisioner.util.RevisionHydratorRegistry;
import rs.teslaris.revisioner.util.RevisionRestorerRegistry;

@Service
@RequiredArgsConstructor
@Slf4j
public class RevisionServiceImpl implements RevisionService {

    private final EntityRevisionRepository revisionRepository;

    private final AdvisoryLockRepository advisoryLockRepository;

    private final RevisionHydratorRegistry revisionHydratorRegistry;

    private final RevisionRestorerRegistry revisionRestorerRegistry;

    private final DocumentLookupService documentLookupService;

    private final ApplicationEventPublisher applicationEventPublisher;

    private final PlatformTransactionManager transactionManager;

    private final AssessmentChainTracker assessmentChainTracker;

    private final ObjectMapper objectMapper = ObjectMapperProvider.provideObjectmapper();


    @Override
    @Async
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void createRevisionIfChanged(RevisionCreateEvent event) {
        if (event.duringRestoration()) {
            // The restore records its own revision with the state the entity actually reached.
            return;
        }

        // Backstop for the guards at the publish sites: a migration records no revisions, they are
        // backfilled in bulk once the run has finished.
        if (event.duringMigration()) {
            return;
        }

        try {
            var newJson = canonicalize(
                objectMapper.writeValueAsString(event.newObject()),
                event.entityType());

            var newHash = sha256(newJson);

            lockForRevisionWrite(event.entityType(), event.entityId());

            var latestRevision =
                revisionRepository.findFirstByEntityTypeAndEntityIdOrderByRevisionTimestampDesc(
                    event.entityType(), event.entityId());

            if (event.revisionType().equals(RevisionType.UPDATE)) {
                var oldJson = canonicalize(
                    objectMapper.writeValueAsString(event.oldObject()),
                    event.entityType());

                newJson = normalizeIds(oldJson, newJson);

                var oldHash = sha256(oldJson);
                newHash = sha256(newJson);

                if (latestRevision.isPresent() && oldHash.equals(newHash)) {
                    return;
                }
            }

            if (latestRevision.isPresent() &&
                latestRevision.get().getContentHash().equals(newHash)) {
                // Nothing changed relative to what is already the newest recorded state.
                return;
            }

            var revision =
                EntityRevision.builder()
                    .majorVersion(1)
                    .minorVersion(0)
                    .entityType(event.entityType())
                    .entityId(event.entityId())
                    .revisionTimestamp(Instant.now())
                    .contentHash(newHash)
                    .compressedContent(CompressionUtil.compress(newJson))
                    .build();

            revision.setAdminNote(getAdminNote(event.revisionType()));

            latestRevision.ifPresent(
                latest -> applyNextVersion(revision, latest, event.revisionType()));

            applicationEventPublisher.publishEvent(
                new DataQualityAssessmentEvent(revision, newJson));

            revisionRepository.save(revision);

            log.info(
                "Created {} revision for entity '{}' (ID={}), revisionId={}, hash={}.",
                event.revisionType(),
                event.entityType(),
                event.entityId(),
                revision.getId(),
                newHash
            );
        } catch (Exception e) {
            log.error(
                "Failed to create {} revision for entity '{}' (ID={}).",
                event.revisionType(),
                event.entityType(),
                event.entityId(),
                e
            );

            throw new IllegalStateException(
                String.format(
                    "Unable to create %s revision for %s with ID %d.",
                    event.revisionType(),
                    event.entityType(),
                    event.entityId()
                ),
                e
            );
        }
    }

    /**
     * Deliberately not transactional. Reading the current state goes through the entity's own
     * service, which is transactional and throws when the record is gone - if that ran inside our
     * transaction it would mark it rollback-only, and catching the exception would not undo that:
     * the commit would then fail with "transaction silently rolled back". Letting the read own its
     * transaction keeps a missing record a skipped record.
     */
    @Override
    public boolean createRevisionFromCurrentState(String entityType, Integer entityId,
                                                  String profileName) {
        // Only check existence here: loading a revision would read its PostgreSQL LOB outside
        // a transaction, even though backfill does not need the stored snapshot.
        if (revisionRepository.existsByEntityTypeAndEntityId(entityType, entityId)) {
            return false;
        }

        var json = currentStateJson(entityType, entityId);

        if (Objects.isNull(json)) {
            return false;
        }

        var revision =
            EntityRevision.builder()
                .majorVersion(1)
                .minorVersion(0)
                .entityType(entityType)
                .entityId(entityId)
                .revisionTimestamp(Instant.now())
                .contentHash(sha256(json))
                .compressedContent(CompressionUtil.compress(json))
                .build();

        revision.setAdminNote("revisionBackfill");

        // The assessment listener reacts after commit, so the write has to happen in a transaction
        // of its own rather than outside one, or the event would never be delivered. The existence
        // check is repeated under the lock because an update may have recorded 1.0 meanwhile.
        var written = Boolean.TRUE.equals(newTransaction().execute(status -> {
            lockForRevisionWrite(entityType, entityId);

            if (revisionRepository.existsByEntityTypeAndEntityId(entityType, entityId)) {
                return false;
            }

            revisionRepository.save(revision);

            applicationEventPublisher.publishEvent(
                new DataQualityAssessmentEvent(revision, json, profileName));

            return true;
        }));

        if (!written) {
            return false;
        }

        log.info("Captured current state of entity '{}' (ID={}) as revision 1.0.",
            entityType, entityId);

        return true;
    }

    /**
     * Records the state an entity has now as a revision of a new major line, which is what an
     * update from a migration source produces. An entity without a revision gets its 1.0 instead,
     * and an entity whose state matches its newest revision gets nothing.
     */
    @Override
    public boolean recordRevisionFromCurrentState(String entityType, Integer entityId,
                                                  String profileName,
                                                  @Nullable String chainId) {
        var json = currentStateJson(entityType, entityId);

        if (Objects.isNull(json)) {
            return false;
        }

        var hash = sha256(json);

        // The assessment listener reacts after commit, so the write needs a transaction of its own.
        var written = Boolean.TRUE.equals(newTransaction().execute(status -> {
            lockForRevisionWrite(entityType, entityId);

            var latestRevision = revisionRepository
                .findFirstByEntityTypeAndEntityIdOrderByRevisionTimestampDesc(entityType, entityId);

            if (latestRevision.isPresent() &&
                hash.equals(latestRevision.get().getContentHash())) {
                return false;
            }

            var revision =
                EntityRevision.builder()
                    .majorVersion(1)
                    .minorVersion(0)
                    .entityType(entityType)
                    .entityId(entityId)
                    .revisionTimestamp(Instant.now())
                    .contentHash(hash)
                    .compressedContent(CompressionUtil.compress(json))
                    .build();

            revision.setAdminNote(latestRevision.isPresent() ? "revisionMigrationUpdate"
                : "revisionBackfill");

            latestRevision.ifPresent(
                latest -> applyNextVersion(revision, latest, RevisionType.ENRICHMENT));

            revisionRepository.save(revision);

            assessmentChainTracker.track(chainId);
            applicationEventPublisher.publishEvent(
                new DataQualityAssessmentEvent(revision, json, profileName, chainId));

            log.info("Recorded current state of entity '{}' (ID={}) as revision {}.{}.",
                entityType, entityId, revision.getMajorVersion(), revision.getMinorVersion());

            return true;
        }));

        return written;
    }

    /**
     * The canonical JSON of the state an entity has now, or {@code null} when it cannot be read.
     */
    private String currentStateJson(String entityType, Integer entityId) {
        var restorer = revisionRestorerRegistry.get(entityType);

        if (restorer.isEmpty()) {
            log.warn("No revision restorer registered for entity type '{}', unable to capture " +
                "current state of entity with ID {}.", entityType, entityId);
            return null;
        }

        Object currentState;

        try {
            currentState = restorer.get().readCurrentState(entityId);
        } catch (Exception e) {
            log.warn("Unable to read current state of entity '{}' (ID={}). Reason: {}",
                entityType, entityId, e.getMessage());
            return null;
        }

        if (Objects.isNull(currentState)) {
            return null;
        }

        try {
            return canonicalize(objectMapper.writeValueAsString(currentState), entityType);
        } catch (JsonProcessingException e) {
            log.error("Unable to serialize current state of entity '{}' (ID={}).",
                entityType, entityId, e);
            return null;
        }
    }

    /**
     * An enrichment, and an update from a migration source, open a new major line.
     */
    private void applyNextVersion(EntityRevision revision, EntityRevision latest,
                                  RevisionType revisionType) {
        if (RevisionType.ENRICHMENT.equals(revisionType)) {
            revision.setMajorVersion(latest.getMajorVersion() + 1);
            revision.setMinorVersion(0);
            return;
        }

        revision.setMajorVersion(latest.getMajorVersion());
        revision.setMinorVersion(latest.getMinorVersion() + 1);
    }

    /**
     * Serialises version assignment per entity; released when the surrounding transaction ends.
     */
    private void lockForRevisionWrite(String entityType, Integer entityId) {
        advisoryLockRepository.lock(
            AdvisoryLockRepository.REVISION_WRITE_SCOPE_PREFIX + entityType, entityId);
    }

    private TransactionTemplate newTransaction() {
        var transactionTemplate = new TransactionTemplate(transactionManager);
        transactionTemplate.setPropagationBehavior(
            TransactionDefinition.PROPAGATION_REQUIRES_NEW);

        return transactionTemplate;
    }

    @Override
    @Transactional(readOnly = true)
    public List<RevisionDTO> getRevisions(String entityType, Integer entityId) {
        return revisionRepository
            .findByEntityTypeAndEntityIdOrderByRevisionTimestampDesc(entityType, entityId)
            .stream()
            .map(RevisionConverter::toDTO)
            .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<String> getRevisionAtTimestamp(String entityType, Integer entityId,
                                                   Instant timestamp) {
        Class<?> dtoClass =
            revisionHydratorRegistry.getDtoClass(entityType);

        return revisionRepository
            .findTopByEntityTypeAndEntityIdAndRevisionTimestampLessThanEqualOrderByRevisionTimestampDesc(
                entityType,
                entityId,
                timestamp
            )
            .map(r -> CompressionUtil.decompress(r.getCompressedContent()))
            .map(json -> {
                try {
                    var tree = objectMapper.readTree(json);

                    var renames = RevisionConfigurationLoader.getMigrationMappings(entityType);

                    applyFieldRenames(tree, renames);

                    Object dto = objectMapper.treeToValue(tree, dtoClass);

                    revisionHydratorRegistry
                        .get(entityType)
                        .ifPresent(h -> hydrateUnchecked(h, dto));

                    return objectMapper.writeValueAsString(dto);
                } catch (Exception e) {
                    throw new LoadingException(
                        "Unable to load revisions at given timestamp. Reason: " + e.getMessage());
                }
            });
    }

    @Override
    @Transactional
    public void restoreRevision(String entityType, Integer entityId, Integer majorVersion,
                                Integer minorVersion) {
        var restorer = revisionRestorerRegistry
            .get(entityType)
            .orElseThrow(() -> new RevisionRestoreException(
                String.format("Restoring revisions of type %s is not supported.", entityType)));

        lockForRevisionWrite(entityType, entityId);

        var revision = revisionRepository
            .findFirstByEntityTypeAndEntityIdAndMajorVersionAndMinorVersionOrderByRevisionTimestampDesc(
                entityType, entityId, majorVersion, minorVersion)
            .orElseThrow(() -> new NotFoundException(
                String.format("Revision %d.%d of %s with ID %d does not exist.",
                    majorVersion, minorVersion, entityType, entityId)));

        var isLatestRevision = revisionRepository
            .findFirstByEntityTypeAndEntityIdOrderByRevisionTimestampDesc(entityType, entityId)
            .map(latestRevision ->
                Objects.equals(latestRevision.getMajorVersion(), majorVersion) &&
                    Objects.equals(latestRevision.getMinorVersion(), minorVersion))
            .orElse(false);

        if (isLatestRevision) {
            log.info("Revision {}.{} of entity '{}' (ID={}) is already the current state, " +
                "skipping restore.", majorVersion, minorVersion, entityType, entityId);
            return;
        }

        assertRestorable(entityType, entityId);

        var json = CompressionUtil.decompress(revision.getCompressedContent());

        try {
            var tree = objectMapper.readTree(json);

            applyFieldRenames(tree, RevisionConfigurationLoader.getMigrationMappings(entityType));

            var dto = objectMapper.treeToValue(tree, restorer.dtoClass());

            // References deleted since this state was captured are dropped or degraded rather than
            // failing the restore. Whatever had to give way is collected here and stored with the
            // revision that records the restore.
            var degradedReferences = RestorationContext.collectDuring(() -> {
                restoreUnchecked(restorer, entityId, dto);
                return null;
            });

            recordRevision(entityType, entityId, revision, json, restorer, degradedReferences,
                "revisionRestore:" + revision.getMajorVersion() + "." +
                    revision.getMinorVersion(), null);
        } catch (Exception e) {
            log.error("Failed to restore revision {}.{} of entity '{}' (ID={}).",
                majorVersion, minorVersion, entityType, entityId, e);

            if (e instanceof RevisionRestoreException) {
                throw (RevisionRestoreException) e;
            }

            throw new RevisionRestoreException(
                String.format("Unable to restore revision %d.%d. Reason: %s",
                    majorVersion, minorVersion, e.getMessage()));
        }

        log.info("Restored entity '{}' (ID={}) to revision {}.{}.",
            entityType, entityId, majorVersion, minorVersion);
    }

    @Override
    @Transactional
    public void applyFixedState(String entityType, Integer entityId, Object dto,
                                String adminNote, @Nullable String chainId) {
        var restorer = revisionRestorerRegistry
            .get(entityType)
            .orElseThrow(() -> new RevisionRestoreException(
                String.format("Restoring revisions of type %s is not supported.", entityType)));

        lockForRevisionWrite(entityType, entityId);

        var baselineRevision = revisionRepository
            .findFirstByEntityTypeAndEntityIdOrderByRevisionTimestampDesc(entityType, entityId)
            .orElseThrow(() -> new NotFoundException(
                String.format("No revision of %s with ID %d to fix.", entityType, entityId)));

        assertRestorable(entityType, entityId);

        try {
            var fixedJson = objectMapper.writeValueAsString(dto);

            var degradedReferences = RestorationContext.collectDuring(() -> {
                restoreUnchecked(restorer, entityId, dto);
                return null;
            });

            recordRevision(entityType, entityId, baselineRevision, fixedJson, restorer,
                degradedReferences, adminNote, chainId);
        } catch (Exception e) {
            log.error("Failed to apply fixed state to entity '{}' (ID={}), noted as '{}'.",
                entityType, entityId, adminNote, e);

            if (e instanceof RevisionRestoreException revisionRestoreException) {
                throw revisionRestoreException;
            }

            throw new RevisionRestoreException(
                String.format("Unable to apply fixed state to %s with ID %d. Reason: %s",
                    entityType, entityId, e.getMessage()));
        }

        log.info("Applied fixed state to entity '{}' (ID={}), noted as '{}'.",
            entityType, entityId, adminNote);
    }

    // The edit methods refuse these too, but late and with an untranslatable reason.
    private void assertRestorable(String entityType, Integer entityId) {
        var isDocument = Arrays.stream(DocumentPublicationType.values())
            .anyMatch(type -> type.name().equals(entityType));

        if (!isDocument) {
            return;
        }

        var document = documentLookupService.fastDocumentLookup(entityId);

        if (Boolean.TRUE.equals(document.getIsArchived())) {
            throw new RevisionRestoreException("restoreArchivedDocumentMessage");
        }

        if (document instanceof Thesis thesis &&
            (Boolean.TRUE.equals(thesis.getIsOnPublicReview()) ||
                Boolean.TRUE.equals(thesis.getIsOnPublicReviewPause()))) {
            throw new RevisionRestoreException("restoreThesisOnPublicReviewMessage");
        }
    }

    /**
     * Records whatever state the entity actually reached as a new revision on the same major line
     * as {@code baselineRevision} and publishes it for assessment.
     */
    private void recordRevision(String entityType, Integer entityId,
                                EntityRevision baselineRevision, String baselineJson,
                                RevisionRestorer<?> restorer,
                                List<DegradedReference> degradedReferences, String adminNote,
                                @Nullable String chainId)
        throws JsonProcessingException {

        var latestRevision = revisionRepository
            .findFirstByEntityTypeAndEntityIdOrderByRevisionTimestampDesc(entityType, entityId)
            .orElse(baselineRevision);

        var sameMajorLine = Objects.equals(
            baselineRevision.getMajorVersion(), latestRevision.getMajorVersion());

        var achievedJson = readAchievedState(entityType, entityId, restorer, baselineJson);

        var revision =
            EntityRevision.builder()
                .majorVersion(latestRevision.getMajorVersion() + (sameMajorLine ? 0 : 1))
                .minorVersion(sameMajorLine ? latestRevision.getMinorVersion() + 1 : 0)
                .entityType(entityType)
                .entityId(entityId)
                .revisionTimestamp(Instant.now())
                .contentHash(sha256(achievedJson))
                .compressedContent(CompressionUtil.compress(achievedJson))
                .restorationWarnings(new ArrayList<>(degradedReferences))
                .build();

        revision.setAdminNote(adminNote);

        revisionRepository.save(revision);

        if (!degradedReferences.isEmpty()) {
            log.warn("Write to entity '{}' (ID={}) noted as '{}' degraded {} reference(s).",
                entityType, entityId, adminNote, degradedReferences.size());
        }

        assessmentChainTracker.track(chainId);
        applicationEventPublisher.publishEvent(
            new DataQualityAssessmentEvent(revision, achievedJson, null, chainId));

        log.info("Recorded state of entity '{}' (ID={}) as revision {}.{} ({}).",
            entityType, entityId, revision.getMajorVersion(), revision.getMinorVersion(),
            adminNote);
    }

    /**
     * The state the entity actually reached, which is not necessarily the state that was asked for.
     */
    private String readAchievedState(String entityType, Integer entityId,
                                     RevisionRestorer<?> restorer, String restoredJson)
        throws JsonProcessingException {

        Object currentState;

        try {
            currentState = restorer.readCurrentState(entityId);
        } catch (Exception e) {
            log.warn("Unable to read back restored entity '{}' (ID={}), recording the requested " +
                "state instead. Reason: {}", entityType, entityId, e.getMessage());
            return restoredJson;
        }

        if (Objects.isNull(currentState)) {
            return restoredJson;
        }

        return canonicalize(objectMapper.writeValueAsString(currentState), entityType);
    }

    private String canonicalize(String json, String entityType)
        throws JsonProcessingException {

        var tree = normalize(objectMapper.readTree(json));

        removeIgnoredFields(tree,
            RevisionConfigurationLoader.listExcludedFieldsForType(entityType));

        return objectMapper.writeValueAsString(tree);
    }

    private String normalizeIds(String oldJson, String newJson) throws JsonProcessingException {
        JsonNode oldNode = objectMapper.readTree(oldJson);
        JsonNode newNode = objectMapper.readTree(newJson);

        if (oldNode instanceof ObjectNode oldObject &&
            newNode instanceof ObjectNode newObject &&
            oldObject.has("id")) {

            newObject.set("id", oldObject.get("id"));

            return objectMapper.writeValueAsString(newObject);
        }

        return newJson;
    }

    private String sha256(String value) {
        return DigestUtils.sha256Hex(value);
    }

    private JsonNode normalize(JsonNode node) {
        if (Objects.isNull(node)) {
            return NullNode.instance;
        }

        if (node.isTextual() && node.textValue().isBlank()) {
            return NullNode.instance;
        }

        if (node.isObject()) {
            var result = objectMapper.createObjectNode();

            node.fields().forEachRemaining(entry ->
                result.set(entry.getKey(), normalize(entry.getValue()))
            );

            return result;
        }

        if (node.isArray()) {
            var result = objectMapper.createArrayNode();

            node.forEach(child ->
                result.add(normalize(child))
            );

            return result;
        }

        return node;
    }

    private void removeIgnoredFields(JsonNode node, Set<String> ignoredFields) {
        if (ignoredFields.isEmpty()) {
            return;
        }

        if (node instanceof ObjectNode objectNode) {
            ignoredFields.forEach(objectNode::remove);

            objectNode.fields()
                .forEachRemaining(entry ->
                    removeIgnoredFields(entry.getValue(), ignoredFields)
                );
        }

        if (node instanceof ArrayNode arrayNode) {
            arrayNode.forEach(child ->
                removeIgnoredFields(child, ignoredFields)
            );
        }
    }

    private void applyFieldRenames(JsonNode node, Map<String, String> renames) {
        if (node instanceof ObjectNode objectNode) {
            renames.forEach((oldName, newName) -> {
                var value = objectNode.remove(oldName);

                if (Objects.nonNull(value)) {
                    objectNode.set(newName, value);
                }
            });

            objectNode.fields().forEachRemaining(entry ->
                applyFieldRenames(entry.getValue(), renames)
            );
        } else if (node instanceof ArrayNode arrayNode) {
            arrayNode.forEach(child ->
                applyFieldRenames(child, renames)
            );
        }
    }

    @SuppressWarnings("unchecked")
    private <T> void hydrateUnchecked(RevisionHydrator<?> hydrator, Object dto) {
        ((RevisionHydrator<T>) hydrator).hydrate((T) dto);
    }

    @SuppressWarnings("unchecked")
    private <T> void restoreUnchecked(RevisionRestorer<?> restorer, Integer entityId, Object dto) {
        ((RevisionRestorer<T>) restorer).restore(entityId, (T) dto);
    }

    private String getAdminNote(RevisionType revisionType) {
        if (revisionType.equals(RevisionType.CREATE)) {
            return "revisionCreate";
        } else if (revisionType.equals(RevisionType.UPDATE)) {
            return "revisionUpdate";
        } else if (revisionType.equals(RevisionType.ENRICHMENT)) {
            return "revisionEnrichment";
        }

        return "";
    }
}
