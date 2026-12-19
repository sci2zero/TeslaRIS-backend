package rs.teslaris.core.model.institution;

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
import java.util.Objects;
import java.util.Set;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.SQLRestriction;
import rs.teslaris.core.model.commontypes.BaseEntity;
import rs.teslaris.core.model.commontypes.FlexibleDate;
import rs.teslaris.core.model.commontypes.MultiLingualContent;
import rs.teslaris.core.model.document.Document;
import rs.teslaris.core.model.person.Person;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "commissions")
@SQLRestriction("deleted=false")
public class Commission extends BaseEntity {

    @OneToMany(fetch = FetchType.EAGER, cascade = CascadeType.ALL)
    private Set<MultiLingualContent> description = new HashSet<>();

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "commission_sources", joinColumns = @JoinColumn(name = "commission_id"))
    @Column(name = "source", nullable = false)
    private Set<String> sources = new HashSet<>();

    @Embedded
    @AttributeOverrides({
        @AttributeOverride(name = "year", column = @Column(name = "assessment_date_from_year")),
        @AttributeOverride(name = "month", column = @Column(name = "assessment_date_from_month")),
        @AttributeOverride(name = "day", column = @Column(name = "assessment_date_from_day")),
        @AttributeOverride(name = "text", column = @Column(name = "assessment_date_from_text"))
    })
    private FlexibleDate assessmentDateFrom;

    @Embedded
    @AttributeOverrides({
        @AttributeOverride(name = "year", column = @Column(name = "assessment_date_to_year")),
        @AttributeOverride(name = "month", column = @Column(name = "assessment_date_to_month")),
        @AttributeOverride(name = "day", column = @Column(name = "assessment_date_to_day")),
        @AttributeOverride(name = "text", column = @Column(name = "assessment_date_to_text"))
    })
    private FlexibleDate assessmentDateTo;

    @ManyToMany(fetch = FetchType.LAZY)
    private Set<Document> documentsForAssessment = new HashSet<>();

    @ManyToMany(fetch = FetchType.LAZY)
    private Set<Person> personsForAssessment = new HashSet<>();

    @ManyToMany(fetch = FetchType.LAZY)
    private Set<OrganisationUnit> organisationUnitsForAssessment = new HashSet<>();

    @Column(name = "formal_description_of_rule")
    private String formalDescriptionOfRule;

    @OneToMany(mappedBy = "sourceCommission", fetch = FetchType.LAZY, cascade = CascadeType.ALL)
    private Set<CommissionRelation> relations = new HashSet<>();

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "commission_recognised_research_areas", joinColumns = @JoinColumn(name = "commission_id"))
    @Column(name = "recognised_research_areas", nullable = false)
    private Set<String> recognisedResearchAreas = new HashSet<>();

    @ManyToMany(fetch = FetchType.LAZY)
    private Set<Person> excludedResearchers = new HashSet<>();

    @Column(name = "is_default")
    private Boolean isDefault;

    @Column(name = "is_reporting_commission")
    private Boolean isReportingCommission;


    @Override
    public boolean equals(Object o) {
        if (Objects.isNull(o) || getClass() != o.getClass()) {
            return false;
        }
        if (!super.equals(o)) {
            return false;
        }

        Commission that = (Commission) o;
        return Objects.equals(getId(), that.getId());
    }

    @Override
    public int hashCode() {
        return Objects.hash(super.hashCode(), getId());
    }
}
