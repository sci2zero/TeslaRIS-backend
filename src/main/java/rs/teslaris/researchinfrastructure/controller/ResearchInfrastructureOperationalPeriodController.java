package rs.teslaris.researchinfrastructure.controller;

import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import rs.teslaris.core.annotation.Idempotent;
import rs.teslaris.core.annotation.Traceable;
import rs.teslaris.researchinfrastructure.annotation.ResearchInfrastructureEditCheck;
import rs.teslaris.researchinfrastructure.dto.ResearchInfrastructureOperationalPeriodDTO;
import rs.teslaris.researchinfrastructure.service.interfaces.ResearchInfrastructureOperationalPeriodService;

@RestController
@RequestMapping("/api/research-infrastructure/{researchInfrastructureId}/operational-period")
@RequiredArgsConstructor
@Traceable
public class ResearchInfrastructureOperationalPeriodController {

    private final ResearchInfrastructureOperationalPeriodService
        researchInfrastructureOperationalPeriodService;


    @GetMapping
    public List<ResearchInfrastructureOperationalPeriodDTO> readOperationalPeriods(
        @PathVariable Integer researchInfrastructureId) {
        return researchInfrastructureOperationalPeriodService.readOperationalPeriods(
            researchInfrastructureId);
    }

    @PostMapping
    @PreAuthorize("hasAuthority('EDIT_RESEARCH_INFRASTRUCTURES')")
    @ResearchInfrastructureEditCheck
    @ResponseStatus(HttpStatus.CREATED)
    @Idempotent
    public ResearchInfrastructureOperationalPeriodDTO addOperationalPeriod(
        @PathVariable Integer researchInfrastructureId,
        @RequestBody @Valid ResearchInfrastructureOperationalPeriodDTO dto) {
        return researchInfrastructureOperationalPeriodService.addOperationalPeriod(
            researchInfrastructureId, dto);
    }

    @PutMapping("/{periodId}")
    @PreAuthorize("hasAuthority('EDIT_RESEARCH_INFRASTRUCTURES')")
    @ResearchInfrastructureEditCheck
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void updateOperationalPeriod(@PathVariable Integer researchInfrastructureId,
                                        @PathVariable Integer periodId,
                                        @RequestBody @Valid
                                        ResearchInfrastructureOperationalPeriodDTO dto) {
        researchInfrastructureOperationalPeriodService.updateOperationalPeriod(
            researchInfrastructureId, periodId, dto);
    }

    @DeleteMapping("/{periodId}")
    @PreAuthorize("hasAuthority('EDIT_RESEARCH_INFRASTRUCTURES')")
    @ResearchInfrastructureEditCheck
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteOperationalPeriod(@PathVariable Integer researchInfrastructureId,
                                        @PathVariable Integer periodId) {
        researchInfrastructureOperationalPeriodService.deleteOperationalPeriod(
            researchInfrastructureId, periodId);
    }
}
