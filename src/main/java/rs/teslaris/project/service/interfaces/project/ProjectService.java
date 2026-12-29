package rs.teslaris.project.service.interfaces.project;

import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import rs.teslaris.core.dto.project.OrganisationUnitProjectContributionDTO;
import rs.teslaris.core.dto.project.PersonProjectContributionDTO;
import rs.teslaris.core.dto.project.ProjectDTO;
import rs.teslaris.core.dto.project.ProjectsRelationDTO;
import rs.teslaris.core.model.project.ProjectStatus;
import rs.teslaris.core.service.interfaces.JPAService;
import rs.teslaris.core.util.institution.OrganisationUnitAssociationCalculator.OrganisationUnitAssociation;
import rs.teslaris.core.util.reindex.ReindexResumeState;
import rs.teslaris.core.util.visibility.VisibilityFilter;
import rs.teslaris.project.indexmodel.project.ProjectIndex;
import rs.teslaris.project.model.project.Project;

@Service
public interface ProjectService extends JPAService<Project> {

    default Page<ProjectIndex> searchProjects(List<String> tokens,
                                              LocalDate dateFrom,
                                              LocalDate dateTo,
                                              boolean onlyActive,
                                              boolean onlyWithoutContributions,
                                              List<ProjectStatus> allowedStatuses,
                                              Pageable pageable) {
        return searchProjects(tokens, dateFrom, dateTo, onlyActive, onlyWithoutContributions,
            allowedStatuses, pageable, VisibilityFilter.ALL);
    }

    Page<ProjectIndex> searchProjects(List<String> tokens,
                                      LocalDate dateFrom,
                                      LocalDate dateTo,
                                      boolean onlyActive,
                                      boolean onlyWithoutContributions,
                                      List<ProjectStatus> allowedStatuses,
                                      Pageable pageable,
                                      VisibilityFilter visibilityFilter);

    Page<ProjectIndex> findProjectsForPerson(Integer personId, List<String> tokens,
                                             boolean onlyActive,
                                             List<ProjectStatus> allowedStatuses,
                                             Pageable pageable);

    /**
     * Projects the person took part in during the given year, within the intersection of the
     * project's and the contribution's date ranges.
     */
    Page<ProjectIndex> findActiveProjectsForPerson(Integer personId, Integer year,
                                                   Pageable pageable);

    /**
     * Like {@link #findActiveProjectsForPerson}, for the organisation unit and its sub-units.
     */
    Page<ProjectIndex> findActiveProjectsForOrganisationUnit(Integer organisationUnitId,
                                                             Integer year, Pageable pageable);

    Page<ProjectIndex> findSharedProjects(Integer sourcePersonId, Integer targetPersonId,
                                          Integer yearFrom, Integer yearTo, Pageable pageable);

    Page<ProjectIndex> findSharedProjectsOfOrganisationUnits(Integer sourceOrganisationUnitId,
                                                             Integer targetOrganisationUnitId,
                                                             Integer yearFrom, Integer yearTo,
                                                             Pageable pageable);

    Page<ProjectIndex> findProjectsForOrganisationUnit(Integer organisationUnitId,
                                                       List<String> tokens, boolean onlyActive,
                                                       List<ProjectStatus> allowedStatuses,
                                                       Pageable pageable);

    Long getProjectCount();

    ProjectDTO readProject(Integer projectId);

    List<Integer> getContributorIds(Integer projectId);

    OrganisationUnitAssociation calculateAssociation(Integer projectId);

    List<Integer> getContributingOrganisationUnitIds(Integer projectId);

    Project createProject(ProjectDTO projectDTO);

    void updateProject(Integer projectId, ProjectDTO projectDTO);

    void deleteProject(Integer projectId);

    void unbindResearcherFromProject(Integer personId, Integer projectId);

    void unbindInstitutionResearchersFromProject(Integer institutionId, Integer projectId);

    PersonProjectContributionDTO addPerson(Integer projectId,
                                           PersonProjectContributionDTO personDto);

    void removePerson(Integer projectId, Integer personId);

    OrganisationUnitProjectContributionDTO addOrganisation(Integer projectId,
                                                           OrganisationUnitProjectContributionDTO organisationDto);

    void removeOrganisation(Integer projectId, Integer organisationId);

    ProjectsRelationDTO addProjectRelation(Integer projectId, ProjectsRelationDTO relationDto);

    void removeProjectRelation(Integer projectId, Integer relationId);

    CompletableFuture<Void> reindexProject(ReindexResumeState resumeState);

    void indexProject(Project project, ProjectIndex index);

    /**
     * Rebuilds the index of a project whose scope changed through a record of its own, such as a
     * funding that brings in a funder.
     */
    void refreshProjectIndex(Integer projectId);
}
