package rs.teslaris.sdg.unit;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import rs.teslaris.core.model.commontypes.SdgClassificationTarget;
import rs.teslaris.core.model.document.Thesis;
import rs.teslaris.core.model.person.Person;
import rs.teslaris.core.sdg.SdgClassifiableSource;
import rs.teslaris.core.sdg.SdgDocumentContributionsChangedEvent;
import rs.teslaris.core.sdg.SdgSaveResult;
import rs.teslaris.core.sdg.SdgTextChangedEvent;
import rs.teslaris.sdg.client.SdgClassifierUnavailableException;
import rs.teslaris.sdg.configuration.SdgClassifierSettings;
import rs.teslaris.sdg.guard.SdgClassificationGuard;
import rs.teslaris.sdg.service.SdgAutoUpdateListener;
import rs.teslaris.sdg.service.SdgBatchClassifier;
import rs.teslaris.sdg.source.PersonContributionSdgSource;
import rs.teslaris.sdg.source.SdgClassifiableSourceRegistry;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
public class SdgAutoUpdateListenerTest {

    @Mock
    private SdgClassifierSettings settings;

    @Mock
    private SdgClassificationGuard guard;

    @Mock
    private SdgClassifiableSourceRegistry sourceRegistry;

    @Mock
    private SdgBatchClassifier batchClassifier;

    @Mock
    private PersonContributionSdgSource personContributionSource;

    @InjectMocks
    private SdgAutoUpdateListener listener;

    private SdgClassifiableSource persons;

    private SdgTextChangedEvent event;


    @BeforeEach
    public void setUp() {
        persons = mock(SdgClassifiableSource.class);
        when(persons.target()).thenReturn(SdgClassificationTarget.PERSON);
        when(sourceRegistry.find(SdgClassificationTarget.PERSON)).thenReturn(Optional.of(persons));
        when(settings.isConfigured()).thenReturn(true);
        when(settings.effectiveBatchSize()).thenReturn(2);
        when(guard.isBackfillActive()).thenReturn(false);
        when(batchClassifier.classify(any(), any())).thenReturn(SdgSaveResult.empty());

        var person = new Person();
        person.setId(42);
        event = new SdgTextChangedEvent(SdgClassificationTarget.PERSON, person);
    }

    @Test
    public void shouldReclassifyEditedEntity() {
        listener.handleTextChanged(event);

        verify(batchClassifier).classify(persons, List.of(42));
        verify(persons, never()).markMissing(any());
    }

    @Test
    public void shouldMarkMissingWhileBackfillIsActive() {
        when(guard.isBackfillActive()).thenReturn(true);

        listener.handleTextChanged(event);

        verify(persons).markMissing(List.of(42));
        verify(batchClassifier, never()).classify(any(), any());
    }

    @Test
    public void shouldMarkMissingWhenNotConfigured() {
        when(settings.isConfigured()).thenReturn(false);

        listener.handleTextChanged(event);

        verify(persons).markMissing(List.of(42));
    }

    @Test
    public void shouldMarkMissingWhenClassificationFails() {
        when(batchClassifier.classify(any(), any()))
            .thenThrow(new SdgClassifierUnavailableException("down"));

        listener.handleTextChanged(event);

        verify(persons).markMissing(List.of(42));
    }

    @Test
    public void shouldIgnoreUnsavedEntity() {
        listener.handleTextChanged(
            new SdgTextChangedEvent(SdgClassificationTarget.PERSON, new Person()));

        verify(batchClassifier, never()).classify(any(), any());
        verify(persons, never()).markMissing(any());
    }

    @Test
    public void shouldClassifyMissingContributionsOfSavedDocumentInBatches() {
        var thesis = new Thesis();
        thesis.setId(14);
        when(personContributionSource.findDocumentContributionIdsWithoutGoals(14))
            .thenReturn(List.of(28, 29, 30));

        listener.handleDocumentContributionsChanged(
            new SdgDocumentContributionsChangedEvent(thesis));

        verify(batchClassifier).classify(personContributionSource, List.of(28, 29));
        verify(batchClassifier).classify(personContributionSource, List.of(30));
    }

    @Test
    public void shouldLeaveContributionsMissingWhileBackfillIsActive() {
        when(guard.isBackfillActive()).thenReturn(true);
        var thesis = new Thesis();
        thesis.setId(14);

        listener.handleDocumentContributionsChanged(
            new SdgDocumentContributionsChangedEvent(thesis));

        verify(personContributionSource, never()).findDocumentContributionIdsWithoutGoals(any());
        verify(batchClassifier, never()).classify(any(), any());
    }
}
