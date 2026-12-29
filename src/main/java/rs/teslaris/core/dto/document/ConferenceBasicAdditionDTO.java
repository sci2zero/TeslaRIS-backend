package rs.teslaris.core.dto.document;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import rs.teslaris.core.annotation.ValidDateRange;
import rs.teslaris.core.dto.commontypes.FlexibleDateDTO;
import rs.teslaris.core.dto.commontypes.MultilingualContentDTO;

@ValidDateRange(from = "dateFrom", to = "dateTo")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ConferenceBasicAdditionDTO {

    private Integer id;

    @Valid
    @NotNull(message = "You have to provide conference name.")
    private List<MultilingualContentDTO> name;

    @NotNull(message = "You have to provide at least a year when this conference took place.")
    @Valid
    private FlexibleDateDTO dateFrom;

    @Valid
    private FlexibleDateDTO dateTo;
}
