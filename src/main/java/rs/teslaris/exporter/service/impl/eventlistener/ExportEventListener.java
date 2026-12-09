package rs.teslaris.exporter.service.impl.eventlistener;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import rs.teslaris.core.applicationevent.PublicVisibilityChangedEvent;
import rs.teslaris.core.applicationevent.ThesisUnarchivedEvent;
import rs.teslaris.core.indexmodel.EntityType;
import rs.teslaris.exporter.model.common.ExportPublicationType;
import rs.teslaris.exporter.service.interfaces.CommonExportService;

@Component
@RequiredArgsConstructor
@Slf4j
public class ExportEventListener {

    private final CommonExportService commonExportService;


    @Async("taskExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    protected void handleThesisUnarchived(ThesisUnarchivedEvent event) {
        try {
            commonExportService.deleteDocumentFromCommonModel(
                event.thesisId(), ExportPublicationType.THESIS);
        } catch (Exception e) {
            log.error("Unable to delete export record for unarchived thesis with ID {}. Reason: {}",
                event.thesisId(), e.getMessage(), e);
        }
    }

    @Async("taskExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    protected void handlePublicVisibilityChanged(PublicVisibilityChangedEvent event) {
        refreshEmbeddingRecords(event);

        if (!event.publiclyVisible()) {
            try {
                commonExportService.deleteHiddenRecordFromCommonModel(event.entityType(),
                    event.entityId());
            } catch (Exception e) {
                log.error("Unable to delete export record for hidden {} with ID {}. Reason: {}",
                    event.entityType(), event.entityId(), e.getMessage(), e);
            }
        }
    }

    private void refreshEmbeddingRecords(PublicVisibilityChangedEvent event) {
        try {
            if (EntityType.PERSON.name().equals(event.entityType())) {
                commonExportService.refreshPersonContributions(event.entityId(),
                    event.publiclyVisible());
            } else if (EntityType.ORGANISATION_UNIT.name().equals(event.entityType())) {
                commonExportService.refreshOrganisationUnitReferences(event.entityId(),
                    event.publiclyVisible());
            }
        } catch (Exception e) {
            log.error("Unable to refresh export records that embed {} with ID {}. Reason: {}",
                event.entityType(), event.entityId(), e.getMessage(), e);
        }
    }
}
