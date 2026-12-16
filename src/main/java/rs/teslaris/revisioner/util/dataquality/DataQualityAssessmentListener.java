package rs.teslaris.revisioner.util.dataquality;

import java.time.Instant;
import java.util.List;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import rs.teslaris.core.applicationevent.PublicationCandidacyChangedEvent;
import rs.teslaris.core.indexmodel.DocumentPublicationType;
import rs.teslaris.core.indexmodel.EntityType;
import rs.teslaris.revisioner.model.DataQualityAssessmentEvent;
import rs.teslaris.revisioner.model.EntityRevision;
import rs.teslaris.revisioner.model.qualityassessment.DataQualityAssessment;
import rs.teslaris.revisioner.repository.DataQualityAssessmentRepository;
import rs.teslaris.revisioner.repository.EntityRevisionRepository;
import rs.teslaris.revisioner.util.AssessmentChainTracker;
import rs.teslaris.revisioner.util.DataQualityCalculator;
import rs.teslaris.revisioner.util.ObjectMapperProvider;

@Component
@RequiredArgsConstructor
@Slf4j
public class DataQualityAssessmentListener {

    private final DataQualityCalculator calculator;

    private final EntityRevisionRepository entityRevisionRepository;

    private final DataQualityAssessmentRepository repository;

    private final ApplicationEventPublisher applicationEventPublisher;

    private final AssessmentChainTracker assessmentChainTracker;


    public static List<String> resolveTargetTypes(String entityType) {
        try {
            return DataQualityAssessmentConfigurationLoader.getTargetTypesFromEntityType(
                EntityType.valueOf(entityType));
        } catch (IllegalArgumentException ex) {
            try {
                return DataQualityAssessmentConfigurationLoader.getTargetTypesFromDocumentType(
                    DocumentPublicationType.valueOf(entityType));
            } catch (IllegalArgumentException ignored) {
                throw ex;
            }
        }
    }

    @Async("dataQualityAssessmentExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void handle(DataQualityAssessmentEvent event) {
        try {
            assess(event);
        } finally {
            assessmentChainTracker.complete(event.chainId());
        }
    }

    private void assess(DataQualityAssessmentEvent event) {
        var profiles = DataQualityAssessmentConfigurationLoader.listAvailableProfiles()
            .stream()
            .filter(profile -> Objects.isNull(event.profileName()) ||
                profile.equalsIgnoreCase(event.profileName()))
            .filter(profile -> !event.onlyMissing() || !event.entityRevision().hasAssessment(
                profile,
                DataQualityAssessmentConfigurationLoader.getLatestProfileVersion(profile)))
            .toList();

        profiles.forEach(profileName -> {
            var assessment = DataQualityAssessment
                .builder()
                .revision(event.entityRevision())
                .engineVersion("1.0.0")
                .profileVersion(
                    DataQualityAssessmentConfigurationLoader.getLatestProfileVersion(profileName))
                .profileName(profileName)
                .startedAt(Instant.now())
                .activitiesCount(0)
                .build();

            var targetTypes = resolveTargetTypes(event.entityRevision().getEntityType());

            if (targetTypes.isEmpty()) {
                log.error("Unable to find target type for {} and entity id {{}}",
                    event.entityRevision().getEntityType(), event.entityRevision().getId());
                return;
            }

            event.entityRevision().addAssessment(assessment);

            // The assessment is attached first because the calculator reads its revision, and
            // detached again when nothing assessed it - the cascade would persist it otherwise.
            if (!calculator.assessDataQuality(assessment, event.json(),
                ObjectMapperProvider.provideObjectmapper(), repository, targetTypes)) {
                event.entityRevision().removeAssessment(assessment);
                return;
            }

            entityRevisionRepository.save(event.entityRevision());

            publishPublicationCandidacy(event.entityRevision(), assessment);
        });
    }

    /**
     * Only the latest revision sets the candidacy, because assessments can finish out of order.
     */
    private void publishPublicationCandidacy(EntityRevision revision,
                                             DataQualityAssessment assessment) {
        if (!DataQualityAssessmentConfigurationLoader.derivesPublicVisibility(
            assessment.getProfileName(), assessment.getProfileVersion())) {
            return;
        }

        var latestRevisionId = entityRevisionRepository.findLatestRevisionId(
            revision.getEntityType(), revision.getEntityId());

        if (latestRevisionId.isEmpty() ||
            !Objects.equals(latestRevisionId.get(), revision.getId())) {
            return;
        }

        applicationEventPublisher.publishEvent(new PublicationCandidacyChangedEvent(
            revision.getEntityType(),
            revision.getEntityId(),
            Boolean.TRUE.equals(assessment.getPublicationCandidate())
        ));
    }
}
