package rs.teslaris.researchinfrastructure.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import jakarta.validation.ValidationException;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import rs.teslaris.core.model.person.Person;
import rs.teslaris.core.service.interfaces.commontypes.MultilingualContentService;
import rs.teslaris.core.service.interfaces.person.PersonService;
import rs.teslaris.core.util.exceptionhandling.exception.ExpertiseOrSkillAlreadyExistsException;
import rs.teslaris.core.util.exceptionhandling.exception.NotFoundException;
import rs.teslaris.researchinfrastructure.dto.ResearchInfrastructureSkillDTO;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructure;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructureKind;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructureSkill;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructureSkillLevel;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructureSkillType;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructureType;
import rs.teslaris.researchinfrastructure.repository.ResearchInfrastructureSkillRepository;
import rs.teslaris.researchinfrastructure.service.impl.ResearchInfrastructureSkillServiceImpl;
import rs.teslaris.researchinfrastructure.service.interfaces.ResearchInfrastructureService;
import rs.teslaris.researchinfrastructure.service.interfaces.ResearchInfrastructureTypeService;

@ExtendWith(MockitoExtension.class)
public class ResearchInfrastructureSkillServiceTest {

    @Mock
    private ResearchInfrastructureSkillRepository researchInfrastructureSkillRepository;

    @Mock
    private ResearchInfrastructureService researchInfrastructureService;

    @Mock
    private ResearchInfrastructureTypeService researchInfrastructureTypeService;

    @Mock
    private PersonService personService;

    @Mock
    private MultilingualContentService multilingualContentService;

    @InjectMocks
    private ResearchInfrastructureSkillServiceImpl researchInfrastructureSkillService;


    private static Person person(Integer id) {
        var person = new Person();
        person.setId(id);
        return person;
    }

    private static ResearchInfrastructureType type(Integer id, ResearchInfrastructureType parent) {
        var type = new ResearchInfrastructureType();
        type.setId(id);
        type.setSuperResearchInfrastructureType(parent);
        return type;
    }

    private static ResearchInfrastructure infrastructure(Integer id,
                                                         ResearchInfrastructureType... types) {
        var researchInfrastructure = new ResearchInfrastructure();
        researchInfrastructure.setId(id);
        researchInfrastructure.setKind(ResearchInfrastructureKind.EQUIPMENT);
        researchInfrastructure.setTypes(new HashSet<>(List.of(types)));
        return researchInfrastructure;
    }

    private static ResearchInfrastructureSkillDTO dto(Integer researchInfrastructureId,
                                                      Integer typeId) {
        var dto = new ResearchInfrastructureSkillDTO();
        dto.setSkillType(ResearchInfrastructureSkillType.OPERATION);
        dto.setSkillLevel(ResearchInfrastructureSkillLevel.ADVANCED);
        dto.setResearchInfrastructureId(researchInfrastructureId);
        dto.setResearchInfrastructureTypeId(typeId);
        return dto;
    }

    private void mockSave() {
        when(researchInfrastructureSkillRepository.save(any())).thenAnswer(
            invocation -> invocation.getArgument(0));
    }

    @Test
    public void shouldAddSkillWhenOnlyResearchInfrastructureIsGiven() {
        // given
        when(personService.findOne(1)).thenReturn(person(1));
        when(researchInfrastructureService.findOne(5)).thenReturn(infrastructure(5));
        mockSave();

        // when
        var result = researchInfrastructureSkillService.addSkill(1, dto(5, null));

        // then
        assertEquals(1, result.getPersonId());
        assertEquals(5, result.getResearchInfrastructureId());
        assertEquals(ResearchInfrastructureKind.EQUIPMENT, result.getResearchInfrastructureKind());
        assertNull(result.getResearchInfrastructureTypeId());
        assertEquals(ResearchInfrastructureSkillType.OPERATION, result.getSkillType());
        assertEquals(ResearchInfrastructureSkillLevel.ADVANCED, result.getSkillLevel());
        verify(researchInfrastructureTypeService, never()).findOne(any());
    }

    @Test
    public void shouldAddSkillWhenOnlyTypeIsGiven() {
        // given
        when(personService.findOne(1)).thenReturn(person(1));
        when(researchInfrastructureTypeService.findOne(7)).thenReturn(type(7, null));
        mockSave();

        // when
        var result = researchInfrastructureSkillService.addSkill(1, dto(null, 7));

        // then
        assertEquals(7, result.getResearchInfrastructureTypeId());
        assertNull(result.getResearchInfrastructureId());
        verify(researchInfrastructureService, never()).findOne(any());
    }

    @Test
    public void shouldAddSkillWhenTypeIsAncestorOfInfrastructureType() {
        // given
        var electronMicroscope = type(7, null);
        var scanningElectronMicroscope = type(8, electronMicroscope);
        when(personService.findOne(1)).thenReturn(person(1));
        when(researchInfrastructureService.findOne(5))
            .thenReturn(infrastructure(5, scanningElectronMicroscope));
        when(researchInfrastructureTypeService.findOne(7)).thenReturn(electronMicroscope);
        mockSave();

        // when
        var result = researchInfrastructureSkillService.addSkill(1, dto(5, 7));

        // then
        assertEquals(5, result.getResearchInfrastructureId());
        assertEquals(7, result.getResearchInfrastructureTypeId());
    }

    @Test
    public void shouldThrowWhenNeitherInfrastructureNorTypeIsGiven() {
        // given
        when(personService.findOne(1)).thenReturn(person(1));

        // when
        var exception = assertThrows(ValidationException.class,
            () -> researchInfrastructureSkillService.addSkill(1, dto(null, null)));

        // then
        assertEquals("researchInfrastructureSkillTargetRequiredMessage", exception.getMessage());
        verify(researchInfrastructureSkillRepository, never()).save(any());
    }

    @Test
    public void shouldThrowWhenTypeIsNotCompatibleWithInfrastructure() {
        // given
        var opticalMicroscope = type(9, null);
        var scanningElectronMicroscope = type(8, type(7, null));
        when(personService.findOne(1)).thenReturn(person(1));
        when(researchInfrastructureService.findOne(5))
            .thenReturn(infrastructure(5, scanningElectronMicroscope));
        when(researchInfrastructureTypeService.findOne(9)).thenReturn(opticalMicroscope);

        // when
        var exception = assertThrows(ValidationException.class,
            () -> researchInfrastructureSkillService.addSkill(1, dto(5, 9)));

        // then
        assertEquals("incompatibleResearchInfrastructureSkillTypeMessage",
            exception.getMessage());
        verify(researchInfrastructureSkillRepository, never()).save(any());
    }

    @Test
    public void shouldThrowWhenTypeIsDescendantOfInfrastructureType() {
        // given
        var electronMicroscope = type(7, null);
        var scanningElectronMicroscope = type(8, electronMicroscope);
        when(personService.findOne(1)).thenReturn(person(1));
        when(researchInfrastructureService.findOne(5))
            .thenReturn(infrastructure(5, electronMicroscope));
        when(researchInfrastructureTypeService.findOne(8)).thenReturn(scanningElectronMicroscope);

        // when
        var exception = assertThrows(ValidationException.class,
            () -> researchInfrastructureSkillService.addSkill(1, dto(5, 8)));

        // then
        assertEquals("incompatibleResearchInfrastructureSkillTypeMessage",
            exception.getMessage());
    }

    @Test
    public void shouldThrowWhenSkillIsDuplicate() {
        // given
        when(personService.findOne(1)).thenReturn(person(1));
        when(researchInfrastructureService.findOne(5)).thenReturn(infrastructure(5));
        when(researchInfrastructureSkillRepository.existsDuplicate(1,
            ResearchInfrastructureSkillType.OPERATION, 5, null, null)).thenReturn(true);

        // when
        var exception = assertThrows(ExpertiseOrSkillAlreadyExistsException.class,
            () -> researchInfrastructureSkillService.addSkill(1, dto(5, null)));

        // then
        assertEquals("researchInfrastructureSkillAlreadyExistsMessage", exception.getMessage());
        verify(researchInfrastructureSkillRepository, never()).save(any());
    }

    @Test
    public void shouldUpdateSkillAndExcludeItselfFromDuplicateCheck() {
        // given
        var skill = new ResearchInfrastructureSkill();
        skill.setId(3);
        skill.setPerson(person(1));
        skill.setResearchInfrastructure(infrastructure(5));
        when(researchInfrastructureSkillRepository.findById(3)).thenReturn(Optional.of(skill));
        when(researchInfrastructureTypeService.findOne(7)).thenReturn(type(7, null));
        mockSave();
        var dto = dto(null, 7);
        dto.setSkillType(ResearchInfrastructureSkillType.TRAINING);

        // when
        researchInfrastructureSkillService.updateSkill(1, 3, dto);

        // then
        verify(researchInfrastructureSkillRepository).existsDuplicate(1,
            ResearchInfrastructureSkillType.TRAINING, null, 7, 3);
        assertNull(skill.getResearchInfrastructure());
        assertEquals(7, skill.getResearchInfrastructureType().getId());
        assertEquals(ResearchInfrastructureSkillType.TRAINING, skill.getSkillType());
    }

    @Test
    public void shouldThrowWhenUpdatingSkillOfAnotherPerson() {
        // given
        var skill = new ResearchInfrastructureSkill();
        skill.setId(3);
        skill.setPerson(person(2));
        when(researchInfrastructureSkillRepository.findById(3)).thenReturn(Optional.of(skill));

        // when
        assertThrows(NotFoundException.class,
            () -> researchInfrastructureSkillService.updateSkill(1, 3, dto(5, null)));

        // then
        verify(researchInfrastructureSkillRepository, never()).save(any());
    }

    @Test
    public void shouldSoftDeleteOwnSkill() {
        // given
        var skill = new ResearchInfrastructureSkill();
        skill.setId(3);
        skill.setPerson(person(1));
        when(researchInfrastructureSkillRepository.findById(3)).thenReturn(Optional.of(skill));

        // when
        researchInfrastructureSkillService.deleteSkill(1, 3);

        // then
        assertTrue(skill.getDeleted());
        verify(researchInfrastructureSkillRepository).save(eq(skill));
    }

    @Test
    public void shouldThrowWhenDeletingSkillOfAnotherPerson() {
        // given
        var skill = new ResearchInfrastructureSkill();
        skill.setId(3);
        skill.setPerson(person(2));
        when(researchInfrastructureSkillRepository.findById(3)).thenReturn(Optional.of(skill));

        // when
        assertThrows(NotFoundException.class,
            () -> researchInfrastructureSkillService.deleteSkill(1, 3));

        // then
        verify(researchInfrastructureSkillRepository, never()).save(any());
    }

    @Test
    public void shouldReadSkillsForPerson() {
        // given
        var skill = new ResearchInfrastructureSkill();
        skill.setId(3);
        skill.setPerson(person(1));
        skill.setResearchInfrastructureType(type(7, null));
        skill.setSkillType(ResearchInfrastructureSkillType.CALIBRATION);
        when(researchInfrastructureSkillRepository.findAllByPersonIdOrderByIdAsc(1))
            .thenReturn(List.of(skill));

        // when
        var result = researchInfrastructureSkillService.readSkillsForPerson(1);

        // then
        assertEquals(1, result.size());
        assertEquals(3, result.getFirst().getId());
        assertEquals(7, result.getFirst().getResearchInfrastructureTypeId());
        assertEquals(ResearchInfrastructureSkillType.CALIBRATION, result.getFirst().getSkillType());
    }
}
