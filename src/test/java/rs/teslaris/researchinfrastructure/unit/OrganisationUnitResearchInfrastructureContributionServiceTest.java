package rs.teslaris.researchinfrastructure.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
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
import rs.teslaris.core.model.commontypes.ApproveStatus;
import rs.teslaris.core.model.commontypes.LanguageTag;
import rs.teslaris.core.model.commontypes.MultiLingualContent;
import rs.teslaris.core.model.document.DocumentFile;
import rs.teslaris.core.model.institution.OrganisationUnit;
import rs.teslaris.core.model.person.Person;
import rs.teslaris.core.service.interfaces.commontypes.MultilingualContentService;
import rs.teslaris.core.service.interfaces.document.DocumentFileService;
import rs.teslaris.core.service.interfaces.institution.OrganisationUnitService;
import rs.teslaris.core.service.interfaces.person.PersonService;
import rs.teslaris.core.util.exceptionhandling.exception.DateRangeException;
import rs.teslaris.core.util.exceptionhandling.exception.NotFoundException;
import rs.teslaris.researchinfrastructure.dto.OrganisationUnitResearchInfrastructureContributionDTO;
import rs.teslaris.researchinfrastructure.model.OrganisationUnitResearchInfrastructureContribution;
import rs.teslaris.researchinfrastructure.model.OrganisationUnitResearchInfrastructureContributionType;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructure;
import rs.teslaris.researchinfrastructure.repository.OrganisationUnitResearchInfrastructureContributionRepository;
import rs.teslaris.researchinfrastructure.service.impl.OrganisationUnitResearchInfrastructureContributionServiceImpl;
import rs.teslaris.researchinfrastructure.service.interfaces.ResearchInfrastructureService;

@ExtendWith(MockitoExtension.class)
public class OrganisationUnitResearchInfrastructureContributionServiceTest {

    @Mock
    private OrganisationUnitResearchInfrastructureContributionRepository
        organisationUnitResearchInfrastructureContributionRepository;

    @Mock
    private ResearchInfrastructureService researchInfrastructureService;

    @Mock
    private OrganisationUnitService organisationUnitService;

    @Mock
    private PersonService personService;

    @Mock
    private MultilingualContentService multilingualContentService;

    @Mock
    private DocumentFileService documentFileService;

    @InjectMocks
    private OrganisationUnitResearchInfrastructureContributionServiceImpl contributionService;

    private static ResearchInfrastructure researchInfrastructure(Integer id) {
        var researchInfrastructure = new ResearchInfrastructure();
        researchInfrastructure.setId(id);
        return researchInfrastructure;
    }

    private static OrganisationUnit organisationUnit(Integer id) {
        var organisationUnit = new OrganisationUnit();
        organisationUnit.setId(id);
        return organisationUnit;
    }

    // Contribution 10 of organisation unit 1 as OWNER on research infrastructure 1, with proof 5.
    private static OrganisationUnitResearchInfrastructureContribution contribution() {
        var contribution = new OrganisationUnitResearchInfrastructureContribution();
        contribution.setId(10);
        contribution.setOrganisationUnit(organisationUnit(1));
        contribution.setOrderNumber(1);
        contribution.setContributionType(
            OrganisationUnitResearchInfrastructureContributionType.OWNER);
        contribution.setResearchInfrastructure(researchInfrastructure(1));

        var proof = new DocumentFile();
        proof.setId(5);
        proof.setServerFilename("file-5");
        contribution.getProofs().add(proof);
        return contribution;
    }

    private static OrganisationUnitResearchInfrastructureContributionDTO dto(
        Integer organisationUnitId) {
        var dto = new OrganisationUnitResearchInfrastructureContributionDTO();
        dto.setOrganisationUnitId(organisationUnitId);
        dto.setOrderNumber(1);
        dto.setContributionType(OrganisationUnitResearchInfrastructureContributionType.HOST);
        return dto;
    }

    @Test
    void shouldReadContributionsOfResearchInfrastructure() {
        // given
        when(organisationUnitResearchInfrastructureContributionRepository
            .findAllByResearchInfrastructureIdOrderByOrderNumberAsc(1))
            .thenReturn(List.of(contribution()));

        // when
        var contributions = contributionService.readContributions(1);

        // then
        assertEquals(1, contributions.size());
        assertEquals(1, contributions.getFirst().getOrganisationUnitId());
        assertEquals(OrganisationUnitResearchInfrastructureContributionType.OWNER,
            contributions.getFirst().getContributionType());
    }

    @Test
    void shouldAddApprovedContributionAndReindexResearchInfrastructure() {
        // given
        var dto = dto(1);
        dto.setContactPersonId(5);
        dto.setDateFrom(new FlexibleDateDTO(2016, 1, 1, null));
        var contactPerson = new Person();
        contactPerson.setId(5);
        when(researchInfrastructureService.findOne(1)).thenReturn(researchInfrastructure(1));
        when(organisationUnitService.findOne(1)).thenReturn(organisationUnit(1));
        when(personService.findOne(5)).thenReturn(contactPerson);
        when(organisationUnitResearchInfrastructureContributionRepository.save(any()))
            .thenAnswer(invocation -> invocation.getArgument(0));

        // when
        var added = contributionService.addContribution(1, dto);

        // then
        assertEquals(1, added.getOrganisationUnitId());
        assertEquals(5, added.getContactPersonId());
        assertEquals(OrganisationUnitResearchInfrastructureContributionType.HOST,
            added.getContributionType());
        assertEquals(new FlexibleDateDTO(2016, 1, 1, null), added.getDateFrom());
        var captor =
            ArgumentCaptor.forClass(OrganisationUnitResearchInfrastructureContribution.class);
        verify(organisationUnitResearchInfrastructureContributionRepository)
            .save(captor.capture());
        assertEquals(ApproveStatus.APPROVED, captor.getValue().getApproveStatus());
        assertEquals(1, captor.getValue().getResearchInfrastructure().getId());
        assertEquals(Set.of(captor.getValue()),
            captor.getValue().getResearchInfrastructure().getOrganisations());
        verify(researchInfrastructureService).refreshResearchInfrastructureIndex(1);
    }

    @Test
    void shouldAddExternalOrganisationByName() {
        // given
        var dto = dto(null);
        dto.setDisplayOrganisationUnit(
            List.of(new MultilingualContentDTO(1, "EN", "External Lab", 1)));
        var language = new LanguageTag();
        language.setLanguageTag("EN");
        var name = new MultiLingualContent();
        name.setLanguage(language);
        name.setContent("External Lab");
        name.setPriority(1);
        when(researchInfrastructureService.findOne(1)).thenReturn(researchInfrastructure(1));
        when(multilingualContentService.getMultilingualContent(dto.getDisplayOrganisationUnit()))
            .thenReturn(Set.of(name));
        when(organisationUnitResearchInfrastructureContributionRepository.save(any()))
            .thenAnswer(invocation -> invocation.getArgument(0));

        // when
        var added = contributionService.addContribution(1, dto);

        // then
        assertNull(added.getOrganisationUnitId());
        assertEquals("External Lab", added.getDisplayOrganisationUnit().getFirst().getContent());
        verify(organisationUnitService, never()).findOne(anyInt());
    }

    @Test
    void shouldRejectContributionWithoutOrganisationOrName() {
        // given
        when(researchInfrastructureService.findOne(1)).thenReturn(researchInfrastructure(1));

        // when / then
        assertThrows(ValidationException.class,
            () -> contributionService.addContribution(1, dto(null)));
        verify(organisationUnitResearchInfrastructureContributionRepository, never()).save(any());
    }

    @Test
    void shouldRejectContributionEndingBeforeItStarts() {
        // given
        var dto = dto(1);
        dto.setDateFrom(new FlexibleDateDTO(2020, 1, 1, null));
        dto.setDateTo(new FlexibleDateDTO(2019, 1, 1, null));
        when(researchInfrastructureService.findOne(1)).thenReturn(researchInfrastructure(1));

        // when / then
        assertThrows(DateRangeException.class,
            () -> contributionService.addContribution(1, dto));
        verify(organisationUnitResearchInfrastructureContributionRepository, never()).save(any());
    }

    @Test
    void shouldUpdateContributionAndReindexResearchInfrastructure() {
        // given
        var contribution = contribution();
        when(organisationUnitResearchInfrastructureContributionRepository.findById(10))
            .thenReturn(Optional.of(contribution));
        when(organisationUnitService.findOne(2)).thenReturn(organisationUnit(2));

        // when
        contributionService.updateContribution(1, 10, dto(2));

        // then
        assertEquals(2, contribution.getOrganisationUnit().getId());
        assertEquals(OrganisationUnitResearchInfrastructureContributionType.HOST,
            contribution.getContributionType());
        verify(organisationUnitResearchInfrastructureContributionRepository).save(contribution);
        verify(researchInfrastructureService).refreshResearchInfrastructureIndex(1);
    }

    @Test
    void shouldDeleteContributionAndReindexResearchInfrastructure() {
        // given
        var contribution = contribution();
        when(organisationUnitResearchInfrastructureContributionRepository.findById(10))
            .thenReturn(Optional.of(contribution));

        // when
        contributionService.deleteContribution(1, 10);

        // then
        assertTrue(contribution.getDeleted());
        verify(researchInfrastructureService).refreshResearchInfrastructureIndex(1);
    }

    @Test
    void shouldRejectChangingContributionOfAnotherResearchInfrastructure() {
        // given
        when(organisationUnitResearchInfrastructureContributionRepository.findById(10))
            .thenReturn(Optional.of(contribution()));

        // when / then
        assertThrows(NotFoundException.class,
            () -> contributionService.updateContribution(2, 10, dto(1)));
        assertThrows(NotFoundException.class,
            () -> contributionService.deleteContribution(2, 10));
        verify(organisationUnitResearchInfrastructureContributionRepository, never()).save(any());
        verify(researchInfrastructureService, never()).refreshResearchInfrastructureIndex(any());
    }

    @Test
    void shouldAddProofToContribution() {
        // given
        var contribution = contribution();
        var proof = new DocumentFileDTO();
        var documentFile = new DocumentFile();
        documentFile.setId(6);
        when(organisationUnitResearchInfrastructureContributionRepository.findById(10))
            .thenReturn(Optional.of(contribution));
        when(documentFileService.saveNewDocument(proof, false)).thenReturn(documentFile);

        // when
        var added = contributionService.addProof(1, 10, proof);

        // then
        assertEquals(6, added.getId());
        assertEquals(2, contribution.getProofs().size());
        verify(organisationUnitResearchInfrastructureContributionRepository).save(contribution);
    }

    @Test
    void shouldDeleteProofOfContribution() {
        // given
        var contribution = contribution();
        when(organisationUnitResearchInfrastructureContributionRepository.findById(10))
            .thenReturn(Optional.of(contribution));

        // when
        contributionService.deleteProof(1, 10, 5);

        // then
        assertTrue(contribution.getProofs().isEmpty());
        verify(documentFileService).deleteDocumentFile("file-5");
    }

    @Test
    void shouldRejectChangingProofOfAnotherContribution() {
        // given
        when(organisationUnitResearchInfrastructureContributionRepository.findById(10))
            .thenReturn(Optional.of(contribution()));
        var proof = new DocumentFileDTO();
        proof.setId(6);

        // when / then
        assertThrows(NotFoundException.class,
            () -> contributionService.updateProof(1, 10, proof));
        assertThrows(NotFoundException.class,
            () -> contributionService.deleteProof(2, 10, 5));
        verify(documentFileService, never()).editDocumentFile(any(), any());
        verify(documentFileService, never()).deleteDocumentFile(any());
    }
}
