package rs.teslaris.exporter.service.interfaces;

import java.util.List;
import org.springframework.stereotype.Service;
import rs.teslaris.exporter.model.common.ExportPublicationType;

@Service
public interface CommonExportService {

    void exportOrganisationUnitsToCommonModel(boolean allTime);

    void exportPersonsToCommonModel(boolean allTime);

    void exportEventsToCommonModel(boolean allTime);

    void exportDocumentsToCommonModel(boolean allTime, List<ExportPublicationType> exportTypes);

    void exportProjectsToCommonModel(boolean allTime);

    void exportFundingsToCommonModel(boolean allTime);

    void exportResearchAreasToCommonModel(boolean allTime);

    void deleteDocumentFromCommonModel(Integer documentId, ExportPublicationType exportType);

    void deleteHiddenRecordFromCommonModel(String entityType, Integer entityId);

    void refreshPersonContributions(Integer personId, boolean publiclyVisible);

    void refreshOrganisationUnitReferences(Integer organisationUnitId, boolean publiclyVisible);
}
