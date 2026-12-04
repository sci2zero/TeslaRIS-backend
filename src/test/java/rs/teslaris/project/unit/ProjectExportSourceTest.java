package rs.teslaris.project.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Collection;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.springframework.boot.test.context.SpringBootTest;
import rs.teslaris.project.export.ProjectExportSourceImpl;
import rs.teslaris.project.model.project.ProjectDocumentType;
import rs.teslaris.project.repository.project.ProjectDocumentRepository;

@SpringBootTest
public class ProjectExportSourceTest {

    @Mock
    private ProjectDocumentRepository projectDocumentRepository;

    @InjectMocks
    private ProjectExportSourceImpl projectExportSource;

    @Test
    public void shouldReturnDistinctSortedFundingIdsOfDocument() {
        // given
        when(projectDocumentRepository.findFundingLinksForDocuments(eq(List.of(7)),
            anyCollection())).thenReturn(List.of(
            new Object[] {7, 30},
            new Object[] {7, 10},
            new Object[] {7, 30},
            new Object[] {7, null}
        ));

        // when
        var result = projectExportSource.findFundingIdsOfDocument(7);

        // then
        assertEquals(List.of(10, 30), result);
    }

    @Test
    public void shouldReturnNoFundingIdsWithoutADocument() {
        // when
        var result = projectExportSource.findFundingIdsOfDocument(null);

        // then
        assertTrue(result.isEmpty());
        verify(projectDocumentRepository, never()).findFundingLinksForDocuments(anyCollection(),
            anyCollection());
    }

    @Test
    public void shouldAskOnlyForRelationTypesThatCarryFunding() {
        // given
        when(projectDocumentRepository.findFundingLinksForDocuments(anyCollection(),
            anyCollection())).thenReturn(List.of());

        // when
        projectExportSource.findFundingIdsOfDocument(7);

        // then
        @SuppressWarnings("unchecked")
        ArgumentCaptor<Collection<ProjectDocumentType>> captor =
            ArgumentCaptor.forClass(Collection.class);
        verify(projectDocumentRepository).findFundingLinksForDocuments(eq(List.of(7)),
            captor.capture());

        var relationTypes = captor.getValue();
        assertTrue(relationTypes.contains(ProjectDocumentType.RESULT));
        assertTrue(relationTypes.contains(ProjectDocumentType.REPORT));
        assertFalse(relationTypes.contains(ProjectDocumentType.USED));
        assertFalse(relationTypes.contains(ProjectDocumentType.INTERNAL));
    }
}
