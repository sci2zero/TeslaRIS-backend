package rs.teslaris.researchinfrastructure.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.SQLRestriction;
import rs.teslaris.core.model.document.OrganisationUnitContribution;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = true)
@Entity
@Table(name = "organisation_unit_research_infrastructure_contributions")
@SQLRestriction("deleted=false")
public class OrganisationUnitResearchInfrastructureContribution
    extends OrganisationUnitContribution {

    @Column(name = "contribution_type", nullable = false)
    private OrganisationUnitResearchInfrastructureContributionType contributionType;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "research_infrastructure_id", nullable = false)
    private ResearchInfrastructure researchInfrastructure;
}
