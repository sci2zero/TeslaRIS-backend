package rs.teslaris.project.model.funding;

import jakarta.persistence.AttributeOverride;
import jakarta.persistence.AttributeOverrides;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import java.util.HashSet;
import java.util.Set;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.SQLRestriction;
import org.hibernate.type.SqlTypes;
import rs.teslaris.core.model.commontypes.BaseEntity;
import rs.teslaris.core.model.commontypes.FlexibleDate;
import rs.teslaris.core.model.commontypes.MonetaryAmount;
import rs.teslaris.core.model.commontypes.MultiLingualContent;
import rs.teslaris.core.model.commontypes.PublicationCandidacyHolder;
import rs.teslaris.core.model.commontypes.ResearchArea;
import rs.teslaris.core.model.document.DocumentFile;
import rs.teslaris.core.model.funding.FundingLocationType;
import rs.teslaris.core.model.funding.FundingType;
import rs.teslaris.core.model.institution.OrganisationUnit;
import rs.teslaris.core.model.person.Involvement;
import rs.teslaris.project.model.project.Project;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "fundings")
@SQLRestriction("deleted=false")
public class Funding extends BaseEntity implements PublicationCandidacyHolder {

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb", name = "internal_identifiers")
    private Set<String> internalIdentifiers = new HashSet<>();

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb", name = "old_ids")
    private Set<String> oldIds = new HashSet<>();

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb", name = "merged_ids")
    private Set<Integer> mergedIds = new HashSet<>();

    @Column(name = "doi")
    private String doi;

    @Column(name = "grant_agreement_id")
    private String grantAgreementId; // cordis - European Commission

    @ManyToOne(fetch = FetchType.LAZY, cascade = CascadeType.MERGE)
    @JoinColumn(name = "project_id")
    private Project project;

    @OneToMany(fetch = FetchType.LAZY, cascade = CascadeType.ALL)
    private Set<DocumentFile> agreements = new HashSet<>();

    @OneToMany(fetch = FetchType.LAZY, cascade = CascadeType.ALL)
    private Set<MultiLingualContent> name = new HashSet<>();

    @OneToMany(fetch = FetchType.LAZY, cascade = CascadeType.ALL)
    private Set<MultiLingualContent> description = new HashSet<>();

    @OneToMany(fetch = FetchType.LAZY, cascade = CascadeType.ALL)
    private Set<MultiLingualContent> nameAbbreviation = new HashSet<>();

    @OneToMany(fetch = FetchType.LAZY, cascade = CascadeType.ALL)
    private Set<MultiLingualContent> keywords = new HashSet<>();

    @ManyToMany(fetch = FetchType.LAZY)
    private Set<ResearchArea> researchAreas = new HashSet<>();

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb", name = "uris")
    private Set<String> uris = new HashSet<>();

    @ManyToOne(fetch = FetchType.LAZY, cascade = CascadeType.MERGE)
    @JoinColumn(name = "funding_call_id")
    private FundingCall fundingCall;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "funder_id")
    private OrganisationUnit funder;

    @OneToMany(fetch = FetchType.LAZY, cascade = CascadeType.ALL)
    private Set<MultiLingualContent> displayCall = new HashSet<>();

    @OneToMany(fetch = FetchType.LAZY, cascade = CascadeType.ALL)
    private Set<MultiLingualContent> displayProgram = new HashSet<>();

    @OneToMany(fetch = FetchType.LAZY, cascade = CascadeType.ALL)
    private Set<MultiLingualContent> displayFunder = new HashSet<>();

    @OneToMany(mappedBy = "funding", cascade = CascadeType.ALL, orphanRemoval = true)
    private Set<FundingPart> fundingParts = new HashSet<>();

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb", name = "funding_types")
    private Set<FundingType> fundingTypes = new HashSet<>();

    @Column(name = "funding_location_type")
    private FundingLocationType fundingLocationType;

    @Embedded
    private MonetaryAmount amount;

    @Column(name = "competitive")
    private Boolean competitive;

    @Column(name = "renewable")
    private Boolean renewable;

    @Embedded
    @AttributeOverrides({
        @AttributeOverride(name = "year", column = @Column(name = "date_submitted_year")),
        @AttributeOverride(name = "month", column = @Column(name = "date_submitted_month")),
        @AttributeOverride(name = "day", column = @Column(name = "date_submitted_day")),
        @AttributeOverride(name = "text", column = @Column(name = "date_submitted_text"))
    })
    private FlexibleDate dateSubmitted;

    @Embedded
    @AttributeOverrides({
        @AttributeOverride(name = "year", column = @Column(name = "date_awarded_year")),
        @AttributeOverride(name = "month", column = @Column(name = "date_awarded_month")),
        @AttributeOverride(name = "day", column = @Column(name = "date_awarded_day")),
        @AttributeOverride(name = "text", column = @Column(name = "date_awarded_text"))
    })
    private FlexibleDate dateAwarded;

    @Embedded
    @AttributeOverrides({
        @AttributeOverride(name = "year", column = @Column(name = "date_from_year")),
        @AttributeOverride(name = "month", column = @Column(name = "date_from_month")),
        @AttributeOverride(name = "day", column = @Column(name = "date_from_day")),
        @AttributeOverride(name = "text", column = @Column(name = "date_from_text"))
    })
    private FlexibleDate dateFrom;

    @Embedded
    @AttributeOverrides({
        @AttributeOverride(name = "year", column = @Column(name = "date_to_year")),
        @AttributeOverride(name = "month", column = @Column(name = "date_to_month")),
        @AttributeOverride(name = "day", column = @Column(name = "date_to_day")),
        @AttributeOverride(name = "text", column = @Column(name = "date_to_text"))
    })
    private FlexibleDate dateTo;

    @Column(name = "oa_mandated")
    private Boolean oaMandated;

    @Column(name = "oa_mandate_url")
    private String oaMandateUrl;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "involvement_id")
    private Involvement involvement;

    @Column(name = "internal_investment")
    private Boolean internalInvestment;

    /**
     * Do not add this field to a DTO, because a change to it must not make a new revision.
     */
    @Column(name = "publication_candidate")
    private Boolean publicationCandidate = true;
}
