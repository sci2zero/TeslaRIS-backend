package rs.teslaris.core.service.impl.identifier.eventlistener;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import rs.teslaris.core.applicationevent.PushNavigationIdentifiersEvent;
import rs.teslaris.core.model.identifier.EntityIdentifier;
import rs.teslaris.core.repository.identifier.EntityIdentifierRepository;
import rs.teslaris.core.service.interfaces.identifier.IdentifierService;

// An existing row is always current, because the value holds the code and the entity id.
@Component
@RequiredArgsConstructor
@Slf4j
public class NavigationIdentifierWriter {

    private final IdentifierService identifierService;

    private final EntityIdentifierRepository entityIdentifierRepository;


    @Transactional
    public void write(String identifierCode, Class<? extends EntityIdentifier> identifierType,
                      List<PushNavigationIdentifiersEvent.Entry> entries,
                      Function<Integer, EntityIdentifier> factory) {
        if (entries.isEmpty()) {
            return;
        }

        var identifier = identifierService.getIdentifierByCode(identifierCode);

        if (Objects.isNull(identifier)) {
            log.warn("Identifier '{}' does not exist, skipping {} navigation identifier(s).",
                identifierCode, entries.size());
            return;
        }

        var existingIdentifiers = findExisting(identifierType, entries);

        entries.forEach(entry -> {
            var existingIdentifier = existingIdentifiers.get(entry.value());

            if (entry.removed()) {
                if (Objects.nonNull(existingIdentifier)) {
                    entityIdentifierRepository.delete(existingIdentifier);
                }
                return;
            }

            if (Objects.isNull(existingIdentifier)) {
                var entityIdentifier = factory.apply(entry.databaseId());
                entityIdentifier.setIdentifier(identifier);
                entityIdentifier.setValue(entry.value());
                entityIdentifierRepository.save(entityIdentifier);
            }
        });
    }

    private Map<String, EntityIdentifier> findExisting(
        Class<? extends EntityIdentifier> identifierType,
        List<PushNavigationIdentifiersEvent.Entry> entries) {
        var values = entries.stream().map(PushNavigationIdentifiersEvent.Entry::value).distinct()
            .toList();

        return entityIdentifierRepository.findByTypeAndValues(identifierType, values).stream()
            .collect(Collectors.toMap(EntityIdentifier::getValue, Function.identity(),
                (first, second) -> first));
    }
}
