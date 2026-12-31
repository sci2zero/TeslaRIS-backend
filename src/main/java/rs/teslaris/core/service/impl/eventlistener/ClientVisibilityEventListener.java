package rs.teslaris.core.service.impl.eventlistener;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.CacheManager;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import rs.teslaris.core.applicationevent.ClientInstitutionScopeChangedEvent;
import rs.teslaris.core.configuration.CachingConfiguration;
import rs.teslaris.core.revision.ClientVisibilityRefresher;
import rs.teslaris.core.service.interfaces.institution.OrganisationUnitService;
import rs.teslaris.core.util.visibility.ClientVisibility;

@Component
@RequiredArgsConstructor
@Slf4j
public class ClientVisibilityEventListener {

    private final List<ClientVisibilityRefresher> refreshers;

    private final OrganisationUnitService organisationUnitService;

    private final CacheManager cacheManager;


    @Async("taskExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    public void handleClientInstitutionScopeChanged(ClientInstitutionScopeChangedEvent event) {
        if (!ClientVisibility.isAnyClientRequired()) {
            return;
        }

        var hierarchyCache = cacheManager.getCache(CachingConfiguration.OU_HIERARCHY_CACHE);
        if (Objects.nonNull(hierarchyCache)) {
            hierarchyCache.clear();
        }

        var affectedIds = new HashSet<Integer>();
        event.organisationUnitIds().forEach(organisationUnitId -> affectedIds.addAll(
            organisationUnitService.getOrganisationUnitIdsFromSubHierarchy(organisationUnitId)));

        refreshers.forEach(refresher -> {
            try {
                refresher.refresh(affectedIds);
            } catch (RuntimeException e) {
                log.error("Unable to refresh client visibility for organisation units {}. " +
                    "Reason: {}", event.organisationUnitIds(), e.getMessage(), e);
            }
        });
    }
}
