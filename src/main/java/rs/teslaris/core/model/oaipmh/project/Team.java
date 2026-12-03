package rs.teslaris.core.model.oaipmh.project;

import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlElement;
import jakarta.xml.bind.annotation.XmlType;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;

@XmlType(name = "TTeam", namespace = "https://www.openaire.eu/cerif-profile/1.1/")
@XmlAccessorType(XmlAccessType.FIELD)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@ToString
public class Team {

    @XmlElement(name = "PrincipalInvestigator")
    private List<ParticipantReference> principalInvestigators;

    @XmlElement(name = "Contact")
    private List<ParticipantReference> contacts;

    @XmlElement(name = "Member")
    private List<ParticipantReference> members;
}
