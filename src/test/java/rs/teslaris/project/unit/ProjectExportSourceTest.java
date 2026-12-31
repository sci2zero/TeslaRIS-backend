package rs.teslaris.project.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Collection;
import java.util.Date;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import rs.teslaris.core.export.ProjectExportSource;
import rs.teslaris.project.export.ProjectExportSourceImpl;
import rs.teslaris.project.model.funding.Funding;
import rs.teslaris.project.model.project.Project;
import rs.teslaris.project.model.project.ProjectDocumentType;
import rs.teslaris.project.repository.funding.FundingRepository;
import rs.teslaris.project.repository.identifier.FundingIdentifierRepository;
import rs.teslaris.project.repository.identifier.ProjectIdentifierRepository;
import rs.teslaris.project.repository.project.ProjectDocumentRepository;
import rs.teslaris.project.repository.project.ProjectRepository;
import rs.teslaris.project.util.ProjectScopeCalculator;

@SpringBootTest
public class ProjectExportSourceTest {

    @Mock
    private ProjectDocumentRepository projectDocumentRepository;

    @Mock
    private ProjectRepository projectRepository;

    @Mock
    private FundingRepository fundingRepository;

    @Mock
    private ProjectIdentifierRepository projectIdentifierRepository;

    @Mock
    private FundingIdentifierRepository fundingIdentifierRepository;

    @Mock
    private ProjectScopeCalculator projectScopeCalculator;

    @InjectMocks
    private ProjectExportSourceImpl projectExportSource;

    private static Project project(Boolean publicationCandidate) {
        var project = new Project();
        project.setId(4);
        project.setPublicationCandidate(publicationCandidate);
        return project;
    }

    private static Funding funding(Boolean publicationCandidate, Project project) {
        var funding = new Funding();
        funding.setId(9);
        funding.setPublicationCandidate(publicationCandidate);
        funding.setProject(project);
        return funding;
    }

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

    private ProjectExportSource.FundingRecord exportFunding(Funding funding) {
        when(fundingRepository.findAllModified(any(), anyBoolean(), any(), any())).thenReturn(
            new PageImpl<>(List.of(funding)));
        when(projectRepository.existsById(4)).thenReturn(true);

        return projectExportSource.findAllModifiedFundings(PageRequest.of(0, 10), true,
            new Date(), List.of()).getContent().getFirst();
    }

    @ParameterizedTest
    @CsvSource(value = {"true, false", "null, false", "false, true"}, nullValues = "null")
    public void shouldExportProjectThatIsNotCandidateAsDeleted(Boolean publicationCandidate,
                                                               boolean expectedDeleted) {
        // given
        when(projectRepository.findAllModified(any(), anyBoolean(), any(), any())).thenReturn(
            new PageImpl<>(List.of(project(publicationCandidate))));

        // when
        var result = projectExportSource.findAllModifiedProjects(PageRequest.of(0, 10), true,
            new Date(), List.of()).getContent().getFirst();

        // then
        assertEquals(expectedDeleted, result.deleted());
    }

    @ParameterizedTest
    @CsvSource(value = {"true, false", "null, false", "false, true"}, nullValues = "null")
    public void shouldExportFundingThatIsNotCandidateAsDeleted(Boolean publicationCandidate,
                                                               boolean expectedDeleted) {
        // when
        var result = exportFunding(funding(publicationCandidate, null));

        // then
        assertEquals(expectedDeleted, result.deleted());
    }

    @Test
    public void shouldExportFundingWithoutDataOfHiddenProject() {
        // given
        var project = project(false);
        project.setRaid("10.80368/b1adfb3a");
        when(projectScopeCalculator.organisationUnitIds(project)).thenReturn(List.of(5));

        // when
        var result = exportFunding(funding(true, project));

        // then
        assertFalse(result.deleted());
        assertTrue(result.project().deleted());
        assertNull(result.project().raid());
        assertEquals(Set.of(5), result.institutionIds());
    }
}
