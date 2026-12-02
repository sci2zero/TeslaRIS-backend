package rs.teslaris.exporter.model.converter.skgif;

import java.util.List;
import rs.teslaris.core.model.skgif.common.SKGIFIdentifier;
import rs.teslaris.core.model.skgif.topic.Topic;
import rs.teslaris.core.util.search.StringUtil;
import rs.teslaris.exporter.model.common.ExportResearchArea;
import rs.teslaris.exporter.util.skgif.SKGIFLocalIdentifier;

public class TopicConverter extends BaseConverter {

    public static List<Topic> toSKGIF(ExportResearchArea researchArea) {
        var topic = new Topic();

        topic.setLocalIdentifier(
            SKGIFLocalIdentifier.of(SKGIFLocalIdentifier.TOPIC, researchArea.getDatabaseId()));
        topic.setEntityType("topic");
        topic.setLabels(toLanguageMap(researchArea.getName()));

        if (StringUtil.valueExists(researchArea.getSchemeName()) &&
            StringUtil.valueExists(researchArea.getProcessedName())) {
            topic.getIdentifiers().add(new SKGIFIdentifier(researchArea.getSchemeName(),
                researchArea.getProcessedName()));
        }

        return List.of(topic);
    }
}
