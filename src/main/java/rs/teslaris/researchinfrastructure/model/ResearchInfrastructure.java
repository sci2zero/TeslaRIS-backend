package rs.teslaris.researchinfrastructure.model;

import jakarta.persistence.AttributeOverride;
import jakarta.persistence.AttributeOverrides;
import jakarta.persistence.CascadeType;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import java.util.HashSet;
import java.util.Set;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.BatchSize;
import org.hibernate.annotations.DynamicUpdate;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.SQLRestriction;
import org.hibernate.type.SqlTypes;
import rs.teslaris.core.model.commontypes.ApproveStatus;
import rs.teslaris.core.model.commontypes.BaseEntity;
import rs.teslaris.core.model.commontypes.FlexibleDate;
import rs.teslaris.core.model.commontypes.GeoLocation;
import rs.teslaris.core.model.commontypes.MultiLingualContent;
import rs.teslaris.core.model.commontypes.PublicationCandidacyHolder;
import rs.teslaris.core.model.commontypes.ResearchArea;
import rs.teslaris.core.model.document.DocumentFile;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Entity
@DynamicUpdate
@Table(name = "research_infrastructures")
@SQLRestriction("deleted=false")
public class ResearchInfrastructure extends BaseEntity implements PublicationCandidacyHolder {

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb", name = "internal_identifiers")
    private Set<String> internalIdentifiers = new HashSet<>();

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb", name = "old_ids")
    private Set<String> oldIds = new HashSet<>();

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb", name = "merged_ids")
    private Set<String> mergedIds = new HashSet<>();

    @OneToMany(fetch = FetchType.EAGER, cascade = CascadeType.ALL)
    private Set<MultiLingualContent> name = new HashSet<>();

    @OneToMany(fetch = FetchType.EAGER, cascade = CascadeType.ALL)
    private Set<MultiLingualContent> nameAbbreviation = new HashSet<>();

    @OneToMany(fetch = FetchType.LAZY, cascade = CascadeType.ALL)
    private Set<MultiLingualContent> description = new HashSet<>();

    @OneToMany(fetch = FetchType.LAZY, cascade = CascadeType.ALL)
    private Set<MultiLingualContent> keywords = new HashSet<>();

    @ManyToMany(fetch = FetchType.LAZY)
    private Set<ResearchArea> researchAreas = new HashSet<>();

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb", name = "uris")
    private Set<String> uris = new HashSet<>();

    @Column(name = "kind", nullable = false)
    private ResearchInfrastructureKind kind;

    @ManyToMany(fetch = FetchType.LAZY)
    private Set<ResearchInfrastructureType> types = new HashSet<>();

    @Column(name = "approve_status", nullable = false)
    private ApproveStatus approveStatus;

    @ElementCollection(fetch = FetchType.LAZY)
    @CollectionTable(name = "research_infrastructure_locations",
        joinColumns = @JoinColumn(name = "research_infrastructure_id"))
    private Set<GeoLocation> locations = new HashSet<>();

    @OneToMany(fetch = FetchType.LAZY, cascade = CascadeType.ALL)
    private Set<MultiLingualContent> accessInformation = new HashSet<>();

    @OneToMany(fetch = FetchType.LAZY, cascade = CascadeType.ALL)
    private Set<DocumentFile> files = new HashSet<>();

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb", name = "manufacturer_names")
    private Set<String> manufacturerNames = new HashSet<>();

    @Column(name = "model_name")
    private String modelName;

    @OneToMany(fetch = FetchType.LAZY, cascade = CascadeType.ALL)
    private Set<MultiLingualContent> modelDescription = new HashSet<>();

    @OneToMany(fetch = FetchType.LAZY, cascade = CascadeType.ALL)
    private Set<MultiLingualContent> measuredVariables = new HashSet<>();

    @Embedded
    @AttributeOverrides({
        @AttributeOverride(name = "year", column = @Column(name = "date_commissioned_year")),
        @AttributeOverride(name = "month", column = @Column(name = "date_commissioned_month")),
        @AttributeOverride(name = "day", column = @Column(name = "date_commissioned_day")),
        @AttributeOverride(name = "text", column = @Column(name = "date_commissioned_text"))
    })
    private FlexibleDate dateCommissioned;

    @Embedded
    @AttributeOverrides({
        @AttributeOverride(name = "year", column = @Column(name = "date_decommissioned_year")),
        @AttributeOverride(name = "month", column = @Column(name = "date_decommissioned_month")),
        @AttributeOverride(name = "day", column = @Column(name = "date_decommissioned_day")),
        @AttributeOverride(name = "text", column = @Column(name = "date_decommissioned_text"))
    })
    private FlexibleDate dateDecommissioned;

    @OneToMany(mappedBy = "researchInfrastructure", fetch = FetchType.LAZY,
        cascade = CascadeType.ALL, orphanRemoval = true)
    @BatchSize(size = 50)
    private Set<PersonResearchInfrastructureContribution> persons = new HashSet<>();

    @OneToMany(mappedBy = "researchInfrastructure", fetch = FetchType.LAZY,
        cascade = CascadeType.ALL, orphanRemoval = true)
    @BatchSize(size = 50)
    private Set<OrganisationUnitResearchInfrastructureContribution> organisations =
        new HashSet<>();

    @OneToMany(mappedBy = "sourceResearchInfrastructure", fetch = FetchType.LAZY,
        cascade = CascadeType.ALL, orphanRemoval = true)
    @BatchSize(size = 50)
    private Set<ResearchInfrastructureRelation> relations = new HashSet<>();

    @OneToMany(mappedBy = "researchInfrastructure", fetch = FetchType.LAZY,
        cascade = CascadeType.ALL, orphanRemoval = true)
    @BatchSize(size = 50)
    private Set<ResearchInfrastructureOperationalPeriod> operationalPeriods = new HashSet<>();

    @OneToMany(mappedBy = "researchInfrastructure", fetch = FetchType.LAZY)
    private Set<ResearchInfrastructureDocument> documents = new HashSet<>();

    /**
     * Do not add this field to a DTO, because a change to it must not make a new revision.
     */
    @Column(name = "publication_candidate")
    private Boolean publicationCandidate = true;
}
