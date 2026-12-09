package rs.teslaris.researchinfrastructure.dto;

import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import rs.teslaris.core.dto.commontypes.MultilingualContentDTO;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ResearchInfrastructureTypeNodeDTO {

    private Integer id;

    private List<MultilingualContentDTO> name;
}
