package rs.teslaris.project.model.project;

import jakarta.persistence.AttributeOverride;
import jakarta.persistence.AttributeOverrides;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import java.util.HashSet;
import java.util.Set;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.SQLRestriction;
import rs.teslaris.core.model.commontypes.ApproveStatus;
import rs.teslaris.core.model.commontypes.BaseEntity;
import rs.teslaris.core.model.commontypes.FlexibleDate;
import rs.teslaris.core.model.commontypes.MultiLingualContent;
import rs.teslaris.core.model.document.DocumentFile;
import rs.teslaris.core.model.institution.OrganisationUnit;
import rs.teslaris.core.model.project.ProjectResearchInfrastructureType;
import rs.teslaris.project.model.funding.FundingPart;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "project_research_infrastructures",
    indexes = {
        @Index(name = "idx_project_ri_project", columnList = "project_id"),
        @Index(name = "idx_project_ri_research_infrastructure",
            columnList = "research_infrastructure_id")
    })
@SQLRestriction("deleted=false")
public class ProjectResearchInfrastructure extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "project_id", nullable = false)
    private Project project;

    // Id only: the project module must not depend on the research infrastructure module.
    @Column(name = "research_infrastructure_id", nullable = false)
    private Integer researchInfrastructureId;

    @Column(name = "relation_type", nullable = false)
    private ProjectResearchInfrastructureType relationType;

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

    @OneToMany(fetch = FetchType.LAZY, cascade = CascadeType.ALL)
    private Set<MultiLingualContent> relationDescription = new HashSet<>();

    @Column(name = "approve_status", nullable = false)
    private ApproveStatus approveStatus;

    @OneToMany(fetch = FetchType.LAZY)
    private Set<DocumentFile> proofs = new HashSet<>();

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "provided_by_id")
    private OrganisationUnit providedBy;

    @OneToMany(mappedBy = "projectResearchInfrastructure", cascade = CascadeType.ALL,
        orphanRemoval = true)
    private Set<FundingPart> fundingParts = new HashSet<>();
}
