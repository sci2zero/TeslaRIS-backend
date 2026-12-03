package rs.teslaris.core.model.oaipmh.project;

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

@XmlType(name = "TProject", namespace = "https://www.openaire.eu/cerif-profile/1.1/")
@XmlAccessorType(XmlAccessType.FIELD)
@XmlRootElement(name = "Project")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@ToString
public class Project implements ProjectConvertable {

    @XmlAttribute(name = "id")
    private String oldId;

    @XmlElement(name = "Acronym")
    private String acronym;

    @XmlElement(name = "Title")
    private List<MultilingualContent> title;

    @XmlElement(name = "Identifier")
    private List<Identifier> identifiers;

    @XmlElement(name = "StartDate")
    private String startDate;

    @XmlElement(name = "EndDate")
    private String endDate;

    @XmlElement(name = "Consortium")
    private Consortium consortium;

    @XmlElement(name = "Team")
    private Team team;

    @XmlElement(name = "Funded")
    private List<Funded> funded;

    @XmlElement(name = "Keyword")
    private List<MultilingualContent> keywords;

    @XmlElement(name = "Abstract")
    private List<MultilingualContent> description;
}
