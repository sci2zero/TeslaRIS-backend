package rs.teslaris.core.sdg;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import rs.teslaris.core.model.commontypes.SdgGoalScore;
import rs.teslaris.core.util.sdg.SdgGoalScoreUtil;

public abstract class AbstractSdgClassifiableSource<T extends SdgClassifiable>
    implements SdgClassifiableSource {

    protected abstract List<T> findAllByIds(Collection<Integer> ids);

    protected abstract SdgClassificationText buildText(T entity);

    protected abstract void persist(T entity);

    protected abstract void reindex(Collection<T> entities);

    @Override
    @Transactional(readOnly = true)
    public Map<Integer, SdgClassificationText> buildTexts(Collection<Integer> ids) {
        var texts = new LinkedHashMap<Integer, SdgClassificationText>();
        if (Objects.isNull(ids) || ids.isEmpty()) {
            return texts;
        }

        findAllByIds(ids).forEach(entity -> {
            var text = buildText(entity);
            if (Objects.nonNull(text)) {
                texts.put(entity.getId(), text);
            }
        });

        return texts;
    }

    @Override
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public SdgSaveResult saveGoals(Map<Integer, SdgClassificationText> classifiedTexts,
                                   Map<Integer, Set<SdgGoalScore>> goals) {
        if (Objects.isNull(goals) || goals.isEmpty()) {
            return SdgSaveResult.empty();
        }

        var written = new ArrayList<T>();
        var unchanged = 0;
        var stale = 0;

        for (var entity : findAllByIds(goals.keySet())) {
            var sentText = classifiedTexts.get(entity.getId());
            if (Objects.isNull(sentText) || !sentText.equals(buildText(entity))) {
                stale++;
                continue;
            }

            var merged =
                SdgGoalScoreUtil.mergeClassification(entity.getSdgs(), goals.get(entity.getId()));
            if (Objects.nonNull(entity.getSdgs()) &&
                merged.equals(SdgGoalScoreUtil.normalise(entity.getSdgs()))) {
                unchanged++;
                continue;
            }

            entity.setSdgs(merged);
            persist(entity);
            written.add(entity);
        }

        if (!written.isEmpty()) {
            reindex(written);
        }

        return new SdgSaveResult(written.size(), unchanged, stale);
    }

    @Override
    @Transactional
    public void markMissing(Collection<Integer> ids) {
        if (Objects.isNull(ids) || ids.isEmpty()) {
            return;
        }

        var cleared = new ArrayList<T>();
        findAllByIds(ids).forEach(entity -> {
            if (Objects.nonNull(entity.getSdgs())) {
                entity.setSdgs(null);
                persist(entity);
                cleared.add(entity);
            }
        });

        if (!cleared.isEmpty()) {
            reindex(cleared);
        }
    }
}
