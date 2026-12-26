package rs.teslaris.researchinfrastructure.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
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
import org.springframework.data.domain.PageImpl;
import rs.teslaris.core.dto.document.DocumentFileDTO;
import rs.teslaris.core.indexmodel.DocumentPublicationIndex;
import rs.teslaris.core.indexrepository.DocumentPublicationIndexRepository;
import rs.teslaris.core.model.commontypes.ApproveStatus;
import rs.teslaris.core.model.document.DocumentFile;
import rs.teslaris.core.model.document.GeneticMaterial;
import rs.teslaris.core.service.interfaces.commontypes.MultilingualContentService;
import rs.teslaris.core.service.interfaces.document.DocumentFileService;
import rs.teslaris.core.service.interfaces.document.DocumentPublicationService;
import rs.teslaris.core.util.exceptionhandling.exception.NotFoundException;
import rs.teslaris.researchinfrastructure.dto.ResearchInfrastructureDocumentDTO;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructure;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructureDocument;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructureDocumentType;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructureKind;
import rs.teslaris.researchinfrastructure.repository.ResearchInfrastructureDocumentRepository;
import rs.teslaris.researchinfrastructure.service.impl.ResearchInfrastructureDocumentServiceImpl;
import rs.teslaris.researchinfrastructure.service.interfaces.ResearchInfrastructureService;

@ExtendWith(MockitoExtension.class)
public class ResearchInfrastructureDocumentServiceTest {

    @Mock
    private ResearchInfrastructureDocumentRepository researchInfrastructureDocumentRepository;

    @Mock
    private ResearchInfrastructureService researchInfrastructureService;

    @Mock
    private DocumentPublicationService documentPublicationService;

    @Mock
    private DocumentPublicationIndexRepository documentPublicationIndexRepository;

    @Mock
    private MultilingualContentService multilingualContentService;

    @Mock
    private DocumentFileService documentFileService;

    @InjectMocks
    private ResearchInfrastructureDocumentServiceImpl researchInfrastructureDocumentService;

    private static GeneticMaterial document(Integer id) {
        var document = new GeneticMaterial();
        document.setId(id);
        return document;
    }

    // Link 10 between research infrastructure 1 and document 7, with proof 5.
    private static ResearchInfrastructureDocument link() {
        var researchInfrastructure = new ResearchInfrastructure();
        researchInfrastructure.setId(1);
        researchInfrastructure.setKind(ResearchInfrastructureKind.EQUIPMENT);
        var proof = new DocumentFile();
        proof.setId(5);
        proof.setServerFilename("file-5");

        var link = new ResearchInfrastructureDocument();
        link.setId(10);
        link.setResearchInfrastructure(researchInfrastructure);
        link.setDocument(document(7));
        link.setRelationType(ResearchInfrastructureDocumentType.USED_IN_RESEARCH);
        link.getProofs().add(proof);
        return link;
    }

    private static ResearchInfrastructureDocumentDTO dto(Integer documentId) {
        var dto = new ResearchInfrastructureDocumentDTO();
        dto.setDocumentId(documentId);
        dto.setRelationType(ResearchInfrastructureDocumentType.GENERATED);
        return dto;
    }

    private void mockIndex(Integer documentId) {
        var index = new DocumentPublicationIndex();
        index.setDatabaseId(documentId);
        index.setTitleSr("Genetički materijal");
        index.setTitleOther("Genetic material");
        index.setType("GENETIC_MATERIAL");
        when(documentPublicationIndexRepository.findDocumentPublicationIndexByDatabaseIdIn(
            eq(List.of(documentId)), any())).thenReturn(new PageImpl<>(List.of(index)));
    }

    @Test
    void shouldReadDocumentsWithTitleAndTypeFromIndex() {
        when(researchInfrastructureDocumentRepository.findAllByResearchInfrastructureId(1))
            .thenReturn(List.of(link()));
        mockIndex(7);

        var document = researchInfrastructureDocumentService.readDocuments(1).getFirst();

        assertEquals(7, document.getDocumentId());
        assertEquals("Genetic material", document.getDocumentTitleOther());
        assertEquals("GENETIC_MATERIAL", document.getDocumentType());
        assertEquals(1, document.getProofs().size());
    }

    @Test
    void shouldAddApprovedDocument() {
        when(researchInfrastructureService.findOne(1)).thenReturn(new ResearchInfrastructure());
        when(documentPublicationService.findOne(7)).thenReturn(document(7));
        when(researchInfrastructureDocumentRepository.save(any())).thenAnswer(invocation -> {
            ResearchInfrastructureDocument document = invocation.getArgument(0);
            assertEquals(ApproveStatus.APPROVED, document.getApproveStatus());
            return document;
        });
        mockIndex(7);

        var added = researchInfrastructureDocumentService.addDocument(1, dto(7));

        assertEquals(ResearchInfrastructureDocumentType.GENERATED, added.getRelationType());
        assertEquals("Genetic material", added.getDocumentTitleOther());
    }

    @Test
    void shouldUpdateDocument() {
        var link = link();
        when(researchInfrastructureDocumentRepository.findById(10)).thenReturn(Optional.of(link));
        when(documentPublicationService.findOne(8)).thenReturn(document(8));

        researchInfrastructureDocumentService.updateDocument(1, 10, dto(8));

        assertEquals(8, link.getDocument().getId());
        assertEquals(ResearchInfrastructureDocumentType.GENERATED, link.getRelationType());
        verify(researchInfrastructureDocumentRepository).save(link);
    }

    @Test
    void shouldRejectChangingDocumentOfAnotherResearchInfrastructure() {
        when(researchInfrastructureDocumentRepository.findById(10))
            .thenReturn(Optional.of(link()));

        assertThrows(NotFoundException.class,
            () -> researchInfrastructureDocumentService.updateDocument(2, 10, dto(7)));
        assertThrows(NotFoundException.class,
            () -> researchInfrastructureDocumentService.deleteDocument(2, 10));
        assertThrows(NotFoundException.class,
            () -> researchInfrastructureDocumentService.deleteProof(2, 10, 5));
        verify(researchInfrastructureDocumentRepository, never()).save(any());
    }

    @Test
    void shouldAddProof() {
        var link = link();
        var proof = new DocumentFileDTO();
        var documentFile = new DocumentFile();
        documentFile.setId(6);
        when(researchInfrastructureDocumentRepository.findById(10)).thenReturn(Optional.of(link));
        when(documentFileService.saveNewDocument(proof, false)).thenReturn(documentFile);

        assertEquals(6, researchInfrastructureDocumentService.addProof(1, 10, proof).getId());
        assertEquals(2, link.getProofs().size());
    }

    @Test
    void shouldDeleteProof() {
        var link = link();
        when(researchInfrastructureDocumentRepository.findById(10)).thenReturn(Optional.of(link));

        researchInfrastructureDocumentService.deleteProof(1, 10, 5);

        assertEquals(Set.of(), link.getProofs());
        verify(documentFileService).deleteDocumentFile("file-5");
    }

    @Test
    void shouldRejectChangingProofOfAnotherDocument() {
        when(researchInfrastructureDocumentRepository.findById(10))
            .thenReturn(Optional.of(link()));
        var proof = new DocumentFileDTO();
        proof.setId(6);

        assertThrows(NotFoundException.class,
            () -> researchInfrastructureDocumentService.updateProof(1, 10, proof));
        verify(documentFileService, never()).editDocumentFile(any(), any());
    }

    @Test
    void shouldReadForDocumentWithResearchInfrastructure() {
        when(researchInfrastructureDocumentRepository.findAllByDocumentId(7))
            .thenReturn(List.of(link()));

        var link = researchInfrastructureDocumentService.readForDocument(7).getFirst();

        assertEquals(1, link.getResearchInfrastructureId());
        assertEquals(ResearchInfrastructureKind.EQUIPMENT, link.getResearchInfrastructureKind());
    }

    @Test
    void shouldAddForDocumentWithDocumentFromPath() {
        var dto = dto(99);
        dto.setResearchInfrastructureId(1);
        when(researchInfrastructureService.findOne(1)).thenReturn(new ResearchInfrastructure());
        when(documentPublicationService.findOne(7)).thenReturn(document(7));
        when(researchInfrastructureDocumentRepository.save(any()))
            .thenAnswer(invocation -> invocation.getArgument(0));
        mockIndex(7);

        var added = researchInfrastructureDocumentService.addForDocument(7, dto);

        assertEquals(7, added.getDocumentId());
    }

    @Test
    void shouldRejectAddingForDocumentWithoutResearchInfrastructure() {
        assertThrows(ValidationException.class,
            () -> researchInfrastructureDocumentService.addForDocument(7, dto(7)));
        verify(researchInfrastructureDocumentRepository, never()).save(any());
    }

    @Test
    void shouldUpdateForDocumentWithAnotherResearchInfrastructure() {
        var link = link();
        var other = new ResearchInfrastructure();
        other.setId(2);
        var dto = dto(7);
        dto.setResearchInfrastructureId(2);
        when(researchInfrastructureDocumentRepository.findById(10)).thenReturn(Optional.of(link));
        when(researchInfrastructureService.findOne(2)).thenReturn(other);
        when(documentPublicationService.findOne(7)).thenReturn(document(7));

        researchInfrastructureDocumentService.updateForDocument(7, 10, dto);

        assertEquals(2, link.getResearchInfrastructure().getId());
        verify(researchInfrastructureDocumentRepository).save(link);
    }

    @Test
    void shouldRejectChangingLinkOfAnotherDocument() {
        when(researchInfrastructureDocumentRepository.findById(10))
            .thenReturn(Optional.of(link()));
        var dto = dto(8);
        dto.setResearchInfrastructureId(1);

        assertThrows(NotFoundException.class,
            () -> researchInfrastructureDocumentService.updateForDocument(8, 10, dto));
        assertThrows(NotFoundException.class,
            () -> researchInfrastructureDocumentService.deleteForDocument(8, 10));
        verify(researchInfrastructureDocumentRepository, never()).save(any());
    }
}
