package rs.teslaris.core.applicationevent;

import java.util.List;
import rs.teslaris.core.model.commontypes.ApplicableEntityType;

public record PushNavigationIdentifiersEvent(String identifierCode, List<Entry> entries) {

    public record Entry(ApplicableEntityType entityType, Integer databaseId, String value,
                        boolean removed) {
    }
}
