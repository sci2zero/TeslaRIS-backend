package rs.teslaris.project.converter.project;

import java.util.Objects;
import rs.teslaris.core.converter.commontypes.FlexibleDateConverter;
import rs.teslaris.core.converter.commontypes.MultilingualContentConverter;
import rs.teslaris.core.converter.document.DocumentFileConverter;
import rs.teslaris.core.dto.project.ProjectResearchInfrastructureDTO;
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
        dto.setProofs(link.getProofs().stream().map(DocumentFileConverter::toDTO).toList());

        return dto;
    }
}
