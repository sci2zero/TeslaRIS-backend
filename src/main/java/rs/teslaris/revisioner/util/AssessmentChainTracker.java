package rs.teslaris.revisioner.util;

import jakarta.annotation.Nullable;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.IntConsumer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

@Component
@Slf4j
public class AssessmentChainTracker {

    private static final Duration GATE_MARGIN = Duration.ofHours(1);

    private final Map<String, Chain> chains = new ConcurrentHashMap<>();

    private final Duration maxChainAge;


    public AssessmentChainTracker(@Value("${migration.gate.max-hold:1d}") Duration maxHold) {
        var beforeGate = maxHold.minus(GATE_MARGIN);
        this.maxChainAge = beforeGate.isNegative() || beforeGate.isZero() ? maxHold : beforeGate;
    }


    public String open(IntConsumer onComplete) {
        var chainId = UUID.randomUUID().toString();
        chains.put(chainId, new Chain(onComplete, Instant.now()));
        return chainId;
    }

    public void track(@Nullable String chainId) {
        var chain = find(chainId);

        if (Objects.isNull(chain)) {
            return;
        }

        chain.pending.incrementAndGet();
        chain.tracked.incrementAndGet();

        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(
                new TransactionSynchronization() {
                    @Override
                    public void afterCompletion(int status) {
                        if (status == STATUS_ROLLED_BACK) {
                            chain.tracked.decrementAndGet();
                            complete(chainId);
                        }
                    }
                });
        }
    }

    public void complete(@Nullable String chainId) {
        var chain = find(chainId);

        if (Objects.isNull(chain)) {
            return;
        }

        if (chain.pending.decrementAndGet() <= 0 && chains.remove(chainId, chain)) {
            finish(chainId, chain);
        }
    }

    @Scheduled(fixedRate = 1000 * 60 * 60)
    public void completeStaleChains() {
        var staleBefore = Instant.now().minus(maxChainAge);

        chains.forEach((chainId, chain) -> {
            if (chain.openedAt.isBefore(staleBefore) && chains.remove(chainId, chain)) {
                log.warn("Assessment chain {} still waits on {} assessment(s) after {}, " +
                    "completing it.", chainId, chain.pending.get(), maxChainAge);
                finish(chainId, chain);
            }
        });
    }

    @Nullable
    private Chain find(@Nullable String chainId) {
        return Objects.isNull(chainId) ? null : chains.get(chainId);
    }

    private void finish(String chainId, Chain chain) {
        try {
            chain.onComplete.accept(chain.tracked.get());
        } catch (Exception e) {
            log.error("Completion of assessment chain {} failed.", chainId, e);
        }
    }

    private static final class Chain {

        private final IntConsumer onComplete;

        private final Instant openedAt;

        private final AtomicInteger pending = new AtomicInteger(1);

        private final AtomicInteger tracked = new AtomicInteger();

        private Chain(IntConsumer onComplete, Instant openedAt) {
            this.onComplete = onComplete;
            this.openedAt = openedAt;
        }
    }
}
