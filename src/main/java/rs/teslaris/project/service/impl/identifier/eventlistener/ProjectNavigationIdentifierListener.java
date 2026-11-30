package rs.teslaris.project.service.impl.identifier.eventlistener;

import jakarta.persistence.EntityManager;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import rs.teslaris.core.applicationevent.PushNavigationIdentifiersEvent;
import rs.teslaris.core.model.commontypes.ApplicableEntityType;
import rs.teslaris.core.model.identifier.EntityIdentifier;
import rs.teslaris.core.service.impl.identifier.eventlistener.NavigationIdentifierWriter;
import rs.teslaris.project.model.funding.Funding;
import rs.teslaris.project.model.identifier.FundingIdentifier;
import rs.teslaris.project.model.identifier.ProjectIdentifier;
import rs.teslaris.project.model.project.Project;

@Component
@RequiredArgsConstructor
@Slf4j
public class ProjectNavigationIdentifierListener {

    private final NavigationIdentifierWriter navigationIdentifierWriter;

    private final EntityManager entityManager;


    @Async("taskExecutor")
    @EventListener
    protected void handlePushedNavigationIdentifiers(PushNavigationIdentifiersEvent event) {
        try {
            event.entries().stream()
                .filter(entry -> Objects.nonNull(entry.databaseId()) &&
                    Objects.nonNull(entry.value()))
                .filter(entry -> entry.entityType() == ApplicableEntityType.PROJECT ||
                    entry.entityType() == ApplicableEntityType.FUNDING)
                .collect(Collectors.groupingBy(PushNavigationIdentifiersEvent.Entry::entityType))
                .forEach((entityType, entries) -> write(event.identifierCode(), entityType,
                    entries));
        } catch (Exception e) {
            log.error("Unable to save the navigation identifiers of '{}'. Reason: {}",
                event.identifierCode(), e.getMessage(), e);
        }
    }

    private void write(String identifierCode, ApplicableEntityType entityType,
                       List<PushNavigationIdentifiersEvent.Entry> entries) {
        if (entityType == ApplicableEntityType.PROJECT) {
            navigationIdentifierWriter.write(identifierCode, ProjectIdentifier.class, entries,
                projectIdentifier());
        } else {
            navigationIdentifierWriter.write(identifierCode, FundingIdentifier.class, entries,
                fundingIdentifier());
        }
    }

    private Function<Integer, EntityIdentifier> projectIdentifier() {
        return databaseId -> {
            var entityIdentifier = new ProjectIdentifier();
            entityIdentifier.setProject(entityManager.getReference(Project.class, databaseId));
            return entityIdentifier;
        };
    }

    private Function<Integer, EntityIdentifier> fundingIdentifier() {
        return databaseId -> {
            var entityIdentifier = new FundingIdentifier();
            entityIdentifier.setFunding(entityManager.getReference(Funding.class, databaseId));
            return entityIdentifier;
        };
    }
}
