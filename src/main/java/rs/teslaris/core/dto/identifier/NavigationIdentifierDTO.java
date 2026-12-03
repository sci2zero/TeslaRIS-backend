package rs.teslaris.core.dto.identifier;

import java.util.Set;
import rs.teslaris.core.model.commontypes.ApplicableEntityType;

public record NavigationIdentifierDTO(String code, String title, String urlTemplate,
                                      Set<ApplicableEntityType> applicableTypes) {
}
