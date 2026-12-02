package rs.teslaris.core.model.skgif.grant;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.annotation.JsonPropertyOrder;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import rs.teslaris.core.model.skgif.agent.SKGIFOrganisation;
import rs.teslaris.core.model.skgif.common.SKGIFIdentifier;

@Getter
@Setter
@NoArgsConstructor
@JsonInclude(JsonInclude.Include.NON_EMPTY)
@JsonPropertyOrder({"local_identifier", "entity_type", "grant_number", "identifiers"})
public class Grant {

    @JsonProperty("local_identifier")
    private String localIdentifier;

    @JsonProperty("entity_type")
    private String entityType = "grant";

    @JsonProperty("grant_number")
    private String grantNumber;

    @JsonProperty("identifiers")
    private List<SKGIFIdentifier> identifiers = new ArrayList<>();

    @JsonProperty("titles")
    private Map<String, String> titles;

    @JsonProperty("abstracts")
    private Map<String, String> abstracts;

    @JsonProperty("acronym")
    private String acronym;

    @JsonProperty("funding_agency")
    private SKGIFOrganisation fundingAgency;

    @JsonProperty("funding_stream")
    private String fundingStream;

    @JsonProperty("currency")
    private String currency;

    @JsonProperty("funded_amount")
    private Long fundedAmount;

    @JsonProperty("keywords")
    private List<String> keywords;

    @JsonProperty("duration")
    private GrantDuration duration;

    @JsonProperty("website")
    private String website;

    @JsonProperty("beneficiaries")
    private List<Object> beneficiaries;

    @JsonProperty("contributions")
    private List<GrantContribution> contributions;
}
