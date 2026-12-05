package rs.teslaris.migrator.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import rs.teslaris.core.dto.person.ImportPersonDTO;
import rs.teslaris.core.dto.person.PersonFieldVisibilityDTO;
import rs.teslaris.core.model.commontypes.ApproveStatus;
import rs.teslaris.core.model.person.Person;
import rs.teslaris.core.service.interfaces.person.PersonFieldVisibilityService;
import rs.teslaris.core.service.interfaces.person.PersonService;
import rs.teslaris.migrator.converter.hydrator.PersonEntityCreator;
import rs.teslaris.migrator.model.MigrationRun;

@ExtendWith(MockitoExtension.class)
public class PersonEntityCreatorTest {

    private static final MigrationRun INDEXING_RUN =
        MigrationRun.builder().id("run-1").performIndex(true).build();

    private static final MigrationRun NON_INDEXING_RUN =
        MigrationRun.builder().id("run-2").performIndex(false).build();

    private static final PersonFieldVisibilityDTO ALL_FIELDS_VISIBLE =
        new PersonFieldVisibilityDTO(true, true, true, true, true, true);

    @Mock
    private PersonService personService;

    @Mock
    private PersonFieldVisibilityService personFieldVisibilityService;

    @InjectMocks
    private PersonEntityCreator creator;


    private static Person person(ApproveStatus status) {
        var person = new Person();
        person.setId(5);
        person.setApproveStatus(status);
        return person;
    }

    @Test
    void shouldMakeAllFieldsVisibleBeforeIndexingWhenPersonIsApproved() {
        // given
        var dto = new ImportPersonDTO();
        var created = person(ApproveStatus.APPROVED);
        when(personService.importPersonWithBasicInfo(dto, false)).thenReturn(created);
        when(personService.findOne(5)).thenReturn(created);

        // when
        var id = creator.create(dto, INDEXING_RUN);

        // then
        assertEquals(5, id);
        var order = inOrder(personService, personFieldVisibilityService);
        order.verify(personService).importPersonWithBasicInfo(dto, false);
        order.verify(personFieldVisibilityService)
            .savePublicFieldConfiguration(5, ALL_FIELDS_VISIBLE);
        order.verify(personService).indexPerson(created);
    }

    @Test
    void shouldMakeAllFieldsVisibleWithoutIndexingWhenRunDoesNotIndex() {
        // given
        var dto = new ImportPersonDTO();
        when(personService.importPersonWithBasicInfo(dto, false))
            .thenReturn(person(ApproveStatus.APPROVED));

        // when
        var id = creator.create(dto, NON_INDEXING_RUN);

        // then
        assertEquals(5, id);
        verify(personFieldVisibilityService).savePublicFieldConfiguration(5, ALL_FIELDS_VISIBLE);
        verify(personService, never()).indexPerson(any());
    }

    @Test
    void shouldMakeAllFieldsVisibleWithoutIndexingWhenPersonIsNotApproved() {
        // given
        var dto = new ImportPersonDTO();
        when(personService.importPersonWithBasicInfo(dto, false))
            .thenReturn(person(ApproveStatus.REQUESTED));

        // when
        var id = creator.create(dto, INDEXING_RUN);

        // then
        assertEquals(5, id);
        verify(personFieldVisibilityService).savePublicFieldConfiguration(5, ALL_FIELDS_VISIBLE);
        verify(personService, never()).indexPerson(any());
    }

    @Test
    void shouldReturnNullWhenPersonIsNotCreated() {
        // given
        var dto = new ImportPersonDTO();
        when(personService.importPersonWithBasicInfo(dto, false)).thenReturn(null);

        // when
        var id = creator.create(dto, INDEXING_RUN);

        // then
        assertNull(id);
        verify(personFieldVisibilityService, never()).savePublicFieldConfiguration(anyInt(), any());
        verify(personService, never()).indexPerson(any());
    }
}
