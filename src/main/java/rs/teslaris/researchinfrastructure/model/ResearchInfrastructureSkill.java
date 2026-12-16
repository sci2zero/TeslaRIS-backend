package rs.teslaris.researchinfrastructure.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.SQLRestriction;
import rs.teslaris.core.model.person.ExpertiseOrSkill;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "research_infrastructure_skills")
@SQLRestriction("deleted=false")
public class ResearchInfrastructureSkill extends ExpertiseOrSkill {

    @Column(name = "skill_type", nullable = false)
    private ResearchInfrastructureSkillType skillType;

    @Column(name = "skill_level", nullable = false)
    private ResearchInfrastructureSkillLevel skillLevel;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "research_infrastructure_id")
    private ResearchInfrastructure researchInfrastructure;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "research_infrastructure_type_id")
    private ResearchInfrastructureType researchInfrastructureType;
}
