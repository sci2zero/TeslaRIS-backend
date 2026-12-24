package rs.teslaris.core.model.document;

import jakarta.persistence.AttributeOverride;
import jakarta.persistence.AttributeOverrides;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.SQLRestriction;
import org.hibernate.type.SqlTypes;
import rs.teslaris.core.indexmodel.DocumentPublicationType;
import rs.teslaris.core.model.commontypes.FlexibleDate;
import rs.teslaris.core.model.commontypes.Language;
import rs.teslaris.core.model.commontypes.LanguageTag;
import rs.teslaris.core.model.commontypes.MultiLingualContent;
import rs.teslaris.core.model.institution.OrganisationUnit;

@Getter
@Setter
@Entity
@Table(name = "theses")
@SQLRestriction("deleted=false")
public non-sealed class Thesis extends Document implements PublisherPublishable {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "organisation_unit_id")
    private OrganisationUnit organisationUnit;

    @OneToMany(fetch = FetchType.LAZY, cascade = CascadeType.ALL)
    private Set<MultiLingualContent> alternateTitle = new HashSet<>();

    @OneToMany(fetch = FetchType.LAZY, cascade = CascadeType.ALL)
    private Set<MultiLingualContent> extendedAbstract = new HashSet<>();

    @OneToMany(fetch = FetchType.LAZY, cascade = CascadeType.ALL)
    private Set<MultiLingualContent> externalOrganisationUnitName = new HashSet<>();

    @Column(name = "thesis_type", nullable = false)
    private ThesisType thesisType;

    @Embedded
    @AttributeOverrides({
        @AttributeOverride(name = "year", column = @Column(name = "topic_acceptance_date_year")),
        @AttributeOverride(name = "month", column = @Column(name = "topic_acceptance_date_month")),
        @AttributeOverride(name = "day", column = @Column(name = "topic_acceptance_date_day")),
        @AttributeOverride(name = "text", column = @Column(name = "topic_acceptance_date_text"))
    })
    private FlexibleDate topicAcceptanceDate;

    @Embedded
    @AttributeOverrides({
        @AttributeOverride(name = "year", column = @Column(name = "thesis_defence_date_year")),
        @AttributeOverride(name = "month", column = @Column(name = "thesis_defence_date_month")),
        @AttributeOverride(name = "day", column = @Column(name = "thesis_defence_date_day")),
        @AttributeOverride(name = "text", column = @Column(name = "thesis_defence_date_text"))
    })
    private FlexibleDate thesisDefenceDate;

    @Embedded
    private ThesisPhysicalDescription physicalDescription;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "language_id")
    private Language language;

    @OneToMany(fetch = FetchType.LAZY, cascade = CascadeType.ALL)
    private Set<MultiLingualContent> scientificArea = new HashSet<>();

    @OneToMany(fetch = FetchType.LAZY, cascade = CascadeType.ALL)
    private Set<MultiLingualContent> scientificSubArea = new HashSet<>();

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "publisher_id")
    private Publisher publisher;

    @ManyToOne(fetch = FetchType.LAZY, cascade = CascadeType.MERGE)
    @JoinColumn(name = "writing_language_id")
    private LanguageTag writingLanguage;

    @Column(name = "is_on_public_review")
    private Boolean isOnPublicReview = false;

    @Column(name = "is_on_public_review_pause")
    private Boolean isOnPublicReviewPause = false;

    @ElementCollection(fetch = FetchType.EAGER)
    private Set<LocalDate> publicReviewStartDates = new HashSet<>();

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb", name = "public_review_end_dates")
    private Set<LocalDate> publicReviewEndDates = new HashSet<>();

    @ManyToMany(fetch = FetchType.LAZY)
    private Set<DocumentFile> preliminaryFiles = new HashSet<>();

    @ManyToMany(fetch = FetchType.LAZY)
    private Set<DocumentFile> preliminarySupplements = new HashSet<>();

    @ManyToMany(fetch = FetchType.LAZY)
    private Set<DocumentFile> commissionReports = new HashSet<>();

    @OneToMany(fetch = FetchType.LAZY, cascade = CascadeType.ALL)
    private Set<MultiLingualContent> placeOfKeeping = new HashSet<>();

    @Column(name = "e_isbn")
    private String eISBN;

    @Column(name = "print_isbn")
    private String printISBN;

    @Column(name = "udc")
    private String udc;

    @OneToMany(fetch = FetchType.LAZY, cascade = CascadeType.ALL)
    private Set<MultiLingualContent> typeOfTitle = new HashSet<>();

    @Column(name = "public_review_completed")
    private Boolean publicReviewCompleted = false;

    @Column(name = "shortened_review")
    private Boolean isShortenedReview = false;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "substituted_by")
    private Thesis substitutedBy;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "substitute_for")
    private Thesis substituteFor;


    public Thesis() {
        super(DocumentPublicationType.THESIS);
    }

    public void setSubstitute(Thesis substitute) {
        this.substitutedBy = substitute;
        substitute.substituteFor = this;
    }
}
