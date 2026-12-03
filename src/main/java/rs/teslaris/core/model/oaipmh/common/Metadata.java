package rs.teslaris.core.model.oaipmh.common;

import jakarta.xml.bind.annotation.XmlAccessType;
import jakarta.xml.bind.annotation.XmlAccessorType;
import jakarta.xml.bind.annotation.XmlElement;
import jakarta.xml.bind.annotation.XmlElements;
import jakarta.xml.bind.annotation.XmlRootElement;
import jakarta.xml.bind.annotation.XmlType;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.ToString;
import rs.teslaris.core.model.oaipmh.dspaceinternal.Dim;
import rs.teslaris.core.model.oaipmh.dublincore.DC;
import rs.teslaris.core.model.oaipmh.etdms.ETDMSThesis;
import rs.teslaris.core.model.oaipmh.event.Event;
import rs.teslaris.core.model.oaipmh.event.EventConvertable;
import rs.teslaris.core.model.oaipmh.funding.Funding;
import rs.teslaris.core.model.oaipmh.funding.FundingConvertable;
import rs.teslaris.core.model.oaipmh.marc21.Marc21;
import rs.teslaris.core.model.oaipmh.organisationunit.OrgUnit;
import rs.teslaris.core.model.oaipmh.organisationunit.OrgUnitConvertable;
import rs.teslaris.core.model.oaipmh.patent.Patent;
import rs.teslaris.core.model.oaipmh.patent.PatentConvertable;
import rs.teslaris.core.model.oaipmh.person.Person;
import rs.teslaris.core.model.oaipmh.person.PersonConvertable;
import rs.teslaris.core.model.oaipmh.product.Product;
import rs.teslaris.core.model.oaipmh.product.ProductConvertable;
import rs.teslaris.core.model.oaipmh.project.Project;
import rs.teslaris.core.model.oaipmh.project.ProjectConvertable;
import rs.teslaris.core.model.oaipmh.publication.Publication;
import rs.teslaris.core.model.oaipmh.publication.PublicationConvertable;

@XmlType(name = "TMetadata")
@XmlAccessorType(XmlAccessType.FIELD)
@XmlRootElement(name = "metadata")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@ToString
public class Metadata {

    @XmlElements({
        @XmlElement(name = "Publication", type = Publication.class, namespace = "https://www.openaire.eu/cerif-profile/1.1/"),
        @XmlElement(name = "dc", type = DC.class, namespace = "http://www.openarchives.org/OAI/2.0/oai_dc/"),
        @XmlElement(name = "thesis", type = ETDMSThesis.class, namespace = "http://www.ndltd.org/standards/metadata/etdms/1.1/"),
        @XmlElement(name = "dim", type = Dim.class, namespace = "http://www.dspace.org/xmlns/dspace/dim"),
        @XmlElement(name = "marc21", type = Marc21.class, namespace = "http://www.loc.gov/MARC21/slim")
    })
    private PublicationConvertable publication;

    @XmlElements({
        @XmlElement(name = "OrgUnit", type = OrgUnit.class, namespace = "https://www.openaire.eu/cerif-profile/1.1/"),
        @XmlElement(name = "dc", type = DC.class, namespace = "http://www.openarchives.org/OAI/2.0/oai_dc/")
    })
    private OrgUnitConvertable orgUnit;

    @XmlElements({
        @XmlElement(name = "Person", type = Person.class, namespace = "https://www.openaire.eu/cerif-profile/1.1/"),
        @XmlElement(name = "dc", type = DC.class, namespace = "http://www.openarchives.org/OAI/2.0/oai_dc/")
    })
    private PersonConvertable person;

    @XmlElements({
        @XmlElement(name = "Event", type = Event.class, namespace = "https://www.openaire.eu/cerif-profile/1.1/"),
        @XmlElement(name = "dc", type = DC.class, namespace = "http://www.openarchives.org/OAI/2.0/oai_dc/")
    })
    private EventConvertable event;

    @XmlElements({
        @XmlElement(name = "Patent", type = Patent.class, namespace = "https://www.openaire.eu/cerif-profile/1.1/"),
        @XmlElement(name = "dc", type = DC.class, namespace = "http://www.openarchives.org/OAI/2.0/oai_dc/")
    })
    private PatentConvertable patent;

    @XmlElements({
        @XmlElement(name = "Product", type = Product.class, namespace = "https://www.openaire.eu/cerif-profile/1.1/"),
        @XmlElement(name = "dc", type = DC.class, namespace = "http://www.openarchives.org/OAI/2.0/oai_dc/")
    })
    private ProductConvertable product;

    @XmlElements({
        @XmlElement(name = "Project", type = Project.class, namespace = "https://www.openaire.eu/cerif-profile/1.1/"),
        @XmlElement(name = "dc", type = DC.class, namespace = "http://www.openarchives.org/OAI/2.0/oai_dc/"),
        @XmlElement(name = "dim", type = Dim.class, namespace = "http://www.dspace.org/xmlns/dspace/dim")
    })
    private ProjectConvertable project;

    @XmlElements({
        @XmlElement(name = "Funding", type = Funding.class, namespace = "https://www.openaire.eu/cerif-profile/1.1/"),
        @XmlElement(name = "dc", type = DC.class, namespace = "http://www.openarchives.org/OAI/2.0/oai_dc/"),
        @XmlElement(name = "dim", type = Dim.class, namespace = "http://www.dspace.org/xmlns/dspace/dim")
    })
    private FundingConvertable funding;
}
