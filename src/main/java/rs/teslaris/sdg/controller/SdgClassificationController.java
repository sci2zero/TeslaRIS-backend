package rs.teslaris.sdg.controller;

import java.time.Instant;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import rs.teslaris.core.annotation.Traceable;
import rs.teslaris.core.model.commontypes.RecurrenceType;
import rs.teslaris.core.model.commontypes.SdgClassificationTarget;
import rs.teslaris.core.util.jwt.JwtUtil;
import rs.teslaris.sdg.client.SdgClassifierClient;
import rs.teslaris.sdg.configuration.SdgClassifierSettings;
import rs.teslaris.sdg.dto.SdgClassificationStatusDTO;
import rs.teslaris.sdg.guard.SdgClassificationGuard;
import rs.teslaris.sdg.service.SdgBackfillService;
import rs.teslaris.sdg.service.SdgOnDemandClassifier;

@RestController
@RequestMapping("/api/sdg-classification")
@RequiredArgsConstructor
@Traceable
public class SdgClassificationController {

    private final JwtUtil tokenUtil;

    private final SdgBackfillService sdgBackfillService;

    private final SdgClassifierSettings settings;

    private final SdgClassifierClient classifierClient;

    private final SdgClassificationGuard guard;

    private final SdgOnDemandClassifier sdgOnDemandClassifier;


    @PostMapping("/backfill/schedule")
    @PreAuthorize("hasAuthority('SCHEDULE_TASK')")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void scheduleSdgClassificationBackfill(
        @RequestHeader("Authorization") String bearerToken,
        @RequestParam("targets") List<SdgClassificationTarget> targets,
        @RequestParam("timestamp") Instant timestamp,
        @RequestParam("recurrence") RecurrenceType recurrence) {
        sdgBackfillService.scheduleBackfill(timestamp, targets,
            tokenUtil.extractUserIdFromToken(bearerToken), recurrence);
    }

    @PostMapping("/request/{target}/{entityId}")
    @PreAuthorize("isAuthenticated()")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void requestClassification(@PathVariable SdgClassificationTarget target,
                                      @PathVariable Integer entityId) {
        sdgOnDemandClassifier.requestClassification(target, entityId);
    }

    @GetMapping("/status")
    @PreAuthorize("hasAuthority('SCHEDULE_TASK')")
    public SdgClassificationStatusDTO readStatus() {
        return new SdgClassificationStatusDTO(settings.isConfigured(),
            settings.isNightlyEnabled(), classifierClient.isHealthy(), guard.currentState());
    }
}
