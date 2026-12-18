package rs.teslaris.exporter.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;
import rs.teslaris.exporter.repository.CommonExportStateRepository;

@Component
@RequiredArgsConstructor
@Slf4j
@Order(Ordered.HIGHEST_PRECEDENCE)
public class CommonExportSweeper {

    private final CommonExportStateRepository commonExportStateRepository;


    @EventListener(ApplicationReadyEvent.class)
    public void failInterruptedExports() {
        try {
            var sweptCount = commonExportStateRepository.failRunningExports(
                "Interrupted by an application restart.");

            if (sweptCount > 0) {
                log.warn("Marked {} common export(s) as failed, a restart interrupted them.",
                    sweptCount);
            }
        } catch (DataAccessException e) {
            log.warn("Could not mark interrupted common exports as failed, as Mongo is not " +
                "reachable. The next startup tries again.", e);
        }
    }
}
