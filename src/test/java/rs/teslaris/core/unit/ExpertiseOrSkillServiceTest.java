package rs.teslaris.core.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationEventPublisher;
import rs.teslaris.core.dto.commontypes.MultilingualContentDTO;
import rs.teslaris.core.dto.document.DocumentFileDTO;
import rs.teslaris.core.dto.document.DocumentFileResponseDTO;
import rs.teslaris.core.dto.person.ExpertiseOrSkillDTO;
import rs.teslaris.core.model.document.DocumentFile;
import rs.teslaris.core.model.person.ExpertiseOrSkill;
import rs.teslaris.core.model.person.Person;
import rs.teslaris.core.repository.person.ExpertiseOrSkillRepository;
import rs.teslaris.core.service.impl.person.ExpertiseOrSkillServiceImpl;
import rs.teslaris.core.service.interfaces.commontypes.MultilingualContentService;
import rs.teslaris.core.service.interfaces.commontypes.ResearchAreaService;
import rs.teslaris.core.service.interfaces.document.DocumentFileService;
import rs.teslaris.core.service.interfaces.person.PersonService;
import rs.teslaris.core.util.exceptionhandling.exception.ExpertiseOrSkillAlreadyExistsException;

@SpringBootTest
public class ExpertiseOrSkillServiceTest {

    @Mock
    private ExpertiseOrSkillRepository expertiseOrSkillRepository;

    @Mock
    private PersonService personService;

    @Mock
    private MultilingualContentService multilingualContentService;

    @Mock
    private DocumentFileService documentFileService;

    @Mock
    private ResearchAreaService researchAreaService;

    @Mock
    private ApplicationEventPublisher applicationEventPublisher;

    @InjectMocks
    private ExpertiseOrSkillServiceImpl expertiseOrSkillService;


    @Test
    public void shouldAddExpertiseOrSkill() {
        // Given
        var dto = new ExpertiseOrSkillDTO();

        var person = new Person();

        var newExpertiseOrSkill = new ExpertiseOrSkill();

        when(personService.findOne(1)).thenReturn(person);
        when(expertiseOrSkillRepository.save(any(ExpertiseOrSkill.class))).thenReturn(
            newExpertiseOrSkill);

        // When
        var responseDTO = expertiseOrSkillService.addExpertiseOrSkill(1, dto);

        // Then
        assertNotNull(responseDTO);
    }

    @Test
    public void shouldThrowExceptionWhenAddingDuplicateExpertiseOrSkill() {
        // Given
        var dto = new ExpertiseOrSkillDTO();
        dto.setName(List.of(new MultilingualContentDTO(1, "EN", " Cybersecurity ", 1)));

        when(personService.findOne(1)).thenReturn(new Person());
        when(expertiseOrSkillRepository.existsForPersonWithName(1,
            Set.of("cybersecurity"))).thenReturn(true);

        // When
        assertThrows(ExpertiseOrSkillAlreadyExistsException.class,
            () -> expertiseOrSkillService.addExpertiseOrSkill(1, dto));

        // Then
        verify(expertiseOrSkillRepository, never()).save(any(ExpertiseOrSkill.class));
    }

    @Test
    public void shouldUpdateExpertiseOrSkill() {
        // Given
        ExpertiseOrSkillDTO dto = new ExpertiseOrSkillDTO();

        ExpertiseOrSkill expertiseOrSkill = new ExpertiseOrSkill();
        expertiseOrSkill.setId(1);

        when(expertiseOrSkillRepository.findById(1)).thenReturn(
            Optional.of(new ExpertiseOrSkill()));
        when(expertiseOrSkillRepository.save(any(ExpertiseOrSkill.class))).thenReturn(
            expertiseOrSkill);

        // When
        var responseDTO = expertiseOrSkillService.updateExpertiseOrSkill(1, dto);

        // Then
        assertNotNull(responseDTO);
    }

    @Test
    public void shouldDeleteExpertiseOrSkill() {
        // Given
        var person = new Person();
        var expertiseOrSkill = new ExpertiseOrSkill();
        expertiseOrSkill.setId(1);
        var expertiseOrSkills = new HashSet<ExpertiseOrSkill>();
        expertiseOrSkills.add(expertiseOrSkill);
        person.setExpertisesAndSkills(expertiseOrSkills);

        when(personService.findOne(1)).thenReturn(person);
        when(expertiseOrSkillRepository.findById(1)).thenReturn(
            Optional.of(new ExpertiseOrSkill()));
        doNothing().when(expertiseOrSkillRepository).deleteById(1);

        // When
        expertiseOrSkillService.deleteExpertiseOrSkill(1, 1);

        // Then
        assertTrue(person.getExpertisesAndSkills().isEmpty());
    }

    @Test
    public void shouldAddProof() {
        // Given
        var proof = new DocumentFileDTO();
        var expertiseOrSkill = new ExpertiseOrSkill();
        expertiseOrSkill.setId(1);
        expertiseOrSkill.setPerson(new Person());
        var documentFile = new DocumentFile();
        documentFile.setId(1);

        when(expertiseOrSkillRepository.findById(1)).thenReturn(Optional.of(expertiseOrSkill));
        when(documentFileService.saveNewPersonalDocument(proof, false,
            expertiseOrSkill.getPerson())).thenReturn(documentFile);

        // When
        var responseDTO = expertiseOrSkillService.addProof(1, proof);

        // Then
        assertNotNull(responseDTO);
        assertEquals(1, responseDTO.getId());
    }

    @Test
    public void shouldUpdateProof() {
        // Given
        var updatedProof = new DocumentFileDTO();
        updatedProof.setId(1);

        var documentFile = new DocumentFileResponseDTO();
        documentFile.setId(1);

        when(documentFileService.editDocumentFile(updatedProof, false)).thenReturn(documentFile);

        // When
        var responseDTO = expertiseOrSkillService.updateProof(updatedProof);

        // Then
        assertNotNull(responseDTO);
        assertEquals(1, responseDTO.getId());
    }

    @Test
    public void shouldDeleteProof() {
        // Given
        ExpertiseOrSkill expertiseOrSkill = new ExpertiseOrSkill();
        DocumentFile documentFile = new DocumentFile();
        documentFile.setId(1);
        expertiseOrSkill.getProofs().add(documentFile);

        when(expertiseOrSkillRepository.findById(1)).thenReturn(Optional.of(expertiseOrSkill));
        when(documentFileService.findDocumentFileById(1)).thenReturn(documentFile);
        doNothing().when(documentFileService).deleteDocumentFile(anyString());

        // When
        expertiseOrSkillService.deleteProof(1, 1);

        // Then
        assertTrue(expertiseOrSkill.getProofs().isEmpty());
    }
}
