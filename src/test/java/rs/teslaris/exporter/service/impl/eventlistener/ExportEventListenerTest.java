package rs.teslaris.exporter.service.impl.eventlistener;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import org.junit.jupiter.api.Test;
import rs.teslaris.core.applicationevent.PublicVisibilityChangedEvent;
import rs.teslaris.core.indexmodel.EntityType;
import rs.teslaris.exporter.service.interfaces.CommonExportService;

public class ExportEventListenerTest {

    private final CommonExportService commonExportService = mock(CommonExportService.class);

    private final ExportEventListener listener = new ExportEventListener(commonExportService);

    @Test
    void shouldRefreshPersonContributionsBeforeMarkingHiddenPersonDeleted() {
        // When
        listener.handlePublicVisibilityChanged(
            new PublicVisibilityChangedEvent(EntityType.PERSON.name(), 5, false));

        // Then
        var order = inOrder(commonExportService);
        order.verify(commonExportService).refreshPersonContributions(5, false);
        order.verify(commonExportService)
            .deleteHiddenRecordFromCommonModel(EntityType.PERSON.name(), 5);
    }

    @Test
    void shouldRefreshOrganisationUnitReferencesBeforeMarkingHiddenUnitDeleted() {
        // When
        listener.handlePublicVisibilityChanged(
            new PublicVisibilityChangedEvent(EntityType.ORGANISATION_UNIT.name(), 9, false));

        // Then
        var order = inOrder(commonExportService);
        order.verify(commonExportService).refreshOrganisationUnitReferences(9, false);
        order.verify(commonExportService)
            .deleteHiddenRecordFromCommonModel(EntityType.ORGANISATION_UNIT.name(), 9);
    }

    @Test
    void shouldRefreshOrganisationUnitReferencesWhenUnitBecomesPublic() {
        // When
        listener.handlePublicVisibilityChanged(
            new PublicVisibilityChangedEvent(EntityType.ORGANISATION_UNIT.name(), 9, true));

        // Then
        verify(commonExportService).refreshOrganisationUnitReferences(9, true);
        verify(commonExportService, never()).deleteHiddenRecordFromCommonModel(any(), any());
    }

    @Test
    void shouldNotRefreshEmbeddingRecordsForOtherEntityTypes() {
        // When
        listener.handlePublicVisibilityChanged(
            new PublicVisibilityChangedEvent(EntityType.PROJECT.name(), 3, false));

        // Then
        verify(commonExportService, never()).refreshPersonContributions(any(), anyBoolean());
        verify(commonExportService, never()).refreshOrganisationUnitReferences(any(),
            anyBoolean());
        verify(commonExportService).deleteHiddenRecordFromCommonModel(EntityType.PROJECT.name(),
            3);
    }
}
