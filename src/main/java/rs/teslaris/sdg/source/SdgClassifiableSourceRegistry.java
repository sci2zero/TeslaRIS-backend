package rs.teslaris.sdg.source;

import java.util.Collection;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import org.springframework.stereotype.Component;
import rs.teslaris.core.model.commontypes.SdgClassificationTarget;
import rs.teslaris.core.sdg.SdgClassifiableSource;

@Component
public class SdgClassifiableSourceRegistry {

    private final Map<SdgClassificationTarget, SdgClassifiableSource> sources =
        new EnumMap<>(SdgClassificationTarget.class);


    public SdgClassifiableSourceRegistry(List<SdgClassifiableSource> sources) {
        sources.forEach(source -> {
            var previous = this.sources.put(source.target(), source);
            if (Objects.nonNull(previous)) {
                throw new IllegalStateException(
                    "More than one SDG classifiable source for " + source.target() + ".");
            }
        });
    }

    public Optional<SdgClassifiableSource> find(SdgClassificationTarget target) {
        return Optional.ofNullable(sources.get(target));
    }

    public List<SdgClassifiableSource> inRunOrder() {
        return sources.values().stream()
            .sorted(Comparator.comparing(SdgClassifiableSource::target))
            .toList();
    }

    public List<SdgClassifiableSource> inRunOrder(Collection<SdgClassificationTarget> targets) {
        return inRunOrder().stream()
            .filter(source -> targets.contains(source.target()))
            .toList();
    }
}
