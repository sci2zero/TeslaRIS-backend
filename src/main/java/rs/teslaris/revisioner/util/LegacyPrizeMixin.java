package rs.teslaris.revisioner.util;

import com.fasterxml.jackson.annotation.JsonAlias;
import rs.teslaris.core.dto.commontypes.FlexibleDateDTO;

public abstract class LegacyPrizeMixin {

    @JsonAlias("date")
    private FlexibleDateDTO dateFrom;

    @JsonAlias("endDate")
    private FlexibleDateDTO dateTo;
}
