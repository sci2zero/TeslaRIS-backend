package rs.teslaris.core.model.skgif.common;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_EMPTY)
public class SKGIFAgentRef {

    // Marks an identifier that was generated for a name with no record, so it does not resolve.
    public static final String GENERATED_PREFIX = "displayed-";

    @JsonProperty("local_identifier")
    private String localIdentifier;

    @JsonProperty("entity_type")
    private String entityType;

    @JsonProperty("name")
    private String name;
}
