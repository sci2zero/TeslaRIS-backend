package rs.teslaris.project.converter.project;

import java.util.Objects;
import rs.teslaris.core.converter.commontypes.FlexibleDateConverter;
import rs.teslaris.core.converter.commontypes.MultilingualContentConverter;
import rs.teslaris.core.converter.document.DocumentFileConverter;
import rs.teslaris.core.dto.funding.FundingPartDTO;
import rs.teslaris.core.dto.project.ProjectResearchInfrastructureDTO;
import rs.teslaris.project.converter.funding.FundingPartConverter;
import rs.teslaris.project.model.project.ProjectResearchInfrastructure;

public class ProjectResearchInfrastructureConverter {

    public static ProjectResearchInfrastructureDTO toDTO(ProjectResearchInfrastructure link) {
        var dto = new ProjectResearchInfrastructureDTO();

        dto.setId(link.getId());
        dto.setResearchInfrastructureId(link.getResearchInfrastructureId());

        if (Objects.nonNull(link.getProject())) {
            dto.setProjectId(link.getProject().getId());
            dto.setProjectName(
                MultilingualContentConverter.getMultilingualContentDTO(
                    link.getProject().getName()));
        }

        dto.setRelationType(link.getRelationType());
        dto.setDateFrom(FlexibleDateConverter.toDTO(link.getDateFrom()));
        dto.setDateTo(FlexibleDateConverter.toDTO(link.getDateTo()));
        dto.setRelationDescription(
            MultilingualContentConverter.getMultilingualContentDTO(
                link.getRelationDescription()));
        if (Objects.nonNull(link.getProvidedBy())) {
            dto.setProvidedById(link.getProvidedBy().getId());
            dto.setProvidedByName(
                MultilingualContentConverter.getMultilingualContentDTO(
                    link.getProvidedBy().getName()));
        }

        dto.setFundingParts(
            link.getFundingParts().stream().map(FundingPartConverter::toDTO).toList());
        dto.setFundingPartIds(dto.getFundingParts().stream().map(FundingPartDTO::getId).toList());
        dto.setProofs(link.getProofs().stream().map(DocumentFileConverter::toDTO).toList());

        return dto;
    }
}
