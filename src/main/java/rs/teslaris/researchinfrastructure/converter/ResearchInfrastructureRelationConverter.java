package rs.teslaris.researchinfrastructure.converter;

import rs.teslaris.core.converter.commontypes.FlexibleDateConverter;
import rs.teslaris.core.converter.commontypes.MultilingualContentConverter;
import rs.teslaris.core.converter.document.DocumentFileConverter;
import rs.teslaris.researchinfrastructure.dto.ResearchInfrastructureRelationResponseDTO;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructureRelation;

public class ResearchInfrastructureRelationConverter {

    public static ResearchInfrastructureRelationResponseDTO toResponseDTO(
        ResearchInfrastructureRelation relation, Integer researchInfrastructureId) {
        var incoming = relation.getTargetResearchInfrastructure().getId()
            .equals(researchInfrastructureId);
        var related = incoming ? relation.getSourceResearchInfrastructure() :
            relation.getTargetResearchInfrastructure();

        return new ResearchInfrastructureRelationResponseDTO(
            relation.getId(),
            relation.getRelationType(),
            incoming,
            related.getId(),
            MultilingualContentConverter.getMultilingualContentDTO(related.getName()),
            related.getKind(),
            FlexibleDateConverter.toDTO(relation.getDateFrom()),
            FlexibleDateConverter.toDTO(relation.getDateTo()),
            MultilingualContentConverter.getMultilingualContentDTO(
                relation.getRelationDescription()),
            relation.getProofs().stream().map(DocumentFileConverter::toDTO).toList());
    }
}
