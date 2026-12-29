package rs.teslaris.sdg.service;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.Semaphore;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import rs.teslaris.core.model.commontypes.SdgClassificationTarget;
import rs.teslaris.core.sdg.SdgClassifiableSource;
import rs.teslaris.sdg.client.SdgClassifierAuthenticationException;
import rs.teslaris.sdg.client.SdgClassifierException;
import rs.teslaris.sdg.configuration.SdgClassifierSettings;
import rs.teslaris.sdg.guard.SdgClassificationGuard;
import rs.teslaris.sdg.source.PersonContributionSdgSource;
import rs.teslaris.sdg.source.SdgClassifiableSourceRegistry;

@Slf4j
@Service
public class SdgOnDemandClassifier {

    private static final long MAX_RECENTLY_TRIED = 100_000;

    private final SdgClassifierSettings settings;

    private final SdgClassificationGuard guard;

    private final SdgClassifiableSourceRegistry sourceRegistry;

    private final PersonContributionSdgSource personContributionSource;

    private final SdgBatchClassifier batchClassifier;

    private final Executor taskExecutor;

    private final Semaphore permits;

    private final Set<String> inFlight = ConcurrentHashMap.newKeySet();

    private final Cache<String, Boolean> recentlyTried;


    public SdgOnDemandClassifier(SdgClassifierSettings settings, SdgClassificationGuard guard,
                                 SdgClassifiableSourceRegistry sourceRegistry,
                                 PersonContributionSdgSource personContributionSource,
                                 SdgBatchClassifier batchClassifier,
                                 @Qualifier("taskExecutor") Executor taskExecutor) {
        this.settings = settings;
        this.guard = guard;
        this.sourceRegistry = sourceRegistry;
        this.personContributionSource = personContributionSource;
        this.batchClassifier = batchClassifier;
        this.taskExecutor = taskExecutor;
        this.permits = new Semaphore(Math.max(1, settings.getOnDemandMaxInFlight()));
        this.recentlyTried = Caffeine.newBuilder()
            .expireAfterWrite(Duration.ofMinutes(Math.max(1,
                settings.getOnDemandRetryAfterMinutes())))
            .maximumSize(MAX_RECENTLY_TRIED)
            .build();
    }

    private static String key(SdgClassificationTarget target, Integer id) {
        return target.name() + ":" + id;
    }

    public boolean requestClassification(SdgClassificationTarget target, Integer entityId) {
        if (Objects.isNull(target) || Objects.isNull(entityId) || !settings.isConfigured() ||
            guard.isBackfillActive()) {
            return false;
        }

        var source = sourceRegistry.find(target).orElse(null);
        if (Objects.isNull(source)) {
            return false;
        }

        var work = new ArrayList<Work>();
        addWork(work, source, List.of(entityId));
        if (target == SdgClassificationTarget.DOCUMENT) {
            addWork(work, personContributionSource,
                personContributionSource.findDocumentContributionIdsWithoutGoals(entityId));
        }

        if (work.isEmpty() || !permits.tryAcquire()) {
            return false;
        }

        var claimed = work.stream()
            .map(item -> new Work(item.source(), item.ids().stream()
                .filter(id -> inFlight.add(key(item.source().target(), id)))
                .toList()))
            .filter(item -> !item.ids().isEmpty())
            .toList();

        if (claimed.isEmpty()) {
            permits.release();
            return false;
        }

        try {
            taskExecutor.execute(() -> classifyClaimed(claimed));
        } catch (RejectedExecutionException e) {
            release(claimed);
            return false;
        }

        return true;
    }

    private void addWork(List<Work> work, SdgClassifiableSource source, List<Integer> ids) {
        var candidates = ids.stream()
            .filter(Objects::nonNull)
            .distinct()
            .filter(id -> Objects.isNull(recentlyTried.getIfPresent(key(source.target(), id))) &&
                !inFlight.contains(key(source.target(), id)))
            .toList();

        if (candidates.isEmpty()) {
            return;
        }

        var missing = source.findIdsWithoutGoalsAmong(candidates);
        if (!missing.isEmpty()) {
            work.add(new Work(source, missing));
        }
    }

    private void classifyClaimed(List<Work> claimed) {
        try {
            for (var item : claimed) {
                var ids = item.ids();
                for (var from = 0; from < ids.size(); from += settings.effectiveBatchSize()) {
                    batchClassifier.classify(item.source(), ids.subList(from,
                        Math.min(ids.size(), from + settings.effectiveBatchSize())));
                }
            }
        } catch (SdgClassifierAuthenticationException e) {
            log.error("On-demand SDG classification failed: {}", e.getMessage());
        } catch (SdgClassifierException e) {
            log.warn("On-demand SDG classification failed: {}", e.getMessage());
        } finally {
            claimed.forEach(item -> item.ids()
                .forEach(id -> recentlyTried.put(key(item.source().target(), id), Boolean.TRUE)));
            release(claimed);
        }
    }

    private void release(List<Work> claimed) {
        claimed.forEach(item -> item.ids()
            .forEach(id -> inFlight.remove(key(item.source().target(), id))));
        permits.release();
    }

    private record Work(SdgClassifiableSource source, List<Integer> ids) {
    }
}
