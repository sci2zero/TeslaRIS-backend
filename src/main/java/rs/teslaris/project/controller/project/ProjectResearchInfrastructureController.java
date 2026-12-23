package rs.teslaris.project.controller.project;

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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import rs.teslaris.core.annotation.Idempotent;
import rs.teslaris.core.annotation.Traceable;
import rs.teslaris.core.dto.funding.FundingPartDTO;
import rs.teslaris.core.dto.project.ProjectResearchInfrastructureDTO;
import rs.teslaris.core.service.interfaces.project.ProjectResearchInfrastructureService;
import rs.teslaris.project.annotation.ProjectEditCheck;

@RestController
@RequestMapping("/api/project/{projectId}/research-infrastructure")
@RequiredArgsConstructor
@Traceable
public class ProjectResearchInfrastructureController {

    private final ProjectResearchInfrastructureService projectResearchInfrastructureService;


    @GetMapping
    public List<ProjectResearchInfrastructureDTO> readLinks(@PathVariable Integer projectId) {
        return projectResearchInfrastructureService.readLinksForProject(projectId);
    }

    @GetMapping("/funding-parts")
    @PreAuthorize("hasAuthority('EDIT_PROJECTS')")
    @ProjectEditCheck
    public List<FundingPartDTO> readAvailableFundingParts(
        @PathVariable Integer projectId, @RequestParam(required = false) Integer linkId) {
        return projectResearchInfrastructureService.readAvailableFundingParts(projectId, linkId);
    }

    @PostMapping
    @PreAuthorize("hasAuthority('EDIT_PROJECTS')")
    @ProjectEditCheck
    @ResponseStatus(HttpStatus.CREATED)
    @Idempotent
    public ProjectResearchInfrastructureDTO addLink(@PathVariable Integer projectId,
                                                    @RequestBody @Valid
                                                    ProjectResearchInfrastructureDTO dto) {
        return projectResearchInfrastructureService.addLinkForProject(projectId, dto);
    }

    @PutMapping("/{linkId}")
    @PreAuthorize("hasAuthority('EDIT_PROJECTS')")
    @ProjectEditCheck
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void updateLink(@PathVariable Integer projectId, @PathVariable Integer linkId,
                           @RequestBody @Valid ProjectResearchInfrastructureDTO dto) {
        projectResearchInfrastructureService.updateLinkForProject(projectId, linkId, dto);
    }

    @DeleteMapping("/{linkId}")
    @PreAuthorize("hasAuthority('EDIT_PROJECTS')")
    @ProjectEditCheck
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteLink(@PathVariable Integer projectId, @PathVariable Integer linkId) {
        projectResearchInfrastructureService.deleteLinkForProject(projectId, linkId);
    }
}
