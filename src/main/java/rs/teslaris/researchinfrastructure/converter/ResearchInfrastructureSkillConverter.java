package rs.teslaris.researchinfrastructure.converter;

import java.util.Objects;
import rs.teslaris.core.converter.commontypes.MultilingualContentConverter;
import rs.teslaris.researchinfrastructure.dto.ResearchInfrastructureSkillDTO;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructureSkill;

public class ResearchInfrastructureSkillConverter {

    public static ResearchInfrastructureSkillDTO toDTO(ResearchInfrastructureSkill skill) {
        var dto = new ResearchInfrastructureSkillDTO();
        dto.setId(skill.getId());
        dto.setPersonId(skill.getPerson().getId());
        dto.setSkillType(skill.getSkillType());
        dto.setSkillLevel(skill.getSkillLevel());
        dto.setDescription(
            MultilingualContentConverter.getMultilingualContentDTO(skill.getDescription()));

        var researchInfrastructure = skill.getResearchInfrastructure();
        if (Objects.nonNull(researchInfrastructure)) {
            dto.setResearchInfrastructureId(researchInfrastructure.getId());
            dto.setResearchInfrastructureName(MultilingualContentConverter
                .getMultilingualContentDTO(researchInfrastructure.getName()));
            dto.setResearchInfrastructureKind(researchInfrastructure.getKind());
        }

        var type = skill.getResearchInfrastructureType();
        if (Objects.nonNull(type)) {
            dto.setResearchInfrastructureTypeId(type.getId());
            dto.setResearchInfrastructureTypeName(
                MultilingualContentConverter.getMultilingualContentDTO(type.getName()));
        }

        return dto;
    }
}
