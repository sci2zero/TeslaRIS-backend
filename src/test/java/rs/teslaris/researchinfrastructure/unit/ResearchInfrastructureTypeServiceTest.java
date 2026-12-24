package rs.teslaris.researchinfrastructure.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import jakarta.validation.ValidationException;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import rs.teslaris.core.dto.commontypes.MultilingualContentDTO;
import rs.teslaris.core.model.commontypes.MultiLingualContent;
import rs.teslaris.core.service.interfaces.commontypes.MultilingualContentService;
import rs.teslaris.core.util.exceptionhandling.exception.NotFoundException;
import rs.teslaris.core.util.exceptionhandling.exception.ReferenceConstraintException;
import rs.teslaris.core.util.exceptionhandling.exception.SelfRelationException;
import rs.teslaris.researchinfrastructure.dto.ResearchInfrastructureTypeDTO;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructureKind;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructureType;
import rs.teslaris.researchinfrastructure.repository.ResearchInfrastructureRepository;
import rs.teslaris.researchinfrastructure.repository.ResearchInfrastructureSkillRepository;
import rs.teslaris.researchinfrastructure.repository.ResearchInfrastructureTypeRepository;
import rs.teslaris.researchinfrastructure.service.impl.ResearchInfrastructureTypeServiceImpl;

@ExtendWith(MockitoExtension.class)
public class ResearchInfrastructureTypeServiceTest {

    @Mock
    private ResearchInfrastructureTypeRepository researchInfrastructureTypeRepository;

    @Mock
    private ResearchInfrastructureRepository researchInfrastructureRepository;

    @Mock
    private ResearchInfrastructureSkillRepository researchInfrastructureSkillRepository;

    @Mock
    private MultilingualContentService multilingualContentService;

    @InjectMocks
    private ResearchInfrastructureTypeServiceImpl researchInfrastructureTypeService;


    private static ResearchInfrastructureTypeDTO dto(String code, ResearchInfrastructureKind kind,
                                                     Integer superTypeId) {
        var dto = new ResearchInfrastructureTypeDTO();
        dto.setCode(code);
        dto.setName(List.of(new MultilingualContentDTO(1, "EN", "Microscope", 1)));
        dto.setKind(kind);
        dto.setSuperResearchInfrastructureTypeId(superTypeId);
        return dto;
    }

    private static ResearchInfrastructureType type(Integer id, ResearchInfrastructureKind kind,
                                                   ResearchInfrastructureType superType) {
        var type = new ResearchInfrastructureType();
        type.setId(id);
        type.setCode("code-" + id);
        type.setKind(kind);
        type.setSuperResearchInfrastructureType(superType);
        return type;
    }

    private void stubNames() {
        var name = new MultiLingualContent();
        name.setContent("Microscope");
        when(multilingualContentService.getMultilingualContentAndSetDefaultsIfNonExistent(
            anyList())).thenReturn(Set.of(name), Set.of());
    }

    @Test
    void shouldCreateTypeWithTrimmedCodeAndProcessedName() {
        stubNames();
        var typeDTO = dto("  MICROSCOPE ", ResearchInfrastructureKind.EQUIPMENT, null);
        typeDTO.setUri("  ");
        when(researchInfrastructureTypeRepository.existsBySchemeNameAndCodeExcludingType(
            null, "MICROSCOPE", null))
            .thenReturn(false);
        when(researchInfrastructureTypeRepository.save(any()))
            .thenAnswer(invocation -> invocation.getArgument(0));

        var created = researchInfrastructureTypeService.createType(typeDTO);

        assertEquals("MICROSCOPE", created.getCode());
        assertEquals(ResearchInfrastructureKind.EQUIPMENT, created.getKind());
        assertNull(created.getUri());
        assertNull(created.getSuperResearchInfrastructureType());
        assertFalse(created.getProcessedName().isBlank());
    }

    @Test
    void shouldCreateTypeUnderParentOfSameKind() {
        stubNames();
        var parent = type(1, ResearchInfrastructureKind.EQUIPMENT, null);
        when(researchInfrastructureTypeRepository.existsBySchemeNameAndCodeExcludingType(
            null, "SEM", null))
            .thenReturn(false);
        when(researchInfrastructureTypeRepository.findById(1)).thenReturn(Optional.of(parent));
        when(researchInfrastructureTypeRepository.save(any()))
            .thenAnswer(invocation -> invocation.getArgument(0));

        var created = researchInfrastructureTypeService.createType(
            dto("SEM", ResearchInfrastructureKind.EQUIPMENT, 1));

        assertEquals(parent, created.getSuperResearchInfrastructureType());
    }

    @Test
    void shouldAllowSameCodeInAnotherScheme() {
        stubNames();
        var typeDTO = dto("SEM", ResearchInfrastructureKind.EQUIPMENT, null);
        typeDTO.setSchemeName("  Other scheme ");
        when(researchInfrastructureTypeRepository.existsBySchemeNameAndCodeExcludingType(
            "Other scheme", "SEM", null)).thenReturn(false);
        when(researchInfrastructureTypeRepository.save(any()))
            .thenAnswer(invocation -> invocation.getArgument(0));

        var created = researchInfrastructureTypeService.createType(typeDTO);

        assertEquals("Other scheme", created.getSchemeName());
    }

    @Test
    void shouldRejectTakenCode() {
        when(researchInfrastructureTypeRepository.existsBySchemeNameAndCodeExcludingType(
            null, "SEM", null))
            .thenReturn(true);

        assertThrows(ValidationException.class, () -> researchInfrastructureTypeService.createType(
            dto("SEM", ResearchInfrastructureKind.EQUIPMENT, null)));
        verify(researchInfrastructureTypeRepository, never()).save(any());
    }

    @Test
    void shouldRejectRelativeUri() {
        var typeDTO = dto("SEM", ResearchInfrastructureKind.EQUIPMENT, null);
        typeDTO.setUri("not a uri");
        when(researchInfrastructureTypeRepository.existsBySchemeNameAndCodeExcludingType(
            null, "SEM", null))
            .thenReturn(false);

        assertThrows(ValidationException.class,
            () -> researchInfrastructureTypeService.createType(typeDTO));
        verify(researchInfrastructureTypeRepository, never()).save(any());
    }

    @Test
    void shouldRejectNonHttpUri() {
        var typeDTO = dto("SEM", ResearchInfrastructureKind.EQUIPMENT, null);
        typeDTO.setUri("urn:example:sem");
        when(researchInfrastructureTypeRepository.existsBySchemeNameAndCodeExcludingType(
            null, "SEM", null))
            .thenReturn(false);

        assertThrows(ValidationException.class,
            () -> researchInfrastructureTypeService.createType(typeDTO));
        verify(researchInfrastructureTypeRepository, never()).save(any());
    }

    @Test
    void shouldRejectParentOfOtherKind() {
        when(researchInfrastructureTypeRepository.existsBySchemeNameAndCodeExcludingType(
            null, "SEM", null))
            .thenReturn(false);
        when(researchInfrastructureTypeRepository.findById(1))
            .thenReturn(Optional.of(type(1, ResearchInfrastructureKind.FACILITY, null)));

        assertThrows(ValidationException.class, () -> researchInfrastructureTypeService.createType(
            dto("SEM", ResearchInfrastructureKind.EQUIPMENT, 1)));
        verify(researchInfrastructureTypeRepository, never()).save(any());
    }

    @Test
    void shouldRejectMissingParent() {
        when(researchInfrastructureTypeRepository.existsBySchemeNameAndCodeExcludingType(
            null, "SEM", null))
            .thenReturn(false);
        when(researchInfrastructureTypeRepository.findById(99)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> researchInfrastructureTypeService.createType(
            dto("SEM", ResearchInfrastructureKind.EQUIPMENT, 99)));
    }

    @Test
    void shouldRejectTypeAsItsOwnParent() {
        when(researchInfrastructureTypeRepository.findById(1))
            .thenReturn(Optional.of(type(1, ResearchInfrastructureKind.EQUIPMENT, null)));
        when(researchInfrastructureTypeRepository.existsBySchemeNameAndCodeExcludingType(
            null, "SEM", 1))
            .thenReturn(false);

        assertThrows(SelfRelationException.class,
            () -> researchInfrastructureTypeService.updateType(1,
                dto("SEM", ResearchInfrastructureKind.EQUIPMENT, 1)));
        verify(researchInfrastructureTypeRepository, never()).save(any());
    }

    @Test
    void shouldRejectCycleThroughDescendant() {
        // 1 <- 2 <- 3; making 3 the parent of 1 closes a cycle
        var root = type(1, ResearchInfrastructureKind.EQUIPMENT, null);
        var child = type(2, ResearchInfrastructureKind.EQUIPMENT, root);
        var grandchild = type(3, ResearchInfrastructureKind.EQUIPMENT, child);
        when(researchInfrastructureTypeRepository.findById(1)).thenReturn(Optional.of(root));
        when(researchInfrastructureTypeRepository.findById(3)).thenReturn(Optional.of(grandchild));
        when(researchInfrastructureTypeRepository.existsBySchemeNameAndCodeExcludingType(
            null, "ROOT", 1))
            .thenReturn(false);

        assertThrows(ValidationException.class,
            () -> researchInfrastructureTypeService.updateType(1,
                dto("ROOT", ResearchInfrastructureKind.EQUIPMENT, 3)));
        verify(researchInfrastructureTypeRepository, never()).save(any());
    }

    @Test
    void shouldRejectKindChangeWhenChildrenHaveOtherKind() {
        when(researchInfrastructureTypeRepository.findById(1))
            .thenReturn(Optional.of(type(1, ResearchInfrastructureKind.EQUIPMENT, null)));
        when(researchInfrastructureTypeRepository.existsBySchemeNameAndCodeExcludingType(
            null, "MICROSCOPE", 1))
            .thenReturn(false);
        when(researchInfrastructureTypeRepository.hasChildTypesOfOtherKind(1,
            ResearchInfrastructureKind.FACILITY)).thenReturn(true);

        assertThrows(ValidationException.class,
            () -> researchInfrastructureTypeService.updateType(1,
                dto("MICROSCOPE", ResearchInfrastructureKind.FACILITY, null)));
        verify(researchInfrastructureTypeRepository, never()).save(any());
    }

    @Test
    void shouldUpdateType() {
        stubNames();
        var existing = type(1, ResearchInfrastructureKind.EQUIPMENT, null);
        when(researchInfrastructureTypeRepository.findById(1)).thenReturn(Optional.of(existing));
        when(researchInfrastructureTypeRepository.existsBySchemeNameAndCodeExcludingType(
            null, "MICROSCOPE", 1))
            .thenReturn(false);
        when(researchInfrastructureTypeRepository.hasChildTypesOfOtherKind(1,
            ResearchInfrastructureKind.EQUIPMENT)).thenReturn(false);
        var typeDTO = dto("MICROSCOPE", ResearchInfrastructureKind.EQUIPMENT, null);
        typeDTO.setUri("https://vocab.example.org/microscope");

        researchInfrastructureTypeService.updateType(1, typeDTO);

        assertEquals("MICROSCOPE", existing.getCode());
        assertEquals("https://vocab.example.org/microscope", existing.getUri());
        verify(researchInfrastructureTypeRepository).save(existing);
    }

    @Test
    void shouldReturnTopLevelTypesOfKindWhenParentIsZero() {
        when(researchInfrastructureTypeRepository.getTopLevelTypes(
            ResearchInfrastructureKind.EQUIPMENT))
            .thenReturn(List.of(type(1, ResearchInfrastructureKind.EQUIPMENT, null)));

        var result = researchInfrastructureTypeService.getChildTypes(0,
            ResearchInfrastructureKind.EQUIPMENT);

        assertEquals(1, result.size());
        assertEquals(1, result.getFirst().getId());
        verify(researchInfrastructureTypeRepository, never()).getChildTypes(any());
    }

    @Test
    void shouldReturnChildTypesOfParent() {
        var parent = type(1, ResearchInfrastructureKind.EQUIPMENT, null);
        when(researchInfrastructureTypeRepository.getChildTypes(1))
            .thenReturn(List.of(type(2, ResearchInfrastructureKind.EQUIPMENT, parent)));

        var result = researchInfrastructureTypeService.getChildTypes(1, null);

        assertEquals(1, result.size());
        assertEquals(2, result.getFirst().getId());
        verify(researchInfrastructureTypeRepository, never()).getTopLevelTypes(any());
    }

    @Test
    void shouldRejectDeletingTypeWithChildren() {
        when(researchInfrastructureTypeRepository.hasChildTypes(1)).thenReturn(true);

        assertThrows(ReferenceConstraintException.class,
            () -> researchInfrastructureTypeService.deleteType(1));
        verify(researchInfrastructureTypeRepository, never()).save(any());
    }

    @Test
    void shouldRejectDeletingTypeUsedByResearchInfrastructure() {
        when(researchInfrastructureTypeRepository.hasChildTypes(1)).thenReturn(false);
        when(researchInfrastructureRepository.isTypeInUse(1)).thenReturn(true);

        assertThrows(ReferenceConstraintException.class,
            () -> researchInfrastructureTypeService.deleteType(1));
        verify(researchInfrastructureTypeRepository, never()).save(any());
    }

    @Test
    void shouldRejectDeletingTypeUsedByResearchInfrastructureSkill() {
        when(researchInfrastructureTypeRepository.hasChildTypes(1)).thenReturn(false);
        when(researchInfrastructureRepository.isTypeInUse(1)).thenReturn(false);
        when(researchInfrastructureSkillRepository.existsByResearchInfrastructureTypeId(1))
            .thenReturn(true);

        assertThrows(ReferenceConstraintException.class,
            () -> researchInfrastructureTypeService.deleteType(1));
        verify(researchInfrastructureTypeRepository, never()).save(any());
    }

    @Test
    void shouldSoftDeleteLeafType() {
        var existing = type(1, ResearchInfrastructureKind.EQUIPMENT, null);
        when(researchInfrastructureTypeRepository.hasChildTypes(1)).thenReturn(false);
        when(researchInfrastructureRepository.isTypeInUse(1)).thenReturn(false);
        when(researchInfrastructureTypeRepository.findById(1)).thenReturn(Optional.of(existing));

        researchInfrastructureTypeService.deleteType(1);

        assertTrue(existing.getDeleted());
        verify(researchInfrastructureTypeRepository).save(existing);
    }
}
