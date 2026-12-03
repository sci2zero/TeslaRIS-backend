package rs.teslaris.core.model.skgif.researchproduct;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_EMPTY)
public class SKGIFContribution {

    @JsonProperty("by")
    private Object by;

    @JsonProperty("declared_affiliations")
    private List<String> declaredAffiliations;

    @JsonProperty("rank")
    private Integer rank;

    @JsonProperty("contribution_types")
    private List<String> contributionTypes;

    @JsonProperty("role")
    private String role;
}
