package rs.teslaris.researchinfrastructure.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import rs.teslaris.core.model.commontypes.LanguageTag;
import rs.teslaris.core.model.commontypes.MultiLingualContent;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructure;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructureKind;
import rs.teslaris.researchinfrastructure.repository.ResearchInfrastructureRepository;
import rs.teslaris.researchinfrastructure.service.impl.ResearchInfrastructureLookupServiceImpl;

@ExtendWith(MockitoExtension.class)
public class ResearchInfrastructureLookupServiceTest {

    @Mock
    private ResearchInfrastructureRepository researchInfrastructureRepository;

    @InjectMocks
    private ResearchInfrastructureLookupServiceImpl researchInfrastructureLookupService;


    @Test
    public void shouldReturnTrueWhenResearchInfrastructureExists() {
        // given
        when(researchInfrastructureRepository.existsById(1)).thenReturn(true);

        // when
        var result = researchInfrastructureLookupService.exists(1);

        // then
        assertTrue(result);
    }

    @Test
    public void shouldReturnFalseWhenIdIsNull() {
        // given

        // when
        var result = researchInfrastructureLookupService.exists(null);

        // then
        assertFalse(result);
        verify(researchInfrastructureRepository, never()).existsById(any());
    }

    @Test
    public void shouldReturnSummariesWhenResearchInfrastructuresExist() {
        // given
        var languageTag = new LanguageTag();
        languageTag.setLanguageTag("EN");
        var researchInfrastructure = new ResearchInfrastructure();
        researchInfrastructure.setId(1);
        researchInfrastructure.setKind(ResearchInfrastructureKind.EQUIPMENT);
        researchInfrastructure.setName(
            Set.of(new MultiLingualContent(languageTag, "Microscope", 1)));
        when(researchInfrastructureRepository.findAllById(List.of(1)))
            .thenReturn(List.of(researchInfrastructure));

        // when
        var result = researchInfrastructureLookupService.findSummaries(List.of(1));

        // then
        assertEquals(1, result.size());
        assertEquals(1, result.getFirst().id());
        assertEquals("EQUIPMENT", result.getFirst().kind());
        assertEquals("Microscope", result.getFirst().name().getFirst().getContent());
    }

    @Test
    public void shouldNotQueryWhenNoIdsAreGiven() {
        // given

        // when
        var result = researchInfrastructureLookupService.findSummaries(List.of());

        // then
        assertTrue(result.isEmpty());
        verify(researchInfrastructureRepository, never()).findAllById(any());
    }
}
