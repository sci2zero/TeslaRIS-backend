package rs.teslaris.project.model.project;

import jakarta.persistence.AttributeOverride;
import jakarta.persistence.AttributeOverrides;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import java.util.HashSet;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.BatchSize;
import org.hibernate.annotations.DynamicUpdate;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.SQLRestriction;
import org.hibernate.type.SqlTypes;
import rs.teslaris.core.model.commontypes.BaseEntity;
import rs.teslaris.core.model.commontypes.FlexibleDate;
import rs.teslaris.core.model.commontypes.MonetaryAmount;
import rs.teslaris.core.model.commontypes.MultiLingualContent;
import rs.teslaris.core.model.commontypes.PublicationCandidacyHolder;
import rs.teslaris.core.model.commontypes.ResearchArea;
import rs.teslaris.core.model.commontypes.SdgGoalScore;
import rs.teslaris.core.model.project.OrganisationUnitProjectContributionType;
import rs.teslaris.core.model.project.ProjectCollaborationType;
import rs.teslaris.core.model.project.ProjectResearchType;
import rs.teslaris.core.model.project.ProjectStatus;
import rs.teslaris.core.sdg.SdgClassifiable;
import rs.teslaris.project.model.funding.Funding;
import rs.teslaris.project.model.funding.FundingApplication;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Entity
@DynamicUpdate
@Table(name = "projects")
@SQLRestriction("deleted=false")
public class Project extends BaseEntity implements PublicationCandidacyHolder, SdgClassifiable {

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb", name = "internal_identifiers")
    private Set<String> internalIdentifiers = new HashSet<>();

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb", name = "old_ids")
    private Set<String> oldIds = new HashSet<>();

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb", name = "merged_ids")
    private Set<String> mergedIds = new HashSet<>();

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb", name = "sdgs")
    private Set<SdgGoalScore> sdgs;

    @Column(name = "doi")
    private String doi;

    @Column(name = "raid")
    private String raid;

    @Column(name = "national_id")
    private String nationalId;

    @OneToMany(fetch = FetchType.EAGER, cascade = CascadeType.ALL)
    private Set<MultiLingualContent> name = new HashSet<>();

    @OneToMany(fetch = FetchType.LAZY, cascade = CascadeType.ALL)
    private Set<MultiLingualContent> description = new HashSet<>();

    @OneToMany(fetch = FetchType.EAGER, cascade = CascadeType.ALL)
    private Set<MultiLingualContent> nameAbbreviation = new HashSet<>();

    @OneToMany(fetch = FetchType.EAGER, cascade = CascadeType.ALL)
    private Set<MultiLingualContent> keywords = new HashSet<>();

    @ManyToMany(fetch = FetchType.LAZY)
    private Set<ResearchArea> researchAreas = new HashSet<>();

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb", name = "uris")
    private Set<String> uris = new HashSet<>();

    @OneToMany(mappedBy = "sourceProject", fetch = FetchType.LAZY, cascade = CascadeType.ALL,
        orphanRemoval = true)
    @BatchSize(size = 50)
    private Set<ProjectsRelation> relatedProjects = new HashSet<>();

    @OneToMany(mappedBy = "project", fetch = FetchType.LAZY, cascade = CascadeType.ALL,
        orphanRemoval = true)
    @BatchSize(size = 50)
    private Set<OrganisationUnitProjectContribution> organisations = new HashSet<>();

    @OneToMany(mappedBy = "project", fetch = FetchType.LAZY, cascade = CascadeType.ALL,
        orphanRemoval = true)
    @BatchSize(size = 50)
    private Set<PersonProjectContribution> persons = new HashSet<>();

    @OneToMany(mappedBy = "project", fetch = FetchType.LAZY)
    private Set<ProjectDocument> documents = new HashSet<>();

    @OneToMany(fetch = FetchType.LAZY)
    private Set<ProjectEvent> events = new HashSet<>();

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

    @Column(name = "status", nullable = false)
    private ProjectStatus status;

    @Column(name = "collaboration_type")
    private ProjectCollaborationType collaborationType;

    @Column(name = "research_type")
    private ProjectResearchType researchType;

    @OneToMany(mappedBy = "project", fetch = FetchType.LAZY, cascade = CascadeType.ALL)
    private Set<Funding> funding = new HashSet<>();

    @OneToMany(mappedBy = "project", fetch = FetchType.LAZY, cascade = CascadeType.ALL)
    private Set<FundingApplication> fundingApplications = new HashSet<>();

    @Column(name = "not_funded")
    private Boolean notFunded;

    @Embedded
    private MonetaryAmount costs;

    /**
     * Do not add this field to a DTO, because a change to it must not make a new revision.
     */
    @Column(name = "publication_candidate")
    private Boolean publicationCandidate = true;

    public Optional<OrganisationUnitProjectContribution> getCoordinator() {
        return organisations.stream()
            .filter(o ->
                o.getContributionType() == OrganisationUnitProjectContributionType.COORDINATOR)
            .findFirst();
    }

    public void addFunding(Funding funding) {
        this.funding.add(funding);
        funding.setProject(this);
    }

    public void addFundingApplication(FundingApplication fundingApplication) {
        fundingApplications.add(fundingApplication);
        fundingApplication.setProject(this);
    }

    public boolean hasContributions() {
        return Stream.of(relatedProjects, organisations, persons, documents, events, funding,
                fundingApplications)
            .anyMatch(collection -> Objects.nonNull(collection) && !collection.isEmpty());
    }
}
