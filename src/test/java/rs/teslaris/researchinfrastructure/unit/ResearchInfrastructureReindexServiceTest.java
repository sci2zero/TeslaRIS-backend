package rs.teslaris.researchinfrastructure.unit;

import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import rs.teslaris.core.applicationevent.ResearchInfrastructureReindexingEvent;
import rs.teslaris.core.indexmodel.EntityType;
import rs.teslaris.researchinfrastructure.service.impl.ResearchInfrastructureReindexServiceImpl;
import rs.teslaris.researchinfrastructure.service.interfaces.ResearchInfrastructureService;

@ExtendWith(MockitoExtension.class)
public class ResearchInfrastructureReindexServiceTest {

    @Mock
    private ResearchInfrastructureService researchInfrastructureService;

    @InjectMocks
    private ResearchInfrastructureReindexServiceImpl researchInfrastructureReindexService;


    @Test
    void shouldReindexWhenResearchInfrastructureIsRequested() {
        when(researchInfrastructureService.reindexResearchInfrastructures())
            .thenReturn(CompletableFuture.completedFuture(null));

        researchInfrastructureReindexService.handleResearchInfrastructureReindexingEvent(
            new ResearchInfrastructureReindexingEvent(
                List.of(EntityType.RESEARCH_INFRASTRUCTURE)));

        verify(researchInfrastructureService).reindexResearchInfrastructures();
    }

    @Test
    void shouldNotReindexWhenOnlyOtherIndexesAreRequested() {
        researchInfrastructureReindexService.handleResearchInfrastructureReindexingEvent(
            new ResearchInfrastructureReindexingEvent(List.of(EntityType.PROJECT)));

        verify(researchInfrastructureService, never()).reindexResearchInfrastructures();
    }
}
