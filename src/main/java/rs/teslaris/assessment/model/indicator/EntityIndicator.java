package rs.teslaris.assessment.model.indicator;

import jakarta.persistence.AttributeOverride;
import jakarta.persistence.AttributeOverrides;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorColumn;
import jakarta.persistence.DiscriminatorType;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Index;
import jakarta.persistence.Inheritance;
import jakarta.persistence.InheritanceType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import rs.teslaris.core.model.commontypes.BaseEntity;
import rs.teslaris.core.model.commontypes.FlexibleDate;
import rs.teslaris.core.model.document.DocumentFile;
import rs.teslaris.core.model.user.User;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(
    callSuper = false,
    exclude = {
        "timestamp", "proofs", "user", "numericValue", "booleanValue", "textualValue"
    }
)
@Entity
@Table(
    name = "entity_indicators",
    indexes = {
        @Index(name = "idx_entity_type_pubseries_source_fromdate", columnList = "entity_type, publication_series_id, source, date_from_year"),
        @Index(name = "idx_entity_type_pubseries_source_from_to", columnList = "entity_type, publication_series_id, source, date_from_year, date_to_year"),
        @Index(name = "idx_entity_type_category_source_fromdate", columnList = "entity_type, category_identifier, source, date_from_year"),
        @Index(name = "idx_entity_type_pubseries_source_date_category", columnList = "entity_type, publication_series_id, source, date_from_year, category_identifier"),
        @Index(name = "idx_ei_type_document", columnList = "entity_type, document_id"),
        @Index(name = "idx_psi_pubseries_indicator", columnList = "entity_type, publication_series_id, indicator_id"),
        @Index(name = "idx_ei_person_source", columnList = "entity_type, person_id, source"),
        @Index(name = "idx_ei_document_source", columnList = "entity_type, document_id, source")
    }
)
@Inheritance(strategy = InheritanceType.SINGLE_TABLE)
@DiscriminatorColumn(name = "entity_type", discriminatorType = DiscriminatorType.STRING)
public abstract class EntityIndicator extends BaseEntity {

    @Column(name = "numeric_value")
    private Double numericValue;

    @Column(name = "boolean_value")
    private Boolean booleanValue;

    @Column(name = "textual_value")
    private String textualValue;

    @Column(name = "timestamp")
    private LocalDateTime timestamp;

    @Column(name = "source")
    private EntityIndicatorSource source;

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
    private Set<DocumentFile> proofs = new HashSet<>();

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "indicator_id")
    private Indicator indicator;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id")
    private User user;
}
