package rs.teslaris.core.sdg;

import rs.teslaris.core.model.commontypes.SdgClassificationTarget;

public record SdgTextChangedEvent(SdgClassificationTarget target, SdgClassifiable entity) {
}
