package rs.teslaris.exporter.util.push;

import java.util.EnumSet;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Collectors;
import rs.teslaris.core.dto.identifier.NavigationIdentifierDTO;
import rs.teslaris.core.model.commontypes.ApplicableEntityType;
import rs.teslaris.exporter.model.push.PushEntityType;
import rs.teslaris.exporter.util.PushTargetsConfigurationLoader.PushTarget;

// The push and the start of the application describe the identifier in the same way.
public class NavigationIdentifiers {

    private NavigationIdentifiers() {
    }

    public static NavigationIdentifierDTO describe(PushTarget target) {
        return new NavigationIdentifierDTO(target.navigationIdentifierCode(),
            target.profile().toUpperCase(Locale.ROOT), target.navigationUrlTemplate(),
            applicableTypes(target));
    }

    private static EnumSet<ApplicableEntityType> applicableTypes(PushTarget target) {
        return target.entityTypes().stream()
            .map(PushEntityType::fromCode)
            .flatMap(Optional::stream)
            .flatMap(type -> type.groups().stream())
            .map(group -> group.stateType().applicableEntityType())
            .flatMap(Optional::stream)
            .collect(Collectors.toCollection(
                () -> EnumSet.noneOf(ApplicableEntityType.class)));
    }
}
