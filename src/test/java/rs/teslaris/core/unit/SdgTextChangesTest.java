package rs.teslaris.core.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import rs.teslaris.core.model.commontypes.SDGoal;
import rs.teslaris.core.model.commontypes.SdgClassificationTarget;
import rs.teslaris.core.model.commontypes.SdgGoalScore;
import rs.teslaris.core.model.person.Person;
import rs.teslaris.core.sdg.SdgAutoUpdateScope;
import rs.teslaris.core.sdg.SdgClassificationText;
import rs.teslaris.core.sdg.SdgTextChangedEvent;
import rs.teslaris.core.sdg.SdgTextChanges;
import rs.teslaris.core.util.migration.MigrationContext;

@ExtendWith(MockitoExtension.class)
public class SdgTextChangesTest {

    private static final SdgClassificationText BEFORE =
        new SdgClassificationText("Old title", null, null);

    private static final SdgClassificationText AFTER =
        new SdgClassificationText("New title", null, null);

    @Mock
    private ApplicationEventPublisher applicationEventPublisher;

    private static Person personWithGoals(Integer id) {
        var person = new Person();
        person.setId(id);
        person.setSdgs(new HashSet<>(Set.of(new SdgGoalScore(SDGoal.CLIMATE_ACTION, 0.8))));
        return person;
    }

    @Test
    public void shouldDoNothingWhenTextIsUnchanged() {
        var person = personWithGoals(1);

        SdgTextChanges.onSave(applicationEventPublisher, SdgClassificationTarget.PERSON, person,
            BEFORE, BEFORE);

        verify(applicationEventPublisher, never()).publishEvent(any());
        assertEquals(1, person.getSdgs().size());
    }

    @Test
    public void shouldDoNothingWhenTextIsNotUsable() {
        var person = personWithGoals(1);

        SdgTextChanges.onSave(applicationEventPublisher, SdgClassificationTarget.PERSON, person,
            BEFORE, null);

        verify(applicationEventPublisher, never()).publishEvent(any());
    }

    @Test
    public void shouldPublishEventWhenUserChangesText() {
        var person = personWithGoals(1);

        SdgTextChanges.onSave(applicationEventPublisher, SdgClassificationTarget.PERSON, person,
            BEFORE, AFTER);

        var captor = ArgumentCaptor.forClass(SdgTextChangedEvent.class);
        verify(applicationEventPublisher).publishEvent(captor.capture());
        assertEquals(SdgClassificationTarget.PERSON, captor.getValue().target());
        assertEquals(person, captor.getValue().entity());
    }

    @Test
    public void shouldOnlyClearGoalsInsideBulkWriteScope() {
        var person = personWithGoals(1);

        SdgAutoUpdateScope.run(() -> SdgTextChanges.onSave(applicationEventPublisher,
            SdgClassificationTarget.PERSON, person, BEFORE, AFTER));

        verify(applicationEventPublisher, never()).publishEvent(any());
        assertNull(person.getSdgs());
    }

    @Test
    public void shouldTreatMigrationAsBulkWrite() {
        var person = personWithGoals(1);

        MigrationContext.runDuring(() -> SdgTextChanges.onSave(applicationEventPublisher,
            SdgClassificationTarget.PERSON, person, BEFORE, AFTER));

        verify(applicationEventPublisher, never()).publishEvent(any());
        assertNull(person.getSdgs());
    }

    @Test
    public void shouldCloseNestedScopesInOrder() {
        SdgAutoUpdateScope.run(() -> {
            SdgAutoUpdateScope.run(() -> assertEquals(true, SdgAutoUpdateScope.isActive()));
            assertEquals(true, SdgAutoUpdateScope.isActive());
        });

        assertEquals(false, SdgAutoUpdateScope.isActive());
    }
}
