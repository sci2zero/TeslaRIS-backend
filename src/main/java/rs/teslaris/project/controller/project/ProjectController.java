package rs.teslaris.project.controller.project;

import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import rs.teslaris.core.annotation.Idempotent;
import rs.teslaris.core.dto.project.OrganisationUnitProjectContributionDTO;
import rs.teslaris.core.dto.project.PersonProjectContributionDTO;
import rs.teslaris.core.dto.project.ProjectDTO;
import rs.teslaris.core.dto.project.ProjectsRelationDTO;
import rs.teslaris.core.model.project.ProjectStatus;
import rs.teslaris.core.service.interfaces.person.PersonService;
import rs.teslaris.core.service.interfaces.user.UserService;
import rs.teslaris.core.util.jwt.JwtUtil;
import rs.teslaris.core.util.signposting.LinksetFormat;
import rs.teslaris.core.util.visibility.VisibilityFilter;
import rs.teslaris.project.annotation.ProjectEditCheck;
import rs.teslaris.project.indexmodel.project.ProjectIndex;
import rs.teslaris.project.service.interfaces.project.ProjectCreationService;
import rs.teslaris.project.service.interfaces.project.ProjectService;
import rs.teslaris.project.util.ProjectSignpostingBuilder;

@RestController
@RequestMapping("/api/project")
@RequiredArgsConstructor
public class ProjectController {

    private final ProjectService projectService;

    private final ProjectCreationService projectCreationService;

    private final JwtUtil tokenUtil;

    private final PersonService personService;

    private final UserService userService;

    private final ProjectSignpostingBuilder projectSignpostingBuilder;

    @GetMapping("/{projectId}/can-edit")
    @PreAuthorize("hasAuthority('EDIT_PROJECTS')")
    @ProjectEditCheck
    public boolean canEditProject(@PathVariable Integer projectId) {
        return true;
    }

    @GetMapping("/search")
    public Page<ProjectIndex> searchProjects(@RequestParam List<String> tokens,
                                             @RequestParam(required = false)
                                             LocalDate dateFrom,
                                             @RequestParam(required = false)
                                             LocalDate dateTo,
                                             @RequestParam(required = false)
                                             boolean onlyActive,
                                             @RequestParam(required = false)
                                             boolean onlyWithoutContributions,
                                             @RequestParam(required = false)
                                             List<ProjectStatus> allowedStatuses,
                                             @ModelAttribute VisibilityFilter visibilityFilter,
                                             Pageable pageable) {
        return projectService.searchProjects(tokens, dateFrom, dateTo, onlyActive,
            onlyWithoutContributions, allowedStatuses, pageable, visibilityFilter);
    }

    @GetMapping("/for-researcher/{personId}")
    public Page<ProjectIndex> findProjectsForPerson(@PathVariable Integer personId,
                                                    @RequestParam(required = false)
                                                    List<String> tokens,
                                                    @RequestParam(required = false)
                                                    boolean onlyActive,
                                                    @RequestParam(required = false)
                                                    List<ProjectStatus> allowedStatuses,
                                                    Pageable pageable) {
        return projectService.findProjectsForPerson(personId, tokens, onlyActive, allowedStatuses,
            pageable);
    }

    @GetMapping("/for-researcher/{personId}/active")
    public Page<ProjectIndex> findActiveProjectsForPerson(@PathVariable Integer personId,
                                                          @RequestParam Integer year,
                                                          Pageable pageable) {
        return projectService.findActiveProjectsForPerson(personId, year, pageable);
    }

    @GetMapping("/shared/{sourcePersonId}/{targetPersonId}")
    public Page<ProjectIndex> findSharedProjects(@PathVariable Integer sourcePersonId,
                                                 @PathVariable Integer targetPersonId,
                                                 @RequestParam Integer yearFrom,
                                                 @RequestParam Integer yearTo,
                                                 Pageable pageable) {
        return projectService.findSharedProjects(sourcePersonId, targetPersonId, yearFrom,
            yearTo, pageable);
    }

    @GetMapping("/shared/organisation-unit/{sourceOrganisationUnitId}/{targetOrganisationUnitId}")
    public Page<ProjectIndex> findSharedProjectsOfOrganisationUnits(
        @PathVariable Integer sourceOrganisationUnitId,
        @PathVariable Integer targetOrganisationUnitId,
        @RequestParam Integer yearFrom,
        @RequestParam Integer yearTo,
        Pageable pageable) {
        return projectService.findSharedProjectsOfOrganisationUnits(sourceOrganisationUnitId,
            targetOrganisationUnitId, yearFrom, yearTo, pageable);
    }

    @GetMapping("/for-organisation-unit/{organisationUnitId}/active")
    public Page<ProjectIndex> findActiveProjectsForOrganisationUnit(
        @PathVariable Integer organisationUnitId,
        @RequestParam Integer year,
        Pageable pageable) {
        return projectService.findActiveProjectsForOrganisationUnit(organisationUnitId, year,
            pageable);
    }

    @GetMapping("/for-organisation-unit/{organisationUnitId}")
    public Page<ProjectIndex> findProjectsForOrganisationUnit(
        @PathVariable Integer organisationUnitId,
        @RequestParam(required = false) List<String> tokens,
        @RequestParam(required = false) boolean onlyActive,
        @RequestParam(required = false) List<ProjectStatus> allowedStatuses,
        Pageable pageable) {
        return projectService.findProjectsForOrganisationUnit(organisationUnitId, tokens,
            onlyActive,
            allowedStatuses, pageable);
    }

    @GetMapping("/count")
    public Long countAll() {
        return projectService.getProjectCount();
    }

    @GetMapping("/{projectId}")
    public ResponseEntity<ProjectDTO> readProject(@PathVariable Integer projectId) {
        var dto = projectService.readProject(projectId);

        return ResponseEntity.ok()
            .headers(projectSignpostingBuilder.buildProjectHeaders(dto))
            .body(dto);
    }

    @GetMapping("/linkset/{projectId}/{linksetFormat}")
    public ResponseEntity<String> getProjectLinkset(@PathVariable Integer projectId,
                                                    @PathVariable LinksetFormat linksetFormat) {
        var dto = projectService.readProject(projectId);

        return ResponseEntity.ok()
            .header(HttpHeaders.CONTENT_TYPE, linksetFormat.getValue())
            .body(projectSignpostingBuilder.buildProjectLinkset(dto, linksetFormat));
    }

    @PostMapping
    @PreAuthorize("hasAuthority('EDIT_PROJECTS')")
    @ProjectEditCheck("CREATE")
    @ResponseStatus(HttpStatus.CREATED)
    @Idempotent
    public ProjectDTO createProject(
        @RequestBody @Valid ProjectDTO projectDTO) {
        var savedProject = projectCreationService.createProject(projectDTO);
        projectDTO.setId(savedProject.getId());

        return projectDTO;
    }

    @PutMapping("/{projectId}")
    @PreAuthorize("hasAuthority('EDIT_PROJECTS')")
    @ProjectEditCheck
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void updateProject(@PathVariable Integer projectId,
                              @RequestBody @Valid ProjectDTO projectDTO) {
        projectService.updateProject(projectId, projectDTO);
    }

    @DeleteMapping("/{projectId}")
    @PreAuthorize("hasAuthority('DELETE_PROJECTS')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteProjects(@PathVariable Integer projectId) {
        projectService.deleteProject(projectId);
    }

    @PatchMapping("/{projectId}/unbind-researcher")
    @PreAuthorize("hasAuthority('UNBIND_YOURSELF_FROM_PROJECT')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @ProjectEditCheck
    public void unbindResearcherFromProject(@PathVariable Integer projectId,
                                            @RequestHeader(value = "Authorization")
                                            String bearerToken) {
        var userId = tokenUtil.extractUserIdFromToken(bearerToken);
        var personId = personService.getPersonIdForUserId(userId);

        projectService.unbindResearcherFromProject(personId, projectId);
    }

    @PatchMapping("/{projectId}/unbind-institution-researchers")
    @PreAuthorize("hasAuthority('UNBIND_EMPLOYEES_FROM_PROJECT')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @ProjectEditCheck
    public void unbindInstitutionResearchersFromProject(@PathVariable Integer projectId,
                                                        @RequestHeader(value = "Authorization")
                                                        String bearerToken) {
        var userId = tokenUtil.extractUserIdFromToken(bearerToken);
        var institutionId = userService.getUserOrganisationUnitId(userId);

        projectService.unbindInstitutionResearchersFromProject(institutionId, projectId);
    }


    @PostMapping("/{projectId}/add-person")
    @PreAuthorize("hasAuthority('EDIT_PROJECTS')")
    @ProjectEditCheck
    @ResponseStatus(HttpStatus.CREATED)
    @Idempotent
    public PersonProjectContributionDTO addProjectPerson(
        @PathVariable Integer projectId,
        @RequestBody @Valid PersonProjectContributionDTO personContribution) {
        return projectService.addPerson(projectId, personContribution);
    }

    @DeleteMapping("/{projectId}/remove-person/{personContributionId}")
    @PreAuthorize("hasAuthority('DELETE_PROJECTS')")
    @ProjectEditCheck
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeProjectPerson(@PathVariable Integer projectId,
                                    @PathVariable Integer personContributionId) {
        projectService.removePerson(projectId, personContributionId);
    }

    @PostMapping("/{projectId}/add-organisation")
    @PreAuthorize("hasAuthority('EDIT_PROJECTS')")
    @ProjectEditCheck
    @ResponseStatus(HttpStatus.CREATED)
    @Idempotent
    public OrganisationUnitProjectContributionDTO addProjectOrganisation(
        @PathVariable Integer projectId,
        @RequestBody @Valid OrganisationUnitProjectContributionDTO organisationContribution) {
        return projectService.addOrganisation(projectId, organisationContribution);
    }

    @DeleteMapping("/{projectId}/remove-organisation/{organisationContributionId}")
    @PreAuthorize("hasAuthority('DELETE_PROJECTS')")
    @ProjectEditCheck
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeProjectOrganisation(
        @PathVariable Integer projectId,
        @PathVariable Integer organisationContributionId) {
        projectService.removeOrganisation(projectId, organisationContributionId);
    }

    @PostMapping("/{projectId}/add-relation")
    @PreAuthorize("hasAuthority('EDIT_PROJECTS')")
    @ProjectEditCheck
    @ResponseStatus(HttpStatus.CREATED)
    @Idempotent
    public ProjectsRelationDTO addProjectRelation(
        @PathVariable Integer projectId,
        @RequestBody @Valid ProjectsRelationDTO relation) {
        return projectService.addProjectRelation(projectId, relation);
    }

    @DeleteMapping("/{projectId}/remove-relation/{relationId}")
    @PreAuthorize("hasAuthority('EDIT_PROJECTS')")
    @ProjectEditCheck
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeProjectRelation(@PathVariable Integer projectId,
                                      @PathVariable Integer relationId) {
        projectService.removeProjectRelation(projectId, relationId);
    }
}
