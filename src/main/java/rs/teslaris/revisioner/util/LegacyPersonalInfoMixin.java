package rs.teslaris.revisioner.util;

import com.fasterxml.jackson.annotation.JsonAlias;
import rs.teslaris.core.dto.commontypes.FlexibleDateDTO;

public abstract class LegacyPersonalInfoMixin {

    @JsonAlias("localBirthDate")
    private FlexibleDateDTO birthDate;
}
