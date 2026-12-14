package rs.teslaris.researchinfrastructure.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import jakarta.validation.ValidationException;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import rs.teslaris.core.dto.commontypes.FlexibleDateDTO;
import rs.teslaris.core.service.interfaces.commontypes.MultilingualContentService;
import rs.teslaris.core.util.exceptionhandling.exception.DateRangeException;
import rs.teslaris.core.util.exceptionhandling.exception.NotFoundException;
import rs.teslaris.researchinfrastructure.dto.ResearchInfrastructureOperationalPeriodDTO;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructure;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructureKind;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructureOperationalPeriod;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructureOperationalStatus;
import rs.teslaris.researchinfrastructure.repository.ResearchInfrastructureOperationalPeriodRepository;
import rs.teslaris.researchinfrastructure.service.impl.ResearchInfrastructureOperationalPeriodServiceImpl;
import rs.teslaris.researchinfrastructure.service.interfaces.ResearchInfrastructureService;

@ExtendWith(MockitoExtension.class)
public class ResearchInfrastructureOperationalPeriodServiceTest {

    @Mock
    private ResearchInfrastructureOperationalPeriodRepository
        researchInfrastructureOperationalPeriodRepository;

    @Mock
    private ResearchInfrastructureService researchInfrastructureService;

    @Mock
    private MultilingualContentService multilingualContentService;

    @InjectMocks
    private ResearchInfrastructureOperationalPeriodServiceImpl
        researchInfrastructureOperationalPeriodService;

    private static ResearchInfrastructure researchInfrastructure(Integer id,
                                                                 ResearchInfrastructureKind kind) {
        var researchInfrastructure = new ResearchInfrastructure();
        researchInfrastructure.setId(id);
        researchInfrastructure.setKind(kind);
        return researchInfrastructure;
    }

    private static ResearchInfrastructureOperationalPeriodDTO dto(
        ResearchInfrastructureOperationalStatus status, FlexibleDateDTO dateFrom,
        FlexibleDateDTO dateTo) {
        var dto = new ResearchInfrastructureOperationalPeriodDTO();
        dto.setStatus(status);
        dto.setDateFrom(dateFrom);
        dto.setDateTo(dateTo);
        return dto;
    }

    private static ResearchInfrastructureOperationalPeriod period(Integer id,
                                                                  ResearchInfrastructure owner) {
        var period = new ResearchInfrastructureOperationalPeriod();
        period.setId(id);
        period.setResearchInfrastructure(owner);
        period.setStatus(ResearchInfrastructureOperationalStatus.OPERATIONAL);
        return period;
    }

    @Test
    void shouldAddPeriodWithStatusAllowedForKind() {
        when(researchInfrastructureService.findOne(1))
            .thenReturn(researchInfrastructure(1, ResearchInfrastructureKind.SERVICE));
        when(researchInfrastructureOperationalPeriodRepository.save(any()))
            .thenAnswer(invocation -> invocation.getArgument(0));

        var added = researchInfrastructureOperationalPeriodService.addOperationalPeriod(1,
            dto(ResearchInfrastructureOperationalStatus.AVAILABLE,
                new FlexibleDateDTO(2024, null, null, null), null));

        assertEquals(ResearchInfrastructureOperationalStatus.AVAILABLE, added.getStatus());
        assertEquals(2024, added.getDateFrom().year());
    }

    @Test
    void shouldRejectStatusNotAllowedForKind() {
        when(researchInfrastructureService.findOne(1))
            .thenReturn(researchInfrastructure(1, ResearchInfrastructureKind.SERVICE));

        assertThrows(ValidationException.class, () -> researchInfrastructureOperationalPeriodService
            .addOperationalPeriod(1,
                dto(ResearchInfrastructureOperationalStatus.UNDER_MAINTENANCE, null, null)));
        verify(researchInfrastructureOperationalPeriodRepository, never()).save(any());
    }

    @Test
    void shouldRejectEndBeforeStart() {
        when(researchInfrastructureService.findOne(1))
            .thenReturn(researchInfrastructure(1, ResearchInfrastructureKind.EQUIPMENT));

        assertThrows(DateRangeException.class, () -> researchInfrastructureOperationalPeriodService
            .addOperationalPeriod(1, dto(ResearchInfrastructureOperationalStatus.OPERATIONAL,
                new FlexibleDateDTO(2024, 5, null, null),
                new FlexibleDateDTO(2024, 3, null, null))));
    }

    @Test
    void shouldRejectChangingPeriodOfAnotherResearchInfrastructure() {
        var other = researchInfrastructure(2, ResearchInfrastructureKind.EQUIPMENT);
        when(researchInfrastructureOperationalPeriodRepository.findById(5))
            .thenReturn(Optional.of(period(5, other)));

        assertThrows(NotFoundException.class,
            () -> researchInfrastructureOperationalPeriodService.deleteOperationalPeriod(1, 5));
        verify(researchInfrastructureOperationalPeriodRepository, never()).save(any());
    }
}
