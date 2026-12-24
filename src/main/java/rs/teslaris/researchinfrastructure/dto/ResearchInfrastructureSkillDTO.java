package rs.teslaris.researchinfrastructure.dto;

import jakarta.validation.constraints.NotNull;
import java.util.ArrayList;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import rs.teslaris.core.dto.commontypes.MultilingualContentDTO;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructureKind;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructureSkillLevel;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructureSkillType;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ResearchInfrastructureSkillDTO {

    private Integer id;

    private Integer personId;

    @NotNull(message = "You have to provide a skill type.")
    private ResearchInfrastructureSkillType skillType;

    @NotNull(message = "You have to provide a skill level.")
    private ResearchInfrastructureSkillLevel skillLevel;

    private Integer researchInfrastructureId;

    private List<MultilingualContentDTO> researchInfrastructureName = new ArrayList<>();

    private ResearchInfrastructureKind researchInfrastructureKind;

    private Integer researchInfrastructureTypeId;

    private List<MultilingualContentDTO> researchInfrastructureTypeName = new ArrayList<>();

    private List<MultilingualContentDTO> description = new ArrayList<>();
}
