package rs.teslaris.core.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import rs.teslaris.core.applicationevent.PushNavigationIdentifiersEvent;
import rs.teslaris.core.model.commontypes.ApplicableEntityType;
import rs.teslaris.core.model.identifier.EntityIdentifier;
import rs.teslaris.core.model.identifier.Identifier;
import rs.teslaris.core.model.identifier.PersonIdentifier;
import rs.teslaris.core.model.person.Person;
import rs.teslaris.core.repository.identifier.EntityIdentifierRepository;
import rs.teslaris.core.service.impl.identifier.eventlistener.NavigationIdentifierWriter;
import rs.teslaris.core.service.interfaces.identifier.IdentifierService;

@ExtendWith(MockitoExtension.class)
public class NavigationIdentifierWriterTest {

    private static final String CODE = "vivo-local";

    private static final String VALUE = "vivo-local:teslaris-person-7";

    @Mock
    private IdentifierService identifierService;

    @Mock
    private EntityIdentifierRepository entityIdentifierRepository;

    @InjectMocks
    private NavigationIdentifierWriter navigationIdentifierWriter;

    private static PushNavigationIdentifiersEvent.Entry entry(boolean removed) {
        return new PushNavigationIdentifiersEvent.Entry(ApplicableEntityType.PERSON, 7, VALUE,
            removed);
    }

    private static EntityIdentifier existingIdentifier() {
        var personIdentifier = new PersonIdentifier();
        personIdentifier.setValue(VALUE);
        return personIdentifier;
    }

    private void givenIdentifier(List<EntityIdentifier> existing) {
        var identifier = new Identifier();
        identifier.setCode(CODE);
        when(identifierService.getIdentifierByCode(CODE)).thenReturn(identifier);
        when(entityIdentifierRepository.findByTypeAndValues(any(), anyCollection()))
            .thenReturn(existing);
    }

    private void write(List<PushNavigationIdentifiersEvent.Entry> entries) {
        navigationIdentifierWriter.write(CODE, PersonIdentifier.class, entries, databaseId -> {
            var personIdentifier = new PersonIdentifier();
            personIdentifier.setPerson(new Person());
            return personIdentifier;
        });
    }

    @Test
    public void shouldSaveMissingIdentifier() {
        // Given
        givenIdentifier(List.of());

        // When
        write(List.of(entry(false)));

        // Then
        var captor = ArgumentCaptor.forClass(EntityIdentifier.class);
        verify(entityIdentifierRepository).save(captor.capture());
        assertEquals(VALUE, captor.getValue().getValue());
        assertEquals(CODE, captor.getValue().getIdentifier().getCode());
    }

    @Test
    public void shouldKeepExistingIdentifier() {
        // Given
        givenIdentifier(List.of(existingIdentifier()));

        // When
        write(List.of(entry(false)));

        // Then
        verify(entityIdentifierRepository, never()).save(any());
        verify(entityIdentifierRepository, never()).delete(any());
    }

    @Test
    public void shouldDeleteIdentifierOfRemovedEntity() {
        // Given
        var existingIdentifier = existingIdentifier();
        givenIdentifier(List.of(existingIdentifier));

        // When
        write(List.of(entry(true)));

        // Then
        verify(entityIdentifierRepository).delete(existingIdentifier);
        verify(entityIdentifierRepository, never()).save(any());
    }

    @Test
    public void shouldDoNothingWhenIdentifierDoesNotExist() {
        // Given
        when(identifierService.getIdentifierByCode(CODE)).thenReturn(null);

        // When
        write(List.of(entry(false)));

        // Then
        verify(entityIdentifierRepository, never()).save(any());
        verify(entityIdentifierRepository, never()).delete(any());
    }
}
