package rs.teslaris.core.model.person;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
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
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.SQLRestriction;
import rs.teslaris.core.model.commontypes.ApproveStatus;
import rs.teslaris.core.model.commontypes.FlexibleDate;
import rs.teslaris.core.model.commontypes.MultiLingualContent;
import rs.teslaris.core.model.commontypes.ResearchArea;
import rs.teslaris.core.model.commontypes.SdgGoalScore;
import rs.teslaris.core.model.document.DocumentFile;
import rs.teslaris.core.model.institution.OrganisationUnit;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = true)
@Entity
@Table(
    name = "employments",
    indexes = {
        @Index(name = "idx_employment_person_id", columnList = "person_id")
    }
)
@SQLRestriction("deleted=false")
public class Employment extends Involvement {

    @Column(name = "employment_position")
    private EmploymentPosition employmentPosition;

    @OneToMany(fetch = FetchType.LAZY, cascade = CascadeType.ALL)
    private Set<MultiLingualContent> role = new HashSet<>();

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "employment_position_id", referencedColumnName = "id")
    private EmploymentPositionHierarchy employmentPositionHierarchy;


    public Employment(FlexibleDate dateFrom, FlexibleDate dateTo, ApproveStatus approveStatus,
                      Set<DocumentFile> proofs, InvolvementType involvementType,
                      Set<MultiLingualContent> displayOrganisationUnit, Person personInvolved,
                      OrganisationUnit organisationUnit, Boolean favorite, Set<String> uris,
                      Set<MultiLingualContent> description, Set<MultiLingualContent> keywords,
                      Set<ResearchArea> researchAreas, Set<OrganisationUnit> hostInstitutions,
                      Set<SdgGoalScore> sdgs,
                      EmploymentPosition employmentPosition, Set<MultiLingualContent> role,
                      EmploymentPositionHierarchy employmentPositionHierarchy) {
        super(dateFrom, dateTo, approveStatus, proofs, involvementType, displayOrganisationUnit,
            personInvolved, organisationUnit, favorite, uris, description, keywords, researchAreas,
            hostInstitutions, sdgs);
        this.employmentPosition = employmentPosition;
        this.role = role;
        this.employmentPositionHierarchy = employmentPositionHierarchy;
    }
}
