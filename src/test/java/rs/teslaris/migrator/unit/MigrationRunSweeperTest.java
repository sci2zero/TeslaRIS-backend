package rs.teslaris.migrator.unit;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataAccessResourceFailureException;
import rs.teslaris.migrator.model.MigrationRun;
import rs.teslaris.migrator.repository.MigrationRunRepository;
import rs.teslaris.migrator.service.impl.MigrationRunAnnouncer;
import rs.teslaris.migrator.service.impl.MigrationRunSweeper;

@ExtendWith(MockitoExtension.class)
public class MigrationRunSweeperTest {

    @Mock
    private MigrationRunRepository runRepository;

    @Mock
    private MigrationRunAnnouncer runAnnouncer;

    @InjectMocks
    private MigrationRunSweeper sweeper;

    @Test
    public void shouldAnnounceEveryInterruptedRun() {
        // given
        var first = MigrationRun.builder().id("run-1").build();
        var second = MigrationRun.builder().id("run-2").build();
        when(runRepository.failRunningRuns()).thenReturn(List.of(first, second));

        // when
        sweeper.failInterruptedRuns();

        // then
        verify(runAnnouncer).announce(first);
        verify(runAnnouncer).announce(second);
    }

    @Test
    public void shouldAnnounceNothingWhenMongoIsUnreachable() {
        // given
        when(runRepository.failRunningRuns())
            .thenThrow(new DataAccessResourceFailureException("down"));

        // when
        sweeper.failInterruptedRuns();

        // then
        verify(runAnnouncer, never()).announce(any());
    }
}
