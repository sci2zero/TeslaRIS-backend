package rs.teslaris.core.model.person;

import jakarta.persistence.AttributeOverride;
import jakarta.persistence.AttributeOverrides;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Index;
import jakarta.persistence.ManyToMany;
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
import rs.teslaris.core.model.commontypes.FlexibleDate;
import rs.teslaris.core.model.commontypes.MultiLingualContent;
import rs.teslaris.core.model.commontypes.ResearchArea;
import rs.teslaris.core.model.document.DocumentFile;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(
    name = "prizes",
    indexes = {
        @Index(name = "idx_prize_person_id", columnList = "person_id")
    }
)
@SQLRestriction("deleted=false")
public class Prize extends BaseEntity {

    @OneToMany(fetch = FetchType.EAGER, cascade = CascadeType.ALL)
    private Set<MultiLingualContent> title = new HashSet<>();

    @OneToMany(fetch = FetchType.LAZY, cascade = CascadeType.ALL)
    private Set<MultiLingualContent> description = new HashSet<>();

    @OneToMany(fetch = FetchType.LAZY, cascade = CascadeType.ALL)
    private Set<MultiLingualContent> keywords = new HashSet<>();

    @OneToMany(fetch = FetchType.LAZY, cascade = CascadeType.ALL)
    private Set<DocumentFile> proofs = new HashSet<>();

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

    @ManyToOne(fetch = FetchType.LAZY)
    private Person person;

    @Column(name = "type")
    private PrizeType type;

    @ManyToMany(fetch = FetchType.LAZY)
    private Set<ResearchArea> researchAreas = new HashSet<>();

    @Column(name = "favorite")
    private Boolean favorite = false;


    // Identity is the primary key, never the content: a content based hash would force every lazy
    // collection to load on each HashSet insertion and would change whenever a prize is edited,
    // corrupting the sets holding it. Duplicates are detected in PrizeServiceImpl.addPrize.
    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Prize other)) {
            return false;
        }
        return Objects.nonNull(getId()) && Objects.equals(getId(), other.getId());
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(getId());
    }
}
