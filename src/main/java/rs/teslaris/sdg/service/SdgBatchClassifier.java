package rs.teslaris.sdg.service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import rs.teslaris.core.model.commontypes.SdgGoalScore;
import rs.teslaris.core.sdg.SdgClassifiableSource;
import rs.teslaris.core.sdg.SdgSaveResult;
import rs.teslaris.sdg.client.SdgClassifierClient;

@Component
@RequiredArgsConstructor
public class SdgBatchClassifier {

    private final SdgClassifierClient classifierClient;


    public SdgSaveResult classify(SdgClassifiableSource source, List<Integer> ids) {
        var texts = source.buildTexts(ids);
        if (texts.isEmpty()) {
            return SdgSaveResult.empty();
        }

        var entries = new ArrayList<>(texts.entrySet());
        var results = classifierClient.classify(entries.stream().map(Map.Entry::getValue)
            .toList());

        var goals = new HashMap<Integer, Set<SdgGoalScore>>();
        for (var i = 0; i < entries.size(); i++) {
            goals.put(entries.get(i).getKey(), results.get(i));
        }

        return source.saveGoals(texts, goals);
    }
}
