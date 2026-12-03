package rs.teslaris.core.model.skgif.grant;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_EMPTY)
public class GrantContribution {

    @JsonProperty("by")
    private Object by;

    @JsonProperty("declared_affiliations")
    private List<String> declaredAffiliations;

    @JsonProperty("roles")
    private List<String> roles;
}
