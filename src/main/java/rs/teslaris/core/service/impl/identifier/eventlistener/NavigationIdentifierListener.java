package rs.teslaris.core.service.impl.identifier.eventlistener;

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
import rs.teslaris.core.model.document.Document;
import rs.teslaris.core.model.document.Event;
import rs.teslaris.core.model.document.PublicationSeries;
import rs.teslaris.core.model.identifier.DocumentIdentifier;
import rs.teslaris.core.model.identifier.EntityIdentifier;
import rs.teslaris.core.model.identifier.EventIdentifier;
import rs.teslaris.core.model.identifier.OrganisationUnitIdentifier;
import rs.teslaris.core.model.identifier.PersonIdentifier;
import rs.teslaris.core.model.identifier.PublicationSeriesIdentifier;
import rs.teslaris.core.model.institution.OrganisationUnit;
import rs.teslaris.core.model.person.Person;

// The core module does not use the project module, so projects and fundings have their own
// listener.
@Component
@RequiredArgsConstructor
@Slf4j
public class NavigationIdentifierListener {

    private final NavigationIdentifierWriter navigationIdentifierWriter;

    private final EntityManager entityManager;


    @Async("taskExecutor")
    @EventListener
    protected void handlePushedNavigationIdentifiers(PushNavigationIdentifiersEvent event) {
        try {
            event.entries().stream()
                .filter(entry -> Objects.nonNull(entry.databaseId()) &&
                    Objects.nonNull(entry.value()))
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
        switch (entityType) {
            case ORGANISATION_UNIT -> navigationIdentifierWriter.write(identifierCode,
                OrganisationUnitIdentifier.class, entries, organisationUnitIdentifier());
            case PERSON -> navigationIdentifierWriter.write(identifierCode, PersonIdentifier.class,
                entries, personIdentifier());
            case EVENT -> navigationIdentifierWriter.write(identifierCode, EventIdentifier.class,
                entries, eventIdentifier());
            case PUBLICATION_SERIES -> navigationIdentifierWriter.write(identifierCode,
                PublicationSeriesIdentifier.class, entries, publicationSeriesIdentifier());
            case DOCUMENT -> navigationIdentifierWriter.write(identifierCode,
                DocumentIdentifier.class, entries, documentIdentifier());
            default -> {
                // Projects, fundings and research areas are not handled here.
            }
        }
    }

    private Function<Integer, EntityIdentifier> organisationUnitIdentifier() {
        return databaseId -> {
            var entityIdentifier = new OrganisationUnitIdentifier();
            entityIdentifier.setOrganisationUnit(
                entityManager.getReference(OrganisationUnit.class, databaseId));
            return entityIdentifier;
        };
    }

    private Function<Integer, EntityIdentifier> personIdentifier() {
        return databaseId -> {
            var entityIdentifier = new PersonIdentifier();
            entityIdentifier.setPerson(entityManager.getReference(Person.class, databaseId));
            return entityIdentifier;
        };
    }

    private Function<Integer, EntityIdentifier> eventIdentifier() {
        return databaseId -> {
            var entityIdentifier = new EventIdentifier();
            entityIdentifier.setEvent(entityManager.getReference(Event.class, databaseId));
            return entityIdentifier;
        };
    }

    private Function<Integer, EntityIdentifier> publicationSeriesIdentifier() {
        return databaseId -> {
            var entityIdentifier = new PublicationSeriesIdentifier();
            entityIdentifier.setPublicationSeries(
                entityManager.getReference(PublicationSeries.class, databaseId));
            return entityIdentifier;
        };
    }

    private Function<Integer, EntityIdentifier> documentIdentifier() {
        return databaseId -> {
            var entityIdentifier = new DocumentIdentifier();
            entityIdentifier.setDocument(entityManager.getReference(Document.class, databaseId));
            return entityIdentifier;
        };
    }
}
