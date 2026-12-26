package rs.teslaris.researchinfrastructure.converter;

import rs.teslaris.core.converter.commontypes.MultilingualContentConverter;
import rs.teslaris.core.converter.document.DocumentFileConverter;
import rs.teslaris.researchinfrastructure.dto.ResearchInfrastructureDocumentResponseDTO;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructureDocument;

public class ResearchInfrastructureDocumentConverter {

    // Title and type of the document come from the index, see the service.
    public static ResearchInfrastructureDocumentResponseDTO toResponseDTO(
        ResearchInfrastructureDocument researchInfrastructureDocument) {
        var dto = new ResearchInfrastructureDocumentResponseDTO();
        dto.setId(researchInfrastructureDocument.getId());
        var researchInfrastructure = researchInfrastructureDocument.getResearchInfrastructure();
        dto.setResearchInfrastructureId(researchInfrastructure.getId());
        dto.setResearchInfrastructureName(
            MultilingualContentConverter.getMultilingualContentDTO(
                researchInfrastructure.getName()));
        dto.setResearchInfrastructureKind(researchInfrastructure.getKind());
        dto.setDocumentId(researchInfrastructureDocument.getDocument().getId());
        dto.setRelationType(researchInfrastructureDocument.getRelationType());
        dto.setRelationDescription(MultilingualContentConverter.getMultilingualContentDTO(
            researchInfrastructureDocument.getRelationDescription()));
        dto.setProofs(researchInfrastructureDocument.getProofs().stream()
            .map(DocumentFileConverter::toDTO).toList());

        return dto;
    }
}
