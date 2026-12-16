package rs.teslaris.researchinfrastructure.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.util.ArrayList;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import rs.teslaris.core.dto.commontypes.MultilingualContentDTO;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructureKind;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ResearchInfrastructureTypeDTO {

    private Integer id;

    @NotBlank(message = "You have to provide a type code.")
    private String code;

    @Valid
    @NotNull(message = "You have to provide a type name.")
    @NotEmpty(message = "You have to provide a type name.")
    private List<MultilingualContentDTO> name;

    @Valid
    private List<MultilingualContentDTO> description = new ArrayList<>();

    private String schemeName;

    private String uri;

    @NotNull(message = "You have to provide a kind.")
    private ResearchInfrastructureKind kind;

    @Positive(message = "Super type ID must be a positive number.")
    private Integer superResearchInfrastructureTypeId;
}
