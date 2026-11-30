package rs.teslaris.exporter.configuration;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import rs.teslaris.core.service.interfaces.identifier.IdentifierService;
import rs.teslaris.exporter.util.PushTargetsConfigurationLoader;
import rs.teslaris.exporter.util.PushTargetsConfigurationLoader.PushTarget;
import rs.teslaris.exporter.util.push.NavigationIdentifiers;

// A landing page can show the address of an entity before the first push.
@Component
@RequiredArgsConstructor
@Slf4j
public class PushNavigationIdentifierInitializer {

    private final IdentifierService identifierService;


    @EventListener(ApplicationReadyEvent.class)
    public void ensureNavigationIdentifiers() {
        PushTargetsConfigurationLoader.enabledTargets().forEach(this::ensure);
    }

    private void ensure(PushTarget target) {
        try {
            identifierService.getOrCreateNavigationIdentifier(
                NavigationIdentifiers.describe(target));
        } catch (RuntimeException e) {
            log.error("Identifier '{}' of push target '{}' is not usable. Reason: {}",
                target.navigationIdentifierCode(), target.identifier(), e.getMessage(), e);
        }
    }
}
