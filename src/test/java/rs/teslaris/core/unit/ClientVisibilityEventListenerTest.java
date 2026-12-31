package rs.teslaris.core.unit;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import rs.teslaris.core.applicationevent.ClientInstitutionScopeChangedEvent;
import rs.teslaris.core.configuration.CachingConfiguration;
import rs.teslaris.core.indexrepository.DocumentPublicationIndexRepository;
import rs.teslaris.core.indexrepository.PersonIndexRepository;
import rs.teslaris.core.revision.ClientVisibilityRefresher;
import rs.teslaris.core.service.impl.eventlistener.ClientVisibilityEventListener;
import rs.teslaris.core.service.interfaces.institution.OrganisationUnitService;
import rs.teslaris.core.util.visibility.ClientVisibility;

public class ClientVisibilityEventListenerTest {

    private OrganisationUnitService organisationUnitService;

    private ClientVisibilityRefresher firstRefresher;

    private ClientVisibilityRefresher secondRefresher;

    private Cache cache;

    private ClientVisibilityEventListener listener;

    @BeforeEach
    void setUp() {
        organisationUnitService = mock(OrganisationUnitService.class);
        firstRefresher = mock(ClientVisibilityRefresher.class);
        secondRefresher = mock(ClientVisibilityRefresher.class);
        cache = mock(Cache.class);
        var cacheManager = mock(CacheManager.class);
        when(cacheManager.getCache(CachingConfiguration.OU_HIERARCHY_CACHE)).thenReturn(cache);
        when(organisationUnitService.getOrganisationUnitIdsFromSubHierarchy(1))
            .thenReturn(List.of(2, 1));
        listener = new ClientVisibilityEventListener(List.of(firstRefresher, secondRefresher),
            organisationUnitService, cacheManager);
    }

    @AfterEach
    void tearDown() {
        requireCrisClient(false);
    }

    private void requireCrisClient(boolean required) {
        new ClientVisibility(organisationUnitService,
            mock(DocumentPublicationIndexRepository.class), mock(PersonIndexRepository.class),
            required, false);
    }

    @Test
    void shouldSkipRefreshWhenTogglesAreOff() {
        // Given
        requireCrisClient(false);

        // When
        listener.handleClientInstitutionScopeChanged(
            new ClientInstitutionScopeChangedEvent(List.of(1)));

        // Then
        verify(firstRefresher, never()).refresh(any());
        verify(cache, never()).clear();
    }

    @Test
    void shouldRefreshWholeSubHierarchyEvenIfOneRefresherFails() {
        // Given
        requireCrisClient(true);
        doThrow(new IllegalStateException("broken")).when(firstRefresher).refresh(any());

        // When
        listener.handleClientInstitutionScopeChanged(
            new ClientInstitutionScopeChangedEvent(List.of(1)));

        // Then
        verify(cache).clear();
        verify(secondRefresher).refresh(Set.of(1, 2));
    }
}
