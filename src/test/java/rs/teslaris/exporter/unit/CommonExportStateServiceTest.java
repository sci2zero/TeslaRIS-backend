package rs.teslaris.exporter.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.Date;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;
import rs.teslaris.core.indexmodel.DocumentPublicationIndex;
import rs.teslaris.core.indexrepository.DocumentPublicationIndexRepository;
import rs.teslaris.core.indexrepository.EventIndexRepository;
import rs.teslaris.core.indexrepository.OrganisationUnitIndexRepository;
import rs.teslaris.core.indexrepository.PersonIndexRepository;
import rs.teslaris.core.repository.commontypes.ResearchAreaRepository;
import rs.teslaris.core.revision.QualityScope;
import rs.teslaris.core.revision.QualityScopeResolver;
import rs.teslaris.core.service.interfaces.document.PublicationSeriesLookupService;
import rs.teslaris.exporter.model.common.CommonExportFailure;
import rs.teslaris.exporter.model.common.CommonExportState;
import rs.teslaris.exporter.model.common.CommonExportStatus;
import rs.teslaris.exporter.repository.CommonExportStateRepository;
import rs.teslaris.exporter.service.impl.CommonExportStateServiceImpl;

@ExtendWith(MockitoExtension.class)
public class CommonExportStateServiceTest {

    @Mock
    private CommonExportStateRepository commonExportStateRepository;

    @Mock
    private PersonIndexRepository personIndexRepository;

    @Mock
    private OrganisationUnitIndexRepository organisationUnitIndexRepository;

    @Mock
    private EventIndexRepository eventIndexRepository;

    @Mock
    private DocumentPublicationIndexRepository documentPublicationIndexRepository;

    @Mock
    private PublicationSeriesLookupService publicationSeriesLookupService;

    @Mock
    private ResearchAreaRepository researchAreaRepository;

    private final QualityScopeResolver projectResolver = mock(QualityScopeResolver.class);

    private CommonExportStateServiceImpl commonExportStateService;


    @BeforeEach
    public void setUp() {
        commonExportStateService = new CommonExportStateServiceImpl(commonExportStateRepository,
            personIndexRepository, organisationUnitIndexRepository, eventIndexRepository,
            documentPublicationIndexRepository, publicationSeriesLookupService,
            researchAreaRepository, List.of(projectResolver));
    }

    private void stateWithFailures(String entityType, int failureCount) {
        var state = new CommonExportState(entityType, new Date(), List.of());
        state.setFailures(IntStream.rangeClosed(1, failureCount)
            .mapToObj(id -> new CommonExportFailure(id, "Broken record", new Date()))
            .toList());
        when(commonExportStateRepository.findByEntityType(entityType))
            .thenReturn(Optional.of(state));
    }

    @Test
    public void shouldListEveryTypeAlsoWhenItNeverRan() {
        // Given
        var state = new CommonExportState("THESIS", new Date(), List.of());
        state.setStatus(CommonExportStatus.SUCCESSFUL);
        when(commonExportStateRepository.findAllWithoutFailures()).thenReturn(List.of(state));

        // When
        var result = commonExportStateService.getExportStates();

        // Then
        assertEquals(22, result.size());
        assertEquals(21, result.stream()
            .filter(dto -> dto.status() == CommonExportStatus.NEVER_RUN).count());
        assertTrue(result.stream().anyMatch(dto -> dto.entityType().equals("THESIS") &&
            dto.status() == CommonExportStatus.SUCCESSFUL));
    }

    @Test
    public void shouldReturnOnePageOfFailuresWithNames() {
        // Given
        stateWithFailures("THESIS", 12);
        var index = new DocumentPublicationIndex();
        index.setTitleSr("Naslov");
        index.setTitleOther("Title");
        when(documentPublicationIndexRepository.findDocumentPublicationIndexByDatabaseId(11))
            .thenReturn(Optional.of(index));
        when(documentPublicationIndexRepository.findDocumentPublicationIndexByDatabaseId(12))
            .thenThrow(new IllegalStateException("Index is down"));

        // When
        var result =
            commonExportStateService.getExportFailures("THESIS", PageRequest.of(1, 10));

        // Then
        assertEquals(12, result.getTotalElements());
        assertEquals(2, result.getContent().size());
        assertEquals("Naslov", result.getContent().getFirst().nameSr());
        assertEquals("Title", result.getContent().getFirst().nameOther());
        assertNull(result.getContent().getLast().nameSr());
        assertEquals("Broken record", result.getContent().getLast().reason());
    }

    @Test
    public void shouldReadProjectNamesFromTheProjectModule() {
        // Given
        stateWithFailures("PROJECT", 1);
        when(projectResolver.entityType()).thenReturn("PROJECT");
        when(projectResolver.resolve(1)).thenReturn(
            Optional.of(new QualityScope(List.of(), List.of(), "Projekat", "Project")));

        // When
        var result =
            commonExportStateService.getExportFailures("PROJECT", PageRequest.of(0, 10));

        // Then
        assertEquals("Projekat", result.getContent().getFirst().nameSr());
    }

    @Test
    public void shouldReturnNoFailuresForATypeThatNeverRan() {
        // Given
        when(commonExportStateRepository.findByEntityType("PERSON"))
            .thenReturn(Optional.empty());

        // When
        var result =
            commonExportStateService.getExportFailures("PERSON", PageRequest.of(0, 10));

        // Then
        assertEquals(0, result.getTotalElements());
    }
}
