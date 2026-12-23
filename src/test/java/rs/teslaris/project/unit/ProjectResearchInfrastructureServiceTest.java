package rs.teslaris.project.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import jakarta.validation.ValidationException;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import rs.teslaris.core.dto.commontypes.FlexibleDateDTO;
import rs.teslaris.core.dto.commontypes.MultilingualContentDTO;
import rs.teslaris.core.dto.document.DocumentFileDTO;
import rs.teslaris.core.dto.project.ProjectResearchInfrastructureDTO;
import rs.teslaris.core.dto.researchinfrastructure.ResearchInfrastructureSummaryDTO;
import rs.teslaris.core.model.commontypes.ApproveStatus;
import rs.teslaris.core.model.commontypes.FlexibleDate;
import rs.teslaris.core.model.commontypes.LanguageTag;
import rs.teslaris.core.model.commontypes.MultiLingualContent;
import rs.teslaris.core.model.document.DocumentFile;
import rs.teslaris.core.model.institution.OrganisationUnit;
import rs.teslaris.core.model.project.ProjectResearchInfrastructureType;
import rs.teslaris.core.service.interfaces.commontypes.MultilingualContentService;
import rs.teslaris.core.service.interfaces.document.DocumentFileService;
import rs.teslaris.core.service.interfaces.institution.OrganisationUnitService;
import rs.teslaris.core.service.interfaces.researchinfrastructure.ResearchInfrastructureLookupService;
import rs.teslaris.core.util.exceptionhandling.exception.DateRangeException;
import rs.teslaris.core.util.exceptionhandling.exception.NotFoundException;
import rs.teslaris.project.converter.project.ProjectResearchInfrastructureConverter;
import rs.teslaris.project.model.funding.Funding;
import rs.teslaris.project.model.funding.FundingPart;
import rs.teslaris.project.model.project.Project;
import rs.teslaris.project.model.project.ProjectDocument;
import rs.teslaris.project.model.project.ProjectResearchInfrastructure;
import rs.teslaris.project.repository.funding.FundingPartRepository;
import rs.teslaris.project.repository.project.ProjectResearchInfrastructureRepository;
import rs.teslaris.project.service.impl.project.ProjectResearchInfrastructureServiceImpl;
import rs.teslaris.project.service.interfaces.project.ProjectService;

@ExtendWith(MockitoExtension.class)
public class ProjectResearchInfrastructureServiceTest {

    @Mock
    private ProjectResearchInfrastructureRepository projectResearchInfrastructureRepository;

    @Mock
    private ProjectService projectService;

    @Mock
    private MultilingualContentService multilingualContentService;

    @Mock
    private DocumentFileService documentFileService;

    @Mock
    private OrganisationUnitService organisationUnitService;

    @Mock
    private FundingPartRepository fundingPartRepository;

    @Mock
    private ResearchInfrastructureLookupService researchInfrastructureLookupService;

    @InjectMocks
    private ProjectResearchInfrastructureServiceImpl linkService;

    private static MultiLingualContent content(String text) {
        var language = new LanguageTag();
        language.setLanguageTag("EN");

        var multilingualContent = new MultiLingualContent();
        multilingualContent.setLanguage(language);
        multilingualContent.setContent(text);
        multilingualContent.setPriority(1);
        return multilingualContent;
    }

    private static Project project(Integer id) {
        var project = new Project();
        project.setId(id);
        project.setName(Set.of(content("Microscopy project")));
        return project;
    }

    // Link 10 of project 3 as USED on research infrastructure 1.
    private static ProjectResearchInfrastructure link() {
        var link = new ProjectResearchInfrastructure();
        link.setId(10);
        link.setProject(project(3));
        link.setResearchInfrastructureId(1);
        link.setRelationType(ProjectResearchInfrastructureType.USED);
        link.setApproveStatus(ApproveStatus.APPROVED);

        var proof = new DocumentFile();
        proof.setId(5);
        proof.setServerFilename("file-5");
        link.getProofs().add(proof);
        return link;
    }

    // Funding part 8 of a funding of the given project, not allocated to anything.
    private static FundingPart fundingPart(Integer projectId) {
        var funding = new Funding();
        funding.setProject(project(projectId));

        var fundingPart = new FundingPart();
        fundingPart.setId(8);
        fundingPart.setFunding(funding);
        return fundingPart;
    }

    private static ProjectResearchInfrastructureDTO dto(Integer projectId) {
        var dto = new ProjectResearchInfrastructureDTO();
        dto.setProjectId(projectId);
        dto.setRelationType(ProjectResearchInfrastructureType.ACQUIRED_THROUGH_PROJECT);
        dto.setDateFrom(new FlexibleDateDTO(2016, 3, null, null));
        dto.setDateTo(new FlexibleDateDTO(2018, null, null, null));
        return dto;
    }

    @Test
    void shouldReadLinksOfResearchInfrastructure() {
        // given
        when(projectResearchInfrastructureRepository.findAllByResearchInfrastructureId(1))
            .thenReturn(List.of(link()));

        // when
        var links = linkService.readLinksForResearchInfrastructure(1);

        // then
        assertEquals(1, links.size());
        assertEquals(3, links.getFirst().getProjectId());
        assertEquals("Microscopy project", links.getFirst().getProjectName().getFirst()
            .getContent());
        assertEquals(ProjectResearchInfrastructureType.USED, links.getFirst().getRelationType());
    }

    @Test
    void shouldAddApprovedLinkWithOwnInterval() {
        // given
        when(projectService.findOne(3)).thenReturn(project(3));
        when(projectResearchInfrastructureRepository.save(any()))
            .thenAnswer(invocation -> invocation.getArgument(0));

        // when
        var added = linkService.addLink(1, dto(3));

        // then
        assertEquals(3, added.getProjectId());
        assertEquals(1, added.getResearchInfrastructureId());
        assertEquals(ProjectResearchInfrastructureType.ACQUIRED_THROUGH_PROJECT,
            added.getRelationType());
        assertEquals(2016, added.getDateFrom().year());
        assertEquals(3, added.getDateFrom().month());
        assertEquals(2018, added.getDateTo().year());
        var captor = ArgumentCaptor.forClass(ProjectResearchInfrastructure.class);
        verify(projectResearchInfrastructureRepository).save(captor.capture());
        assertEquals(ApproveStatus.APPROVED, captor.getValue().getApproveStatus());
    }

    @Test
    void shouldRejectLinkToMissingProject() {
        // given
        when(projectService.findOne(99)).thenThrow(new NotFoundException("Project not found."));

        // when / then
        assertThrows(NotFoundException.class, () -> linkService.addLink(1, dto(99)));
        verify(projectResearchInfrastructureRepository, never()).save(any());
    }

    @Test
    void shouldRejectLinkEndingBeforeItStarts() {
        // given
        var dto = dto(3);
        dto.setDateFrom(new FlexibleDateDTO(2020, null, null, null));
        dto.setDateTo(new FlexibleDateDTO(2019, null, null, null));

        // when / then
        assertThrows(DateRangeException.class, () -> linkService.addLink(1, dto));
        verify(projectResearchInfrastructureRepository, never()).save(any());
    }

    @Test
    void shouldUpdateLink() {
        // given
        var link = link();
        when(projectResearchInfrastructureRepository.findById(10)).thenReturn(Optional.of(link));
        when(projectService.findOne(4)).thenReturn(project(4));

        // when
        linkService.updateLink(1, 10, dto(4));

        // then
        assertEquals(4, link.getProject().getId());
        assertEquals(ProjectResearchInfrastructureType.ACQUIRED_THROUGH_PROJECT,
            link.getRelationType());
        verify(projectResearchInfrastructureRepository).save(link);
    }

    @Test
    void shouldAddLinkWithProvider() {
        // given
        var dto = dto(3);
        dto.setProvidedById(7);
        var provider = new OrganisationUnit();
        provider.setId(7);
        when(projectService.findOne(3)).thenReturn(project(3));
        when(organisationUnitService.findOne(7)).thenReturn(provider);
        when(projectResearchInfrastructureRepository.save(any()))
            .thenAnswer(invocation -> invocation.getArgument(0));

        // when
        var added = linkService.addLink(1, dto);

        // then
        assertEquals(7, added.getProvidedById());
    }

    @Test
    void shouldRemoveProviderWhenUpdatedWithoutOne() {
        // given
        var link = link();
        link.setProvidedBy(new OrganisationUnit());
        when(projectResearchInfrastructureRepository.findById(10)).thenReturn(Optional.of(link));
        when(projectService.findOne(3)).thenReturn(project(3));

        // when
        linkService.updateLink(1, 10, dto(3));

        // then
        assertNull(link.getProvidedBy());
        verify(organisationUnitService, never()).findOne(any());
    }

    @Test
    void shouldRejectLinkWithMissingProvider() {
        // given
        var dto = dto(3);
        dto.setProvidedById(99);
        when(projectService.findOne(3)).thenReturn(project(3));
        when(organisationUnitService.findOne(99))
            .thenThrow(new NotFoundException("Organisation unit not found."));

        // when / then
        assertThrows(NotFoundException.class, () -> linkService.addLink(1, dto));
        verify(projectResearchInfrastructureRepository, never()).save(any());
    }

    @Test
    void shouldLinkFundingPartOfLinkedProject() {
        // given
        var fundingPart = fundingPart(3);
        var dto = dto(3);
        dto.setFundingPartIds(List.of(8, 8));
        when(projectService.findOne(3)).thenReturn(project(3));
        when(fundingPartRepository.findById(8)).thenReturn(Optional.of(fundingPart));
        when(projectResearchInfrastructureRepository.save(any()))
            .thenAnswer(invocation -> invocation.getArgument(0));

        // when
        var added = linkService.addLink(1, dto);

        // then
        assertEquals(List.of(8), added.getFundingPartIds());
        assertEquals(1,
            fundingPart.getProjectResearchInfrastructure().getResearchInfrastructureId());
        verify(fundingPartRepository).save(fundingPart);
    }

    @Test
    void shouldRejectFundingPartOfAnotherProject() {
        // given
        var dto = dto(3);
        dto.setFundingPartIds(List.of(8));
        when(projectService.findOne(3)).thenReturn(project(3));
        when(fundingPartRepository.findById(8)).thenReturn(Optional.of(fundingPart(4)));
        when(projectResearchInfrastructureRepository.save(any()))
            .thenAnswer(invocation -> invocation.getArgument(0));

        // when / then
        var exception =
            assertThrows(ValidationException.class, () -> linkService.addLink(1, dto));
        assertEquals("fundingPartNotFromProjectMessage", exception.getMessage());
        verify(fundingPartRepository, never()).save(any());
    }

    @Test
    void shouldRejectFundingPartAllocatedToDocument() {
        // given
        var fundingPart = fundingPart(3);
        fundingPart.setProjectDocument(new ProjectDocument());
        var dto = dto(3);
        dto.setFundingPartIds(List.of(8));
        when(projectService.findOne(3)).thenReturn(project(3));
        when(fundingPartRepository.findById(8)).thenReturn(Optional.of(fundingPart));
        when(projectResearchInfrastructureRepository.save(any()))
            .thenAnswer(invocation -> invocation.getArgument(0));

        // when / then
        var exception =
            assertThrows(ValidationException.class, () -> linkService.addLink(1, dto));
        assertEquals("fundingPartAlreadyAllocatedMessage", exception.getMessage());
    }

    @Test
    void shouldRejectFundingPartAllocatedToAnotherLink() {
        // given
        var otherLink = link();
        otherLink.setId(11);
        var fundingPart = fundingPart(3);
        fundingPart.setProjectResearchInfrastructure(otherLink);
        var dto = dto(3);
        dto.setFundingPartIds(List.of(8));
        when(projectResearchInfrastructureRepository.findById(10)).thenReturn(Optional.of(link()));
        when(projectService.findOne(3)).thenReturn(project(3));
        when(fundingPartRepository.findById(8)).thenReturn(Optional.of(fundingPart));

        // when / then
        var exception =
            assertThrows(ValidationException.class, () -> linkService.updateLink(1, 10, dto));
        assertEquals("fundingPartAlreadyAllocatedMessage", exception.getMessage());
    }

    @Test
    void shouldKeepFundingPartAlreadyOnSameLink() {
        // given
        var link = link();
        var fundingPart = fundingPart(3);
        fundingPart.setProjectResearchInfrastructure(link);
        link.getFundingParts().add(fundingPart);
        var dto = dto(3);
        dto.setFundingPartIds(List.of(8));
        when(projectResearchInfrastructureRepository.findById(10)).thenReturn(Optional.of(link));
        when(projectService.findOne(3)).thenReturn(project(3));
        when(fundingPartRepository.findById(8)).thenReturn(Optional.of(fundingPart));

        // when
        linkService.updateLink(1, 10, dto);

        // then
        assertEquals(link, fundingPart.getProjectResearchInfrastructure());
        assertEquals(1, link.getFundingParts().size());
    }

    @Test
    void shouldUnlinkFundingPartRemovedFromLink() {
        // given
        var link = link();
        var fundingPart = fundingPart(3);
        fundingPart.setProjectResearchInfrastructure(link);
        link.getFundingParts().add(fundingPart);
        when(projectResearchInfrastructureRepository.findById(10)).thenReturn(Optional.of(link));
        when(projectService.findOne(3)).thenReturn(project(3));

        // when
        linkService.updateLink(1, 10, dto(3));

        // then
        assertNull(fundingPart.getProjectResearchInfrastructure());
        assertFalse(fundingPart.getDeleted());
        assertTrue(link.getFundingParts().isEmpty());
        verify(fundingPartRepository).save(fundingPart);
    }

    @Test
    void shouldRejectMissingFundingPart() {
        // given
        var dto = dto(3);
        dto.setFundingPartIds(List.of(99));
        when(projectService.findOne(3)).thenReturn(project(3));
        when(fundingPartRepository.findById(99)).thenReturn(Optional.empty());
        when(projectResearchInfrastructureRepository.save(any()))
            .thenAnswer(invocation -> invocation.getArgument(0));

        // when / then
        assertThrows(NotFoundException.class, () -> linkService.addLink(1, dto));
    }

    @Test
    void shouldUnlinkFundingPartsWhenLinkIsDeleted() {
        // given
        var link = link();
        var fundingPart = fundingPart(3);
        fundingPart.setProjectResearchInfrastructure(link);
        link.getFundingParts().add(fundingPart);
        when(projectResearchInfrastructureRepository.findById(10)).thenReturn(Optional.of(link));

        // when
        linkService.deleteLink(1, 10);

        // then
        assertNull(fundingPart.getProjectResearchInfrastructure());
        assertTrue(link.getDeleted());
    }

    @Test
    void shouldReadAvailableFundingPartsOfProject() {
        // given
        when(fundingPartRepository.findAvailableForProjectResearchInfrastructure(3, 10))
            .thenReturn(List.of(fundingPart(3)));

        // when
        var fundingParts = linkService.readAvailableFundingParts(3, 10);

        // then
        assertEquals(8, fundingParts.getFirst().getId());
    }

    @Test
    void shouldDeleteLink() {
        // given
        var link = link();
        when(projectResearchInfrastructureRepository.findById(10)).thenReturn(Optional.of(link));

        // when
        linkService.deleteLink(1, 10);

        // then
        assertTrue(link.getDeleted());
    }

    @Test
    void shouldRejectChangingLinkOfAnotherResearchInfrastructure() {
        // given
        when(projectResearchInfrastructureRepository.findById(10))
            .thenReturn(Optional.of(link()));

        // when / then
        assertThrows(NotFoundException.class, () -> linkService.updateLink(2, 10, dto(3)));
        assertThrows(NotFoundException.class, () -> linkService.deleteLink(2, 10));
        verify(projectResearchInfrastructureRepository, never()).save(any());
    }

    @Test
    void shouldConvertLinkWithoutIntervalOrDescriptionButWithProof() {
        // given
        var link = link();
        link.setDateFrom(new FlexibleDate());

        // when
        var dto = ProjectResearchInfrastructureConverter.toDTO(link);

        // then
        assertEquals(10, dto.getId());
        assertNull(dto.getDateTo());
        assertTrue(dto.getRelationDescription().isEmpty());
        assertEquals("file-5", dto.getProofs().getFirst().getServerFilename());
    }

    @Test
    void shouldConvertLinkWithProviderAndFundingParts() {
        // given
        var link = link();

        var provider = new OrganisationUnit();
        provider.setId(7);
        provider.setName(Set.of(content("Faculty of Sciences")));
        link.setProvidedBy(provider);

        var fundingPart = new FundingPart();
        fundingPart.setId(8);
        fundingPart.setProjectResearchInfrastructure(link);
        link.getFundingParts().add(fundingPart);

        // when
        var dto = ProjectResearchInfrastructureConverter.toDTO(link);

        // then
        assertEquals(7, dto.getProvidedById());
        assertEquals("Faculty of Sciences", dto.getProvidedByName().getFirst().getContent());
        assertEquals(List.of(8), dto.getFundingPartIds());
        assertEquals(10, dto.getFundingParts().getFirst().getProjectResearchInfrastructureId());
    }

    @Test
    void shouldConvertLinkWithoutProviderOrFundingParts() {
        // when
        var dto = ProjectResearchInfrastructureConverter.toDTO(link());

        // then
        assertNull(dto.getProvidedById());
        assertTrue(dto.getProvidedByName().isEmpty());
        assertTrue(dto.getFundingPartIds().isEmpty());
        assertTrue(dto.getFundingParts().isEmpty());
    }

    @Test
    void shouldAddProofToLink() {
        // given
        var link = link();
        var proof = new DocumentFileDTO();
        var documentFile = new DocumentFile();
        documentFile.setId(6);
        when(projectResearchInfrastructureRepository.findById(10)).thenReturn(Optional.of(link));
        when(documentFileService.saveNewDocument(proof, false)).thenReturn(documentFile);

        // when
        var added = linkService.addProof(1, 10, proof);

        // then
        assertEquals(6, added.getId());
        assertEquals(2, link.getProofs().size());
        verify(projectResearchInfrastructureRepository).save(link);
    }

    @Test
    void shouldDeleteProofOfLink() {
        // given
        var link = link();
        when(projectResearchInfrastructureRepository.findById(10)).thenReturn(Optional.of(link));

        // when
        linkService.deleteProof(1, 10, 5);

        // then
        assertTrue(link.getProofs().isEmpty());
        verify(documentFileService).deleteDocumentFile("file-5");
    }

    @Test
    void shouldRejectChangingProofOfAnotherLink() {
        // given
        when(projectResearchInfrastructureRepository.findById(10))
            .thenReturn(Optional.of(link()));
        var proof = new DocumentFileDTO();
        proof.setId(6);

        // when / then
        assertThrows(NotFoundException.class, () -> linkService.updateProof(1, 10, proof));
        assertThrows(NotFoundException.class, () -> linkService.deleteProof(2, 10, 5));
        verify(documentFileService, never()).editDocumentFile(any(), any());
        verify(documentFileService, never()).deleteDocumentFile(any());
    }

    @Test
    void shouldReadLinksOfProjectWithResearchInfrastructureSummary() {
        // given
        when(projectResearchInfrastructureRepository.findAllByProjectId(3))
            .thenReturn(List.of(link()));
        when(researchInfrastructureLookupService.findSummaries(List.of(1))).thenReturn(List.of(
            new ResearchInfrastructureSummaryDTO(1,
                List.of(new MultilingualContentDTO(1, "EN", "Microscope", 1)), "EQUIPMENT")));

        // when
        var links = linkService.readLinksForProject(3);

        // then
        assertEquals(1, links.size());
        assertEquals(1, links.getFirst().getResearchInfrastructureId());
        assertEquals("Microscope",
            links.getFirst().getResearchInfrastructureName().getFirst().getContent());
        assertEquals("EQUIPMENT", links.getFirst().getResearchInfrastructureKind());
    }

    @Test
    void shouldAddLinkFromProjectSideForProjectInPath() {
        // given
        var dto = dto(4);
        dto.setResearchInfrastructureId(1);
        when(researchInfrastructureLookupService.exists(1)).thenReturn(true);
        when(projectService.findOne(3)).thenReturn(project(3));
        when(projectResearchInfrastructureRepository.save(any()))
            .thenAnswer(invocation -> invocation.getArgument(0));

        // when
        var added = linkService.addLinkForProject(3, dto);

        // then
        assertEquals(3, added.getProjectId());
        assertEquals(1, added.getResearchInfrastructureId());
    }

    @Test
    void shouldRejectProjectSideLinkWithoutResearchInfrastructure() {
        // given
        var dto = dto(3);

        // when / then
        assertThrows(ValidationException.class, () -> linkService.addLinkForProject(3, dto));
        verify(projectResearchInfrastructureRepository, never()).save(any());
    }

    @Test
    void shouldRejectProjectSideLinkToMissingResearchInfrastructure() {
        // given
        var dto = dto(3);
        dto.setResearchInfrastructureId(99);
        when(researchInfrastructureLookupService.exists(99)).thenReturn(false);

        // when / then
        assertThrows(NotFoundException.class, () -> linkService.addLinkForProject(3, dto));
        verify(projectResearchInfrastructureRepository, never()).save(any());
    }

    @Test
    void shouldUpdateLinkFromProjectSideWithAnotherResearchInfrastructure() {
        // given
        var link = link();
        var dto = dto(3);
        dto.setResearchInfrastructureId(2);
        when(projectResearchInfrastructureRepository.findById(10)).thenReturn(Optional.of(link));
        when(researchInfrastructureLookupService.exists(2)).thenReturn(true);
        when(projectService.findOne(3)).thenReturn(project(3));

        // when
        linkService.updateLinkForProject(3, 10, dto);

        // then
        assertEquals(2, link.getResearchInfrastructureId());
        assertEquals(3, link.getProject().getId());
        assertEquals(ProjectResearchInfrastructureType.ACQUIRED_THROUGH_PROJECT,
            link.getRelationType());
        verify(projectResearchInfrastructureRepository).save(link);
    }

    @Test
    void shouldDeleteLinkFromProjectSideAndUnlinkFundingParts() {
        // given
        var link = link();
        var fundingPart = fundingPart(3);
        fundingPart.setProjectResearchInfrastructure(link);
        link.getFundingParts().add(fundingPart);
        when(projectResearchInfrastructureRepository.findById(10)).thenReturn(Optional.of(link));

        // when
        linkService.deleteLinkForProject(3, 10);

        // then
        assertNull(fundingPart.getProjectResearchInfrastructure());
        assertTrue(link.getDeleted());
    }

    @Test
    void shouldRejectChangingLinkOfAnotherProject() {
        // given
        var dto = dto(4);
        dto.setResearchInfrastructureId(1);
        when(projectResearchInfrastructureRepository.findById(10))
            .thenReturn(Optional.of(link()));

        // when / then
        assertThrows(NotFoundException.class,
            () -> linkService.updateLinkForProject(4, 10, dto));
        assertThrows(NotFoundException.class, () -> linkService.deleteLinkForProject(4, 10));
        verify(projectResearchInfrastructureRepository, never()).save(any());
    }
}
