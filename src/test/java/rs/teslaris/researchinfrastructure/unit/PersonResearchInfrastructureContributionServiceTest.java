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
import org.springframework.context.ApplicationEventPublisher;
import rs.teslaris.core.applicationevent.PersonContributionsChangeEvent;
import rs.teslaris.core.dto.commontypes.FlexibleDateDTO;
import rs.teslaris.core.dto.document.DocumentFileDTO;
import rs.teslaris.core.dto.person.PersonNameDTO;
import rs.teslaris.core.model.commontypes.ApproveStatus;
import rs.teslaris.core.model.commontypes.FlexibleDate;
import rs.teslaris.core.model.document.AffiliationStatement;
import rs.teslaris.core.model.document.DocumentFile;
import rs.teslaris.core.model.institution.OrganisationUnit;
import rs.teslaris.core.model.person.Person;
import rs.teslaris.core.model.person.PersonName;
import rs.teslaris.core.model.person.PersonNameType;
import rs.teslaris.core.service.interfaces.commontypes.MultilingualContentService;
import rs.teslaris.core.service.interfaces.commontypes.ResearchAreaService;
import rs.teslaris.core.service.interfaces.document.DocumentFileService;
import rs.teslaris.core.service.interfaces.institution.OrganisationUnitService;
import rs.teslaris.core.service.interfaces.person.PersonService;
import rs.teslaris.core.util.exceptionhandling.exception.DateRangeException;
import rs.teslaris.core.util.exceptionhandling.exception.NotFoundException;
import rs.teslaris.researchinfrastructure.dto.PersonResearchInfrastructureContributionDTO;
import rs.teslaris.researchinfrastructure.model.PersonResearchInfrastructureContribution;
import rs.teslaris.researchinfrastructure.model.PersonResearchInfrastructureContributionType;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructure;
import rs.teslaris.researchinfrastructure.repository.PersonResearchInfrastructureContributionRepository;
import rs.teslaris.researchinfrastructure.service.impl.PersonResearchInfrastructureContributionServiceImpl;
import rs.teslaris.researchinfrastructure.service.interfaces.ResearchInfrastructureService;

@ExtendWith(MockitoExtension.class)
public class PersonResearchInfrastructureContributionServiceTest {

    @Mock
    private PersonResearchInfrastructureContributionRepository
        personResearchInfrastructureContributionRepository;

    @Mock
    private ResearchInfrastructureService researchInfrastructureService;

    @Mock
    private PersonService personService;

    @Mock
    private OrganisationUnitService organisationUnitService;

    @Mock
    private ResearchAreaService researchAreaService;

    @Mock
    private MultilingualContentService multilingualContentService;

    @Mock
    private DocumentFileService documentFileService;

    @Mock
    private ApplicationEventPublisher applicationEventPublisher;

    @InjectMocks
    private PersonResearchInfrastructureContributionServiceImpl contributionService;

    private static ResearchInfrastructure researchInfrastructure(Integer id) {
        var researchInfrastructure = new ResearchInfrastructure();
        researchInfrastructure.setId(id);
        return researchInfrastructure;
    }

    private static Person person(Integer id) {
        var person = new Person();
        person.setId(id);
        person.setName(
            new PersonName("Ivan", "", "Mrsulja", null, null, PersonNameType.CITATION_NAME));
        return person;
    }

    // Contribution 10 of person 5 as OPERATOR on research infrastructure 1, with proof 5.
    private static PersonResearchInfrastructureContribution contribution() {
        var affiliation = new AffiliationStatement();
        affiliation.setDisplayPersonName(
            new PersonName("Ivan", "", "Mrsulja", null, null, PersonNameType.CITATION_NAME));

        var contribution = new PersonResearchInfrastructureContribution();
        contribution.setId(10);
        contribution.setPerson(person(5));
        contribution.setOrderNumber(1);
        contribution.setAffiliationStatement(affiliation);
        contribution.setContributionType(PersonResearchInfrastructureContributionType.OPERATOR);
        contribution.setResearchInfrastructure(researchInfrastructure(1));

        var proof = new DocumentFile();
        proof.setId(5);
        proof.setServerFilename("file-5");
        contribution.getProofs().add(proof);
        return contribution;
    }

    private static PersonResearchInfrastructureContributionDTO dto(Integer personId) {
        var dto = new PersonResearchInfrastructureContributionDTO();
        dto.setPersonId(personId);
        dto.setOrderNumber(1);
        dto.setContributionType(PersonResearchInfrastructureContributionType.MAINTAINER);
        dto.setContributionDescription(List.of());
        dto.setDisplayAffiliationStatement(List.of());
        return dto;
    }

    private Set<Integer> publishedContributorIds() {
        var captor = ArgumentCaptor.forClass(PersonContributionsChangeEvent.class);
        verify(applicationEventPublisher).publishEvent(captor.capture());
        return captor.getValue().getPersonIds();
    }

    @Test
    void shouldReadContributionsOfResearchInfrastructure() {
        // given
        when(personResearchInfrastructureContributionRepository
            .findAllByResearchInfrastructureIdOrderByOrderNumberAsc(1))
            .thenReturn(List.of(contribution()));

        // when
        var contributions = contributionService.readContributions(1);

        // then
        assertEquals(1, contributions.size());
        assertEquals(5, contributions.getFirst().getPersonId());
        assertEquals(PersonResearchInfrastructureContributionType.OPERATOR,
            contributions.getFirst().getContributionType());
        assertEquals(5, contributions.getFirst().getProofs().getFirst().getId());
    }

    @Test
    void shouldReadContributionsOfPersonWithResearchInfrastructure() {
        // given
        when(personService.findOne(5)).thenReturn(person(5));
        when(personResearchInfrastructureContributionRepository.findAllForPerson(5))
            .thenReturn(List.of(contribution()));

        // when
        var contributions = contributionService.readContributionsForPerson(5);

        // then
        assertEquals(1, contributions.size());
        assertEquals(1, contributions.getFirst().getResearchInfrastructureId());
        assertEquals(PersonResearchInfrastructureContributionType.OPERATOR,
            contributions.getFirst().getContributionType());
    }

    @Test
    void shouldThrowNotFoundWhenReadingContributionsOfNonExistentPerson() {
        // given
        when(personService.findOne(99)).thenThrow(new NotFoundException("Person not found."));

        // when & then
        assertThrows(NotFoundException.class,
            () -> contributionService.readContributionsForPerson(99));
        verify(personResearchInfrastructureContributionRepository, never())
            .findAllForPerson(anyInt());
    }

    @Test
    void shouldAddApprovedContributionAndReindexResearchInfrastructure() {
        // given
        var institution = new OrganisationUnit();
        institution.setId(3);
        var dto = dto(5);
        dto.setInstitutionIds(List.of(3));
        dto.setDateFrom(new FlexibleDateDTO(2016, 1, 1, null));
        dto.setDateTo(new FlexibleDateDTO(2018, 12, 31, null));
        when(researchInfrastructureService.findOne(1)).thenReturn(researchInfrastructure(1));
        when(personService.findOne(5)).thenReturn(person(5));
        when(organisationUnitService.findOne(3)).thenReturn(institution);
        when(personResearchInfrastructureContributionRepository.save(any()))
            .thenAnswer(invocation -> invocation.getArgument(0));

        // when
        var added = contributionService.addContribution(1, dto);

        // then
        assertEquals(5, added.getPersonId());
        assertEquals(PersonResearchInfrastructureContributionType.MAINTAINER,
            added.getContributionType());
        assertEquals(List.of(3), added.getInstitutionIds());
        assertEquals("Mrsulja", added.getPersonName().getLastname());
        assertEquals(new FlexibleDateDTO(2016, 1, 1, null), added.getDateFrom());
        var captor = ArgumentCaptor.forClass(PersonResearchInfrastructureContribution.class);
        verify(personResearchInfrastructureContributionRepository).save(captor.capture());
        assertEquals(ApproveStatus.APPROVED, captor.getValue().getApproveStatus());
        assertEquals(1, captor.getValue().getResearchInfrastructure().getId());
        assertEquals(Set.of(captor.getValue()),
            captor.getValue().getResearchInfrastructure().getPersons());
        verify(researchInfrastructureService).refreshResearchInfrastructureIndex(1);
        assertEquals(Set.of(5), publishedContributorIds());
    }

    @Test
    void shouldAddExternalContributorByName() {
        // given
        var dto = dto(null);
        dto.setPersonName(new PersonNameDTO(null, "Ana", "", "Anic", null, null, null));
        when(researchInfrastructureService.findOne(1)).thenReturn(researchInfrastructure(1));
        when(personResearchInfrastructureContributionRepository.save(any()))
            .thenAnswer(invocation -> invocation.getArgument(0));

        // when
        var added = contributionService.addContribution(1, dto);

        // then
        assertNull(added.getPersonId());
        assertEquals("Anic", added.getPersonName().getLastname());
        verify(personService, never()).findOne(anyInt());
        verify(applicationEventPublisher, never()).publishEvent(any());
    }

    @Test
    void shouldRejectContributionWithoutPersonOrName() {
        // given
        when(researchInfrastructureService.findOne(1)).thenReturn(researchInfrastructure(1));

        // when / then
        assertThrows(ValidationException.class,
            () -> contributionService.addContribution(1, dto(null)));
        verify(personResearchInfrastructureContributionRepository, never()).save(any());
    }

    @Test
    void shouldRejectContributionEndingBeforeItStarts() {
        // given
        var dto = dto(5);
        dto.setDateFrom(new FlexibleDateDTO(2020, 1, 1, null));
        dto.setDateTo(new FlexibleDateDTO(2019, 1, 1, null));
        when(researchInfrastructureService.findOne(1)).thenReturn(researchInfrastructure(1));

        // when / then
        assertThrows(DateRangeException.class,
            () -> contributionService.addContribution(1, dto));
        verify(personResearchInfrastructureContributionRepository, never()).save(any());
    }

    @Test
    void shouldUpdateContributionAndReindexResearchInfrastructure() {
        // given
        var contribution = contribution();
        when(personResearchInfrastructureContributionRepository.findById(10))
            .thenReturn(Optional.of(contribution));
        when(personService.findOne(6)).thenReturn(person(6));

        // when
        contributionService.updateContribution(1, 10, dto(6));

        // then
        assertEquals(6, contribution.getPerson().getId());
        assertEquals(PersonResearchInfrastructureContributionType.MAINTAINER,
            contribution.getContributionType());
        verify(personResearchInfrastructureContributionRepository).save(contribution);
        verify(researchInfrastructureService).refreshResearchInfrastructureIndex(1);
        assertEquals(Set.of(5, 6), publishedContributorIds());
    }

    @Test
    void shouldDeleteContributionAndReindexResearchInfrastructure() {
        // given
        var contribution = contribution();
        when(personResearchInfrastructureContributionRepository.findById(10))
            .thenReturn(Optional.of(contribution));

        // when
        contributionService.deleteContribution(1, 10);

        // then
        assertTrue(contribution.getDeleted());
        verify(researchInfrastructureService).refreshResearchInfrastructureIndex(1);
        assertEquals(Set.of(5), publishedContributorIds());
    }

    @Test
    void shouldRejectChangingContributionOfAnotherResearchInfrastructure() {
        // given
        when(personResearchInfrastructureContributionRepository.findById(10))
            .thenReturn(Optional.of(contribution()));

        // when / then
        assertThrows(NotFoundException.class,
            () -> contributionService.updateContribution(2, 10, dto(5)));
        assertThrows(NotFoundException.class,
            () -> contributionService.deleteContribution(2, 10));
        verify(personResearchInfrastructureContributionRepository, never()).save(any());
        verify(researchInfrastructureService, never()).refreshResearchInfrastructureIndex(any());
    }

    @Test
    void shouldReadEndedContributions() {
        // given
        var contribution = contribution();
        contribution.setDateFrom(new FlexibleDate(2010, 1, 1));
        contribution.setDateTo(new FlexibleDate(2012, 1, 1));
        when(personResearchInfrastructureContributionRepository
            .findAllByResearchInfrastructureIdOrderByOrderNumberAsc(1))
            .thenReturn(List.of(contribution));

        // when
        var contributions = contributionService.readContributions(1);

        // then
        assertEquals(1, contributions.size());
        assertEquals(new FlexibleDateDTO(2012, 1, 1, null), contributions.getFirst().getDateTo());
    }

    @Test
    void shouldAddProofToContribution() {
        // given
        var contribution = contribution();
        var proof = new DocumentFileDTO();
        var documentFile = new DocumentFile();
        documentFile.setId(6);
        when(personResearchInfrastructureContributionRepository.findById(10))
            .thenReturn(Optional.of(contribution));
        when(documentFileService.saveNewDocument(proof, false)).thenReturn(documentFile);

        // when
        var added = contributionService.addProof(1, 10, proof);

        // then
        assertEquals(6, added.getId());
        assertEquals(2, contribution.getProofs().size());
        verify(personResearchInfrastructureContributionRepository).save(contribution);
    }

    @Test
    void shouldDeleteProofOfContribution() {
        // given
        var contribution = contribution();
        when(personResearchInfrastructureContributionRepository.findById(10))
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
        when(personResearchInfrastructureContributionRepository.findById(10))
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
