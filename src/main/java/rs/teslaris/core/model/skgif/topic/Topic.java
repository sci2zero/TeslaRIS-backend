package rs.teslaris.core.model.skgif.topic;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import rs.teslaris.core.model.skgif.common.SKGIFIdentifier;

@Getter
@Setter
@NoArgsConstructor
@JsonInclude(JsonInclude.Include.NON_EMPTY)
@JsonPropertyOrder({"local_identifier", "entity_type", "identifiers"})
public class Topic {

    @JsonProperty("local_identifier")
    private String localIdentifier;

    @JsonProperty("entity_type")
    private String entityType = "topic";

    @JsonProperty("identifiers")
    private List<SKGIFIdentifier> identifiers = new ArrayList<>();

    @JsonProperty("labels")
    private Map<String, String> labels;
}
