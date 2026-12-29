package rs.teslaris.exporter.unit;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataAccessResourceFailureException;
import rs.teslaris.exporter.repository.CommonExportStateRepository;
import rs.teslaris.exporter.service.impl.CommonExportSweeper;

@ExtendWith(MockitoExtension.class)
public class CommonExportSweeperTest {

    @Mock
    private CommonExportStateRepository commonExportStateRepository;

    @InjectMocks
    private CommonExportSweeper commonExportSweeper;


    @Test
    public void shouldNotStopTheStartupWhenMongoIsUnreachable() {
        // Given
        when(commonExportStateRepository.failRunningExports(anyString()))
            .thenThrow(new DataAccessResourceFailureException("Mongo is down"));

        // When
        assertDoesNotThrow(() -> commonExportSweeper.failInterruptedExports());

        // Then
        verify(commonExportStateRepository).failRunningExports(anyString());
    }
}
