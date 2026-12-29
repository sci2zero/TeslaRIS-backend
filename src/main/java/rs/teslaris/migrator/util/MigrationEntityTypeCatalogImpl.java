package rs.teslaris.migrator.util;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;
import rs.teslaris.core.util.migration.MigrationEntityTypeCatalog;

@Component
public class MigrationEntityTypeCatalogImpl implements MigrationEntityTypeCatalog {

    private static final Set<String> TYPE_NAMES =
        Arrays.stream(MigrationEntityType.values())
            .map(Enum::name)
            .collect(Collectors.toUnmodifiableSet());


    @Override
    public Set<String> typeNames() {
        return TYPE_NAMES;
    }
}
