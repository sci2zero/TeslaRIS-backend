package rs.teslaris.researchinfrastructure.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import rs.teslaris.core.dto.commontypes.FlexibleDateDTO;
import rs.teslaris.core.dto.document.DocumentFileDTO;
import rs.teslaris.core.model.commontypes.ApproveStatus;
import rs.teslaris.core.model.document.DocumentFile;
import rs.teslaris.core.service.interfaces.commontypes.MultilingualContentService;
import rs.teslaris.core.service.interfaces.document.DocumentFileService;
import rs.teslaris.core.util.exceptionhandling.exception.DateRangeException;
import rs.teslaris.core.util.exceptionhandling.exception.NotFoundException;
import rs.teslaris.researchinfrastructure.dto.ResearchInfrastructureRelationDTO;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructure;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructureKind;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructureRelation;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructureRelationType;
import rs.teslaris.researchinfrastructure.repository.ResearchInfrastructureRelationRepository;
import rs.teslaris.researchinfrastructure.service.impl.ResearchInfrastructureRelationServiceImpl;
import rs.teslaris.researchinfrastructure.service.interfaces.ResearchInfrastructureService;

@ExtendWith(MockitoExtension.class)
public class ResearchInfrastructureRelationServiceTest {

    private final ResearchInfrastructure microscope =
        researchInfrastructure(1, ResearchInfrastructureKind.EQUIPMENT);

    private final ResearchInfrastructure detector =
        researchInfrastructure(2, ResearchInfrastructureKind.EQUIPMENT);

    private final ResearchInfrastructure sensor =
        researchInfrastructure(3, ResearchInfrastructureKind.EQUIPMENT);

    private final ResearchInfrastructure analysis =
        researchInfrastructure(4, ResearchInfrastructureKind.SERVICE);

    @Mock
    private ResearchInfrastructureRelationRepository researchInfrastructureRelationRepository;

    @Mock
    private ResearchInfrastructureService researchInfrastructureService;

    @Mock
    private MultilingualContentService multilingualContentService;

    @Mock
    private DocumentFileService documentFileService;

    @InjectMocks
    private ResearchInfrastructureRelationServiceImpl researchInfrastructureRelationService;

    private static ResearchInfrastructure researchInfrastructure(Integer id,
                                                                 ResearchInfrastructureKind kind) {
        var researchInfrastructure = new ResearchInfrastructure();
        researchInfrastructure.setId(id);
        researchInfrastructure.setKind(kind);
        return researchInfrastructure;
    }

    private static ResearchInfrastructureRelationDTO dto(ResearchInfrastructureRelationType type,
                                                         ResearchInfrastructure target) {
        var dto = new ResearchInfrastructureRelationDTO();
        dto.setRelationType(type);
        dto.setTargetResearchInfrastructureId(target.getId());
        return dto;
    }

    private static ResearchInfrastructureRelation partOf(Integer id, ResearchInfrastructure source,
                                                         ResearchInfrastructure target) {
        var relation = new ResearchInfrastructureRelation();
        relation.setId(id);
        relation.setRelationType(ResearchInfrastructureRelationType.PART_OF);
        relation.setSourceResearchInfrastructure(source);
        relation.setTargetResearchInfrastructure(target);
        return relation;
    }

    private static DocumentFile file(Integer id) {
        var file = new DocumentFile();
        file.setId(id);
        file.setServerFilename("file-" + id);
        return file;
    }

    private void mockFindOne(ResearchInfrastructure... researchInfrastructures) {
        for (var researchInfrastructure : researchInfrastructures) {
            when(researchInfrastructureService.findOne(researchInfrastructure.getId()))
                .thenReturn(researchInfrastructure);
        }
    }

    private void assertRejected(String message, ResearchInfrastructure source,
                                ResearchInfrastructureRelationDTO dto) {
        var exception = assertThrows(ValidationException.class,
            () -> researchInfrastructureRelationService.addRelation(source.getId(), dto));

        assertEquals(message, exception.getMessage());
        verify(researchInfrastructureRelationRepository, never()).save(any());
    }

    @Test
    void shouldAddApprovedRelation() {
        mockFindOne(microscope, analysis);
        when(researchInfrastructureRelationRepository.save(any())).thenAnswer(invocation -> {
            ResearchInfrastructureRelation relation = invocation.getArgument(0);
            assertEquals(ApproveStatus.APPROVED, relation.getApproveStatus());
            return relation;
        });

        var added = researchInfrastructureRelationService.addRelation(1,
            dto(ResearchInfrastructureRelationType.USED_TO_PROVIDE, analysis));

        assertFalse(added.isIncoming());
        assertEquals(4, added.getRelatedResearchInfrastructureId());
        assertEquals(ResearchInfrastructureKind.SERVICE,
            added.getRelatedResearchInfrastructureKind());
    }

    @Test
    void shouldRejectRelationToItself() {
        mockFindOne(microscope);

        assertRejected("researchInfrastructureRelationSelfLinkMessage", microscope,
            dto(ResearchInfrastructureRelationType.RELATED_TO, microscope));
    }

    @Test
    void shouldRejectKindsNotAllowedForRelationType() {
        mockFindOne(microscope, detector);

        assertRejected("researchInfrastructureRelationKindNotAllowedMessage", microscope,
            dto(ResearchInfrastructureRelationType.USED_TO_PROVIDE, detector));
    }

    @Test
    void shouldRejectEndBeforeStart() {
        mockFindOne(microscope, detector);
        var dto = dto(ResearchInfrastructureRelationType.RELATED_TO, detector);
        dto.setDateFrom(new FlexibleDateDTO(2024, 5, null, null));
        dto.setDateTo(new FlexibleDateDTO(2024, 3, null, null));

        assertThrows(DateRangeException.class,
            () -> researchInfrastructureRelationService.addRelation(1, dto));
    }

    @Test
    void shouldRejectDirectPartOfCycle() {
        mockFindOne(microscope, detector);
        when(researchInfrastructureRelationRepository.findPartOfRelationsBySourceIds(Set.of(2)))
            .thenReturn(List.of(partOf(10, detector, microscope)));

        assertRejected("researchInfrastructureRelationCycleMessage", microscope,
            dto(ResearchInfrastructureRelationType.PART_OF, detector));
    }

    @Test
    void shouldRejectIndirectPartOfCycle() {
        mockFindOne(microscope, sensor);
        when(researchInfrastructureRelationRepository.findPartOfRelationsBySourceIds(Set.of(3)))
            .thenReturn(List.of(partOf(11, sensor, detector)));
        when(researchInfrastructureRelationRepository.findPartOfRelationsBySourceIds(Set.of(2)))
            .thenReturn(List.of(partOf(10, detector, microscope)));

        assertRejected("researchInfrastructureRelationCycleMessage", microscope,
            dto(ResearchInfrastructureRelationType.PART_OF, sensor));
    }

    @Test
    void shouldChangeTargetOfPartOfRelation() {
        var updated = partOf(10, microscope, detector);
        mockFindOne(sensor);
        when(researchInfrastructureRelationRepository.findById(10))
            .thenReturn(Optional.of(updated));
        when(researchInfrastructureRelationRepository.findPartOfRelationsBySourceIds(Set.of(3)))
            .thenReturn(List.of(partOf(11, sensor, detector)));
        when(researchInfrastructureRelationRepository.findPartOfRelationsBySourceIds(Set.of(2)))
            .thenReturn(List.of());

        researchInfrastructureRelationService.updateRelation(1, 10,
            dto(ResearchInfrastructureRelationType.PART_OF, sensor));

        assertEquals(sensor, updated.getTargetResearchInfrastructure());
        verify(researchInfrastructureRelationRepository).save(updated);
    }

    @Test
    void shouldRejectChangingRelationFromTargetSide() {
        when(researchInfrastructureRelationRepository.findById(10))
            .thenReturn(Optional.of(partOf(10, microscope, detector)));

        assertThrows(NotFoundException.class,
            () -> researchInfrastructureRelationService.updateRelation(2, 10,
                dto(ResearchInfrastructureRelationType.PART_OF, sensor)));
        assertThrows(NotFoundException.class,
            () -> researchInfrastructureRelationService.deleteRelation(2, 10));
        verify(researchInfrastructureRelationRepository, never()).save(any());
    }

    @Test
    void shouldReadRelationFromBothSides() {
        var relation = partOf(10, microscope, detector);
        when(researchInfrastructureRelationRepository.findAllByResearchInfrastructureId(any()))
            .thenReturn(List.of(relation));

        var fromSource = researchInfrastructureRelationService.readRelations(1).getFirst();
        var fromTarget = researchInfrastructureRelationService.readRelations(2).getFirst();

        assertFalse(fromSource.isIncoming());
        assertEquals(2, fromSource.getRelatedResearchInfrastructureId());
        assertTrue(fromTarget.isIncoming());
        assertEquals(1, fromTarget.getRelatedResearchInfrastructureId());
    }

    @Test
    void shouldAddProof() {
        var relation = partOf(10, microscope, detector);
        var proof = new DocumentFileDTO();
        var documentFile = file(5);
        when(researchInfrastructureRelationRepository.findById(10))
            .thenReturn(Optional.of(relation));
        when(documentFileService.saveNewDocument(proof, false)).thenReturn(documentFile);

        var response = researchInfrastructureRelationService.addProof(1, 10, proof);

        assertEquals(5, response.getId());
        assertEquals(Set.of(documentFile), relation.getProofs());
    }

    @Test
    void shouldDeleteProof() {
        var relation = partOf(10, microscope, detector);
        relation.getProofs().add(file(5));
        when(researchInfrastructureRelationRepository.findById(10))
            .thenReturn(Optional.of(relation));

        researchInfrastructureRelationService.deleteProof(1, 10, 5);

        assertEquals(Set.of(), relation.getProofs());
        verify(documentFileService).deleteDocumentFile("file-5");
    }

    @Test
    void shouldRejectChangingProofOfAnotherRelation() {
        var relation = partOf(10, microscope, detector);
        relation.getProofs().add(file(5));
        when(researchInfrastructureRelationRepository.findById(10))
            .thenReturn(Optional.of(relation));
        var proof = new DocumentFileDTO();
        proof.setId(6);

        assertThrows(NotFoundException.class,
            () -> researchInfrastructureRelationService.updateProof(1, 10, proof));
        assertThrows(NotFoundException.class,
            () -> researchInfrastructureRelationService.deleteProof(1, 10, 6));
        verify(documentFileService, never()).editDocumentFile(any(), any());
        verify(documentFileService, never()).deleteDocumentFile(any());
    }

    @Test
    void shouldRejectChangingProofsFromTargetSide() {
        when(researchInfrastructureRelationRepository.findById(10))
            .thenReturn(Optional.of(partOf(10, microscope, detector)));

        assertThrows(NotFoundException.class, () -> researchInfrastructureRelationService
            .addProof(2, 10, new DocumentFileDTO()));
        verify(documentFileService, never()).saveNewDocument(any(), any());
    }

    @ParameterizedTest
    @CsvSource({
        "PART_OF, SERVICE, FACILITY, true",
        "USED_TO_PROVIDE, EQUIPMENT, SERVICE, true",
        "USED_TO_PROVIDE, FACILITY, SERVICE, true",
        "USED_TO_PROVIDE, SERVICE, SERVICE, false",
        "USED_TO_PROVIDE, EQUIPMENT, FACILITY, false",
        "PROVIDES_ACCESS_TO, SERVICE, EQUIPMENT, true",
        "PROVIDES_ACCESS_TO, EQUIPMENT, SERVICE, false",
        "REPLACES, EQUIPMENT, FACILITY, true",
        "RELATED_TO, SERVICE, EQUIPMENT, true"
    })
    void shouldAllowRelationTypeOnlyForCompatibleKinds(ResearchInfrastructureRelationType type,
                                                       ResearchInfrastructureKind source,
                                                       ResearchInfrastructureKind target,
                                                       boolean allowed) {
        assertEquals(allowed, type.allows(source, target));
    }
}
