package rs.teslaris.researchinfrastructure.converter;

import java.util.Objects;
import rs.teslaris.core.converter.commontypes.MultilingualContentConverter;
import rs.teslaris.researchinfrastructure.dto.ResearchInfrastructureTypeNodeDTO;
import rs.teslaris.researchinfrastructure.dto.ResearchInfrastructureTypeResponseDTO;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructureType;

public class ResearchInfrastructureTypeConverter {

    public static ResearchInfrastructureTypeResponseDTO toResponseDTO(
        ResearchInfrastructureType type) {
        var dto = new ResearchInfrastructureTypeResponseDTO();
        dto.setId(type.getId());
        dto.setCode(type.getCode());
        dto.setName(MultilingualContentConverter.getMultilingualContentDTO(type.getName()));
        dto.setDescription(
            MultilingualContentConverter.getMultilingualContentDTO(type.getDescription()));
        dto.setSchemeName(type.getSchemeName());
        dto.setUri(type.getUri());
        dto.setKind(type.getKind());

        var superType = type.getSuperResearchInfrastructureType();
        if (Objects.nonNull(superType)) {
            dto.setSuperResearchInfrastructureTypeId(superType.getId());
            dto.setSuperResearchInfrastructureTypeName(
                MultilingualContentConverter.getMultilingualContentDTO(superType.getName()));
        }

        return dto;
    }

    public static ResearchInfrastructureTypeNodeDTO toNodeDTO(ResearchInfrastructureType type) {
        return new ResearchInfrastructureTypeNodeDTO(type.getId(),
            MultilingualContentConverter.getMultilingualContentDTO(type.getName()));
    }
}
