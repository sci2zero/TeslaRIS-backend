package rs.teslaris.project.unit;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import rs.teslaris.core.applicationevent.OrganisationUnitSignificantChangeEvent;
import rs.teslaris.core.applicationevent.PersonEmploymentOUHierarchyStructureChangedEvent;
import rs.teslaris.core.configuration.CachingConfiguration;
import rs.teslaris.project.indexmodel.project.ProjectIndex;
import rs.teslaris.project.indexrepository.project.ProjectIndexRepository;
import rs.teslaris.project.service.impl.project.eventlistener.ProjectHierarchyEventListener;
import rs.teslaris.project.service.interfaces.project.ProjectService;

@SpringBootTest
public class ProjectHierarchyEventListenerTest {

    @Mock
    private ProjectIndexRepository projectIndexRepository;

    @Mock
    private ProjectService projectService;

    @Mock
    private CacheManager cacheManager;

    @InjectMocks
    private ProjectHierarchyEventListener projectHierarchyEventListener;


    private static ProjectIndex project(Integer databaseId) {
        var index = new ProjectIndex();
        index.setDatabaseId(databaseId);
        return index;
    }

    @Test
    public void shouldClearHierarchyCacheAndRefreshProjectsOfUnit() {
        // given
        var cache = mock(Cache.class);
        when(cacheManager.getCache(CachingConfiguration.OU_HIERARCHY_CACHE)).thenReturn(cache);
        when(projectIndexRepository.findByOrganisationUnitId(eq(5), any(Pageable.class)))
            .thenReturn(new PageImpl<>(List.of(project(1), project(2)), PageRequest.of(0, 500),
                2));

        // when
        projectHierarchyEventListener.handleOrganisationUnitHierarchyChange(
            new OrganisationUnitSignificantChangeEvent(5));

        // then
        verify(cache).clear();
        verify(projectService).refreshProjectIndex(1);
        verify(projectService).refreshProjectIndex(2);
    }

    @Test
    public void shouldReadAllPagesBeforeRefreshing() {
        // given
        when(projectIndexRepository.findByOrganisationUnitId(eq(5), any(Pageable.class)))
            .thenAnswer(invocation -> {
                Pageable pageable = invocation.getArgument(1);
                return pageable.getPageNumber() == 0 ?
                    new PageImpl<>(List.of(project(1)), PageRequest.of(0, 500), 501) :
                    new PageImpl<>(List.of(project(2)), PageRequest.of(1, 500), 501);
            });

        // when
        projectHierarchyEventListener.handleOrganisationUnitHierarchyChange(
            new OrganisationUnitSignificantChangeEvent(5));

        // then
        verify(projectService).refreshProjectIndex(1);
        verify(projectService).refreshProjectIndex(2);
    }

    @Test
    public void shouldRefreshProjectsOfPersonWhenEmploymentChanges() {
        // given
        when(projectIndexRepository.findByPersonId(eq(3), any(Pageable.class)))
            .thenReturn(new PageImpl<>(List.of(project(7)), PageRequest.of(0, 500), 1));

        // when
        projectHierarchyEventListener.handlePersonEmploymentChange(
            new PersonEmploymentOUHierarchyStructureChangedEvent(3));

        // then
        verify(projectService).refreshProjectIndex(7);
        verify(cacheManager, never()).getCache(any());
    }

    @Test
    public void shouldKeepRefreshingWhenOneProjectFails() {
        // given
        when(projectIndexRepository.findByPersonId(eq(3), any(Pageable.class)))
            .thenReturn(new PageImpl<>(List.of(project(7), project(8)), PageRequest.of(0, 500),
                2));
        doThrow(new IllegalStateException("broken"))
            .when(projectService).refreshProjectIndex(7);

        // when
        projectHierarchyEventListener.handlePersonEmploymentChange(
            new PersonEmploymentOUHierarchyStructureChangedEvent(3));

        // then
        verify(projectService).refreshProjectIndex(8);
    }
}
