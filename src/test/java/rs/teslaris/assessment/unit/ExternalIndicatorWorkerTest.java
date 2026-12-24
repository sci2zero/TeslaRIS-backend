package rs.teslaris.assessment.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.springframework.boot.test.context.SpringBootTest;
import rs.teslaris.assessment.model.indicator.EntityIndicatorSource;
import rs.teslaris.assessment.model.indicator.Indicator;
import rs.teslaris.assessment.model.indicator.PersonIndicator;
import rs.teslaris.assessment.repository.indicator.PersonIndicatorRepository;
import rs.teslaris.assessment.service.impl.indicator.worker.ExternalIndicatorWorker;
import rs.teslaris.core.indexmodel.PersonIndex;
import rs.teslaris.core.indexrepository.PersonIndexRepository;
import rs.teslaris.core.model.commontypes.FlexibleDate;
import rs.teslaris.core.model.person.Person;

@SpringBootTest
public class ExternalIndicatorWorkerTest {

    @Mock
    private PersonIndicatorRepository personIndicatorRepository;

    @Mock
    private PersonIndexRepository personIndexRepository;

    @InjectMocks
    private ExternalIndicatorWorker externalIndicatorWorker;


    @Test
    void shouldStoreYearOnlyPeriodsForYearlyCitations() {
        var person = new Person();
        person.setId(1);
        var index = new PersonIndex();
        var currentYear = LocalDate.now().getYear();

        when(personIndexRepository.findByDatabaseId(1)).thenReturn(Optional.of(index));

        externalIndicatorWorker.persistPersonCitationIndicators(person,
            Map.of("2024", 10, String.valueOf(currentYear), 4), 0, List.of(), null,
            createIndicator("yearlyCitations"), null, null, EntityIndicatorSource.OPEN_ALEX);

        var saved = captureSavedIndicators();
        assertEquals(2, saved.size());

        var pastYear = findByStartYear(saved, 2024);
        assertEquals(new FlexibleDate(2024), pastYear.getDateFrom());
        assertEquals(new FlexibleDate(2024), pastYear.getDateTo());

        var thisYear = findByStartYear(saved, currentYear);
        assertEquals(new FlexibleDate(currentYear), thisYear.getDateFrom());
        assertEquals(FlexibleDate.now(), thisYear.getDateTo());

        assertEquals(10, index.getCitationsByYear().get(2024));
        assertEquals(4, index.getCitationsByYear().get(currentYear));
    }

    @Test
    void shouldUpdateLegacyFullDateRowForSameYear() {
        var person = new Person();
        person.setId(1);

        var legacyIndicator = new PersonIndicator();
        legacyIndicator.setDateFrom(new FlexibleDate(2024, 1, 1));
        legacyIndicator.setDateTo(new FlexibleDate(2024, 12, 31));

        when(personIndexRepository.findByDatabaseId(1)).thenReturn(Optional.of(new PersonIndex()));
        when(personIndicatorRepository.findIndicatorForCodeAndSourceAndFromDateAndPersonId(
            "yearlyCitations", EntityIndicatorSource.OPEN_ALEX, 2024, 1))
            .thenReturn(Optional.of(legacyIndicator));

        externalIndicatorWorker.persistPersonCitationIndicators(person, Map.of("2024", 10), 0,
            List.of(), null, createIndicator("yearlyCitations"), null, null,
            EntityIndicatorSource.OPEN_ALEX);

        var saved = captureSavedIndicators();
        assertEquals(1, saved.size());
        assertSame(legacyIndicator, saved.getFirst());
        assertEquals(new FlexibleDate(2024), legacyIndicator.getDateFrom());
        assertEquals(new FlexibleDate(2024), legacyIndicator.getDateTo());
        assertEquals(10d, legacyIndicator.getNumericValue());
    }

    @SuppressWarnings("unchecked")
    private List<PersonIndicator> captureSavedIndicators() {
        ArgumentCaptor<Collection<PersonIndicator>> captor =
            ArgumentCaptor.forClass(Collection.class);
        verify(personIndicatorRepository).saveAll(captor.capture());
        return new ArrayList<>(captor.getValue());
    }

    private PersonIndicator findByStartYear(List<PersonIndicator> indicators, int year) {
        return indicators.stream()
            .filter(indicator -> indicator.getDateFrom().getYear() == year)
            .findFirst()
            .orElseThrow();
    }

    private Indicator createIndicator(String code) {
        var indicator = new Indicator();
        indicator.setCode(code);
        return indicator;
    }
}
