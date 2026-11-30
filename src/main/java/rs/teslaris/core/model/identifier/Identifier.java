package rs.teslaris.core.model.identifier;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import java.util.HashSet;
import java.util.Set;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.SQLRestriction;
import rs.teslaris.core.model.commontypes.AccessLevel;
import rs.teslaris.core.model.commontypes.ApplicableEntityType;
import rs.teslaris.core.model.commontypes.BaseEntity;
import rs.teslaris.core.model.commontypes.MultiLingualContent;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "identifiers")
@SQLRestriction("deleted=false")
public class Identifier extends BaseEntity {

    @Column(name = "code")
    private String code;

    @OneToMany(fetch = FetchType.EAGER, cascade = CascadeType.ALL)
    private Set<MultiLingualContent> title = new HashSet<>();

    @OneToMany(fetch = FetchType.LAZY, cascade = CascadeType.ALL)
    private Set<MultiLingualContent> description = new HashSet<>();

    @Column(name = "access_level")
    private AccessLevel accessLevel;

    private Set<ApplicableEntityType> applicableTypes;

    @Column(name = "regular_expression")
    private String regularExpression;

    @Column(name = "url_template")
    private String urlTemplate;

    // Every set value of a featured identifier is shown in the landing page header.
    @Column(name = "featured")
    private Boolean featured = false;

    @Column(name = "value_prefixed_with_code")
    private Boolean valuePrefixedWithCode = false;

    // The landing page shows the title of the identifier instead of this value.
    @Column(name = "value_hidden")
    private Boolean valueHidden = false;
}
