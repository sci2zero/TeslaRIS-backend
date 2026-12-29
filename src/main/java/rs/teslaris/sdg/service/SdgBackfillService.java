package rs.teslaris.sdg.service;

import java.time.Instant;
import java.util.List;
import rs.teslaris.core.model.commontypes.RecurrenceType;
import rs.teslaris.core.model.commontypes.SdgClassificationTarget;

public interface SdgBackfillService {

    void scheduleBackfill(Instant timeToRun, List<SdgClassificationTarget> targets,
                          Integer userId, RecurrenceType recurrence);

    void performBackfill(List<SdgClassificationTarget> targets);
}
