package rs.teslaris.exporter.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;
import rs.teslaris.core.model.commontypes.FlexibleDate;
import rs.teslaris.exporter.model.common.ExportEvent;
import rs.teslaris.exporter.model.converter.ExportEventConverter;

public class ExportEventDatesTest {

    private static ExportEvent event(FlexibleDate dateFrom, FlexibleDate dateTo) {
        var event = new ExportEvent();
        event.setDatabaseId(5);
        event.setDateFrom(dateFrom);
        event.setDateTo(dateTo);
        return event;
    }

    @Test
    public void shouldExportOpenaireEventDatesAsStartAndEndOfPeriod() {
        // Given
        var event = event(new FlexibleDate(2024, 3), new FlexibleDate(2024));

        // When
        var result = ExportEventConverter.toOpenaireModel(event, false, List.of());

        // Then
        assertEquals("2024-03-01", result.getStartDate());
        assertEquals("2024-12-31", result.getEndDate());
    }

    @Test
    public void shouldLeaveOutOpenaireEventDatesWhenMissing() {
        // When
        var result = ExportEventConverter.toOpenaireModel(event(null, null), false, List.of());

        // Then
        assertNull(result.getStartDate());
        assertNull(result.getEndDate());
    }

    @Test
    public void shouldExportDublinCoreCoverageAsIsoInterval() {
        // Given
        var event = event(new FlexibleDate(2024, 3, 10), new FlexibleDate(2024, 3, 12));

        // When
        var result = ExportEventConverter.toDCModel(event, false, List.of());

        // Then
        assertEquals(List.of("2024-03-10/2024-03-12"), result.getCoverage());
    }

    @Test
    public void shouldKeepPartialDatesInDublinCoreCoverage() {
        // Given
        var event = event(new FlexibleDate(2024, 3), new FlexibleDate(2025));

        // When
        var result = ExportEventConverter.toDCModel(event, false, List.of());

        // Then
        assertEquals(List.of("2024-03/2025"), result.getCoverage());
    }

    @Test
    public void shouldUseSingleDateAsDublinCoreCoverage() {
        // When
        var onlyStart =
            ExportEventConverter.toDCModel(event(new FlexibleDate(2024), null), false, List.of());
        var onlyEnd =
            ExportEventConverter.toDCModel(event(null, new FlexibleDate(2024, 5)), false,
                List.of());

        // Then
        assertEquals(List.of("2024"), onlyStart.getCoverage());
        assertEquals(List.of("2024-05"), onlyEnd.getCoverage());
    }

    @Test
    public void shouldLeaveOutDublinCoreCoverageWithoutDates() {
        // When
        var result = ExportEventConverter.toDCModel(event(null, null), false, List.of());

        // Then
        assertTrue(result.getCoverage().isEmpty());
        assertFalse(result.getIdentifier().isEmpty());
    }
}
