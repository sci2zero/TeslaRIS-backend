package rs.teslaris.exporter.controller;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import rs.teslaris.core.annotation.Traceable;
import rs.teslaris.exporter.dto.CommonExportFailureDTO;
import rs.teslaris.exporter.dto.CommonExportStateDTO;
import rs.teslaris.exporter.model.common.ExportPublicationType;
import rs.teslaris.exporter.service.interfaces.CommonExportService;
import rs.teslaris.exporter.service.interfaces.CommonExportStateService;

@RestController
@RequestMapping("/api/common-export")
@RequiredArgsConstructor
@Traceable
public class CommonExportController {

    private final CommonExportService commonExportService;

    private final CommonExportStateService commonExportStateService;


    @GetMapping("/states")
    @PreAuthorize("hasAuthority('PREPARE_EXPORT_DATA')")
    public List<CommonExportStateDTO> getExportStates() {
        return commonExportStateService.getExportStates();
    }

    @GetMapping("/states/{entityType}/failures")
    @PreAuthorize("hasAuthority('PREPARE_EXPORT_DATA')")
    public Page<CommonExportFailureDTO> getExportFailures(
        @PathVariable String entityType,
        @RequestParam(value = "page", defaultValue = "0") int page,
        @RequestParam(value = "size", defaultValue = "10") int size) {
        return commonExportStateService.getExportFailures(entityType, PageRequest.of(page, size));
    }

    @PostMapping("/prepare-for-export")
    @PreAuthorize("hasAuthority('PREPARE_EXPORT_DATA')")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void handleOAIOpenAIRECRIS(@RequestParam String set, @RequestParam boolean allTime,
                                      @RequestParam(required = false)
                                      List<ExportPublicationType> exportTypes) {
        switch (set) {
            case "org_units":
                commonExportService.exportOrganisationUnitsToCommonModel(allTime);
                break;
            case "persons":
                commonExportService.exportPersonsToCommonModel(allTime);
                break;
            case "events":
                commonExportService.exportEventsToCommonModel(allTime);
                break;
            case "documents":
                commonExportService.exportDocumentsToCommonModel(allTime, exportTypes);
                break;
            case "projects":
                commonExportService.exportProjectsToCommonModel(allTime);
                break;
            case "fundings":
                commonExportService.exportFundingsToCommonModel(allTime);
                break;
            case "research_areas":
                commonExportService.exportResearchAreasToCommonModel(allTime);
                break;
        }
    }
}
