package rs.teslaris.project.model.funding;

import jakarta.persistence.AssociationOverride;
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
import rs.teslaris.core.model.commontypes.SdgGoalScore;
import rs.teslaris.core.model.document.DocumentFile;
import rs.teslaris.core.model.person.Person;
import rs.teslaris.core.sdg.SdgClassifiable;
import rs.teslaris.project.model.project.Project;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "funding_applications")
@SQLRestriction("deleted=false")
public class FundingApplication extends BaseEntity implements SdgClassifiable {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "project_id")
    private Project project;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "funding_call_id")
    private FundingCall fundingCall;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "funding_application_id")
    private FundingApplication revisedFundingApplication;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "funding_id")
    private Funding funding;

    @OneToMany(fetch = FetchType.LAZY, cascade = CascadeType.ALL)
    private Set<FundingPart> otherFundingSources;

    @Embedded
    @AttributeOverride(
        name = "amount", column = @Column(name = "requested_amount"))
    @AssociationOverride(
        name = "currency", joinColumns = @JoinColumn(name = "requested_currency_id"))
    private MonetaryAmount requestedAmount;

    @OneToMany(fetch = FetchType.LAZY, cascade = CascadeType.ALL)
    private Set<MultiLingualContent> description = new HashSet<>();

    @OneToMany(fetch = FetchType.LAZY, cascade = CascadeType.ALL)
    private Set<MultiLingualContent> responseSummary = new HashSet<>();

    @Embedded
    @AttributeOverrides({
        @AttributeOverride(name = "year", column = @Column(name = "submission_date_year")),
        @AttributeOverride(name = "month", column = @Column(name = "submission_date_month")),
        @AttributeOverride(name = "day", column = @Column(name = "submission_date_day")),
        @AttributeOverride(name = "text", column = @Column(name = "submission_date_text"))
    })
    private FlexibleDate submissionDate;

    @Embedded
    @AttributeOverrides({
        @AttributeOverride(name = "year", column = @Column(name = "review_date_from_year")),
        @AttributeOverride(name = "month", column = @Column(name = "review_date_from_month")),
        @AttributeOverride(name = "day", column = @Column(name = "review_date_from_day")),
        @AttributeOverride(name = "text", column = @Column(name = "review_date_from_text"))
    })
    private FlexibleDate reviewDateFrom;

    @Embedded
    @AttributeOverrides({
        @AttributeOverride(name = "year", column = @Column(name = "review_date_to_year")),
        @AttributeOverride(name = "month", column = @Column(name = "review_date_to_month")),
        @AttributeOverride(name = "day", column = @Column(name = "review_date_to_day")),
        @AttributeOverride(name = "text", column = @Column(name = "review_date_to_text"))
    })
    private FlexibleDate reviewDateTo;

    @Embedded
    @AttributeOverrides({
        @AttributeOverride(name = "year", column = @Column(name = "decision_date_year")),
        @AttributeOverride(name = "month", column = @Column(name = "decision_date_month")),
        @AttributeOverride(name = "day", column = @Column(name = "decision_date_day")),
        @AttributeOverride(name = "text", column = @Column(name = "decision_date_text"))
    })
    private FlexibleDate decisionDate;

    @Embedded
    @AttributeOverrides({
        @AttributeOverride(name = "year", column = @Column(name = "revised_proposal_date_year")),
        @AttributeOverride(name = "month", column = @Column(name = "revised_proposal_date_month")),
        @AttributeOverride(name = "day", column = @Column(name = "revised_proposal_date_day")),
        @AttributeOverride(name = "text", column = @Column(name = "revised_proposal_date_text"))
    })
    private FlexibleDate revisedProposalOrNextRoundDeadlineDate;

    @Column(name = "result")
    private FundingApplicationResult result;

    @ManyToMany(fetch = FetchType.LAZY)
    private Set<DocumentFile> documents = new HashSet<>();

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "submitter_id")
    private Person submitter;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb", name = "sdgs")
    private Set<SdgGoalScore> sdgs;
}
