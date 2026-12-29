package rs.teslaris.core.sdg;

import java.util.Objects;
import org.springframework.context.ApplicationEventPublisher;
import rs.teslaris.core.model.commontypes.SdgClassificationTarget;

public final class SdgTextChanges {

    private SdgTextChanges() {
    }

    public static void onSave(ApplicationEventPublisher applicationEventPublisher,
                              SdgClassificationTarget target, SdgClassifiable entity,
                              SdgClassificationText before, SdgClassificationText after) {
        if (Objects.isNull(entity) || Objects.isNull(after) || after.equals(before)) {
            return;
        }

        if (SdgAutoUpdateScope.isActive()) {
            entity.setSdgs(null);
            return;
        }

        applicationEventPublisher.publishEvent(new SdgTextChangedEvent(target, entity));
    }
}
