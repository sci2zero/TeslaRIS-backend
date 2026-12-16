package rs.teslaris.project.service.impl.project.eventlistener;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.CacheManager;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import rs.teslaris.core.applicationevent.OrganisationUnitForceDeletionEvent;
import rs.teslaris.core.applicationevent.OrganisationUnitSignificantChangeEvent;
import rs.teslaris.core.applicationevent.PersonEmploymentOUHierarchyStructureChangedEvent;
import rs.teslaris.core.configuration.CachingConfiguration;
import rs.teslaris.project.indexmodel.project.ProjectIndex;
import rs.teslaris.project.indexrepository.project.ProjectIndexRepository;
import rs.teslaris.project.service.interfaces.project.ProjectService;

@Component
@RequiredArgsConstructor
@Slf4j
public class ProjectHierarchyEventListener {

    private static final int PAGE_SIZE = 500;

    private final ProjectIndexRepository projectIndexRepository;

    private final ProjectService projectService;

    private final CacheManager cacheManager;


    @Async("taskExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void handleOrganisationUnitHierarchyChange(
        OrganisationUnitSignificantChangeEvent event) {
        if (Objects.isNull(event.getOrganisationUnitId())) {
            return;
        }

        refreshProjectsOfOrganisationUnit(event.getOrganisationUnitId());
    }

    @Async("taskExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void handleOrganisationUnitForceDeletion(OrganisationUnitForceDeletionEvent event) {
        refreshProjectsOfOrganisationUnit(event.organisationUnitId());
    }

    private void refreshProjectsOfOrganisationUnit(Integer organisationUnitId) {
        var hierarchyCache = cacheManager.getCache(CachingConfiguration.OU_HIERARCHY_CACHE);
        if (Objects.nonNull(hierarchyCache)) {
            hierarchyCache.clear();
        }

        refreshProjects(pageable -> projectIndexRepository.findByOrganisationUnitId(
            organisationUnitId, pageable));
    }

    @Async("taskExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void handlePersonEmploymentChange(
        PersonEmploymentOUHierarchyStructureChangedEvent event) {
        if (Objects.isNull(event.getPersonId())) {
            return;
        }

        refreshProjects(pageable -> projectIndexRepository.findByPersonId(
            event.getPersonId(), pageable));
    }

    private void refreshProjects(Function<Pageable, Page<ProjectIndex>> pageFetcher) {
        var projectIds = new ArrayList<Integer>();
        var pageNumber = 0;
        Page<ProjectIndex> page;

        do {
            page = pageFetcher.apply(
                PageRequest.of(pageNumber, PAGE_SIZE, Sort.by(Sort.Direction.ASC, "databaseId")));
            page.getContent().stream()
                .map(ProjectIndex::getDatabaseId)
                .filter(Objects::nonNull)
                .forEach(projectIds::add);
            pageNumber++;
        } while (page.hasNext());

        refreshAll(projectIds);
    }

    private void refreshAll(List<Integer> projectIds) {
        projectIds.forEach(projectId -> {
            try {
                projectService.refreshProjectIndex(projectId);
            } catch (RuntimeException e) {
                log.error("Unable to refresh index of project {}. Reason: {}", projectId,
                    e.getMessage());
            }
        });
    }
}
