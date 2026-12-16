package rs.teslaris.researchinfrastructure.converter;

import rs.teslaris.core.converter.commontypes.FlexibleDateConverter;
import rs.teslaris.core.converter.commontypes.GeoLocationConverter;
import rs.teslaris.core.converter.commontypes.MultilingualContentConverter;
import rs.teslaris.core.converter.document.DocumentFileConverter;
import rs.teslaris.researchinfrastructure.dto.ResearchInfrastructureResponseDTO;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructure;

public class ResearchInfrastructureConverter {

    public static ResearchInfrastructureResponseDTO toResponseDTO(
        ResearchInfrastructure researchInfrastructure) {
        var dto = new ResearchInfrastructureResponseDTO();

        dto.setId(researchInfrastructure.getId());
        dto.setInternalIdentifiers(researchInfrastructure.getInternalIdentifiers());
        dto.setOldIds(researchInfrastructure.getOldIds());
        dto.setMergedIds(researchInfrastructure.getMergedIds());

        dto.setName(MultilingualContentConverter.getMultilingualContentDTO(
            researchInfrastructure.getName()));
        dto.setNameAbbreviation(MultilingualContentConverter.getMultilingualContentDTO(
            researchInfrastructure.getNameAbbreviation()));
        dto.setDescription(MultilingualContentConverter.getMultilingualContentDTO(
            researchInfrastructure.getDescription()));
        dto.setKeywords(MultilingualContentConverter.getMultilingualContentDTO(
            researchInfrastructure.getKeywords()));

        researchInfrastructure.getResearchAreas().forEach(researchArea ->
            dto.getResearchAreasId().add(researchArea.getId()));

        dto.setUris(researchInfrastructure.getUris());
        dto.setKind(researchInfrastructure.getKind());

        researchInfrastructure.getTypes().forEach(type -> {
            dto.getTypeIds().add(type.getId());
            dto.getTypes().add(ResearchInfrastructureTypeConverter.toNodeDTO(type));
        });

        dto.setApproveStatus(researchInfrastructure.getApproveStatus());

        researchInfrastructure.getLocations().forEach(location ->
            dto.getLocations().add(GeoLocationConverter.toDTO(location)));

        dto.setAccessInformation(MultilingualContentConverter.getMultilingualContentDTO(
            researchInfrastructure.getAccessInformation()));

        researchInfrastructure.getFiles().forEach(file ->
            dto.getFiles().add(DocumentFileConverter.toDTO(file)));

        dto.setManufacturerNames(researchInfrastructure.getManufacturerNames());
        dto.setModelName(researchInfrastructure.getModelName());
        dto.setModelDescription(MultilingualContentConverter.getMultilingualContentDTO(
            researchInfrastructure.getModelDescription()));
        dto.setMeasuredVariables(MultilingualContentConverter.getMultilingualContentDTO(
            researchInfrastructure.getMeasuredVariables()));
        dto.setDateCommissioned(
            FlexibleDateConverter.toDTO(researchInfrastructure.getDateCommissioned()));
        dto.setDateDecommissioned(
            FlexibleDateConverter.toDTO(researchInfrastructure.getDateDecommissioned()));

        return dto;
    }
}
