package rs.teslaris.researchinfrastructure.model;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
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
import rs.teslaris.core.model.commontypes.MultiLingualContent;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "research_infrastructure_types")
@SQLRestriction("deleted=false")
public class ResearchInfrastructureType extends BaseEntity {

    @Column(name = "code", nullable = false)
    private String code;

    @OneToMany(fetch = FetchType.EAGER, cascade = CascadeType.ALL)
    private Set<MultiLingualContent> name = new HashSet<>();

    @OneToMany(fetch = FetchType.EAGER, cascade = CascadeType.ALL)
    private Set<MultiLingualContent> description = new HashSet<>();

    @Column(name = "processed_name", length = 2048)
    private String processedName;

    @Column(name = "scheme_name")
    private String schemeName;

    @Column(name = "uri", length = 2048)
    private String uri;

    @Column(name = "kind", nullable = false)
    private ResearchInfrastructureKind kind;

    @ManyToOne(fetch = FetchType.EAGER)
    @JoinColumn(name = "super_research_infrastructure_type_id")
    private ResearchInfrastructureType superResearchInfrastructureType;


    // Identity by primary key only, as in ResearchArea: these are held in collections.
    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof ResearchInfrastructureType other)) {
            return false;
        }
        return Objects.nonNull(getId()) && Objects.equals(getId(), other.getId());
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(getId());
    }
}
