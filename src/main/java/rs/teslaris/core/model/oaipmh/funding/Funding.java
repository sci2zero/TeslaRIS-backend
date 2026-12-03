package rs.teslaris.core.model.oaipmh.funding;

import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlAttribute;
import jakarta.xml.bind.annotation.XmlElement;
import jakarta.xml.bind.annotation.XmlRootElement;
import jakarta.xml.bind.annotation.XmlType;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;
import rs.teslaris.core.model.oaipmh.common.Identifier;
import rs.teslaris.core.model.oaipmh.common.MultilingualContent;
import rs.teslaris.core.model.oaipmh.common.OAMandate;
import rs.teslaris.core.model.oaipmh.project.ParticipantReference;

@XmlType(name = "TFunding", namespace = "https://www.openaire.eu/cerif-profile/1.1/")
@XmlAccessorType(XmlAccessType.FIELD)
@XmlRootElement(name = "Funding")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@ToString
public class Funding implements FundingConvertable {

    @XmlAttribute(name = "id")
    private String oldId;

    @XmlElement(name = "Type", namespace = "https://www.openaire.eu/cerif-profile/vocab/OpenAIRE_Funding_Types")
    private String type;

    @XmlElement(name = "Acronym")
    private String acronym;

    @XmlElement(name = "Name")
    private List<MultilingualContent> name;

    @XmlElement(name = "Amount")
    private Amount amount;

    @XmlElement(name = "Identifier")
    private List<Identifier> identifiers;

    @XmlElement(name = "Description")
    private List<MultilingualContent> description;

    @XmlElement(name = "Keyword")
    private List<MultilingualContent> keywords;

    @XmlElement(name = "Funder")
    private List<ParticipantReference> funders;

    @XmlElement(name = "Duration")
    private Duration duration;

    @XmlElement(name = "OAMandate")
    private List<OAMandate> oaMandates;
}
