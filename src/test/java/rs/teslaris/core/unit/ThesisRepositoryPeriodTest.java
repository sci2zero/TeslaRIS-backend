package rs.teslaris.core.unit;

import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.withSettings;

import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Pageable;
import rs.teslaris.core.model.document.ThesisType;
import rs.teslaris.core.repository.document.ThesisRepository;

public class ThesisRepositoryPeriodTest {

    private final ThesisRepository repository =
        mock(ThesisRepository.class, withSettings().defaultAnswer(CALLS_REAL_METHODS));

    private final List<ThesisType> types = List.of(ThesisType.PHD);

    private final List<Integer> institutionIds = List.of(1);


    @Test
    void shouldSplitPeriodBoundsIntoComponentsForCounts() {
        var start = LocalDate.of(2024, 2, 1);
        var end = LocalDate.of(2024, 3, 31);

        repository.countDefendedThesesInPeriod(start, end, types, institutionIds);
        repository.countAcceptedThesesInPeriod(start, end, types, institutionIds);
        repository.countPubliclyAvailableDefendedThesesThesesInPeriod(start, end, types,
            institutionIds);
        repository.countClosedAccessDefendedThesesThesesInPeriod(start, end, types,
            institutionIds);

        verify(repository).countDefendedThesesInPeriod(2024, 2, 1, 2024, 3, 31, types,
            institutionIds);
        verify(repository).countAcceptedThesesInPeriod(2024, 2, 1, 2024, 3, 31, types,
            institutionIds);
        verify(repository).countPubliclyAvailableDefendedThesesThesesInPeriod(2024, 2, 1, 2024,
            3, 31, types, institutionIds);
        verify(repository).countClosedAccessDefendedThesesThesesInPeriod(2024, 2, 1, 2024, 3,
            31, types, institutionIds);
    }

    @Test
    void shouldSplitPeriodBoundsIntoComponentsForBackup() {
        var start = LocalDate.of(2023, 12, 15);
        var end = LocalDate.of(2024, 1, 10);
        var pageable = Pageable.ofSize(10);

        repository.findThesesForBackup(start, end, types, institutionIds, true, null, pageable);

        verify(repository).findThesesForBackup(start, end, 2023, 12, 15, 2024, 1, 10, types,
            institutionIds, true, null, pageable);
    }
}
