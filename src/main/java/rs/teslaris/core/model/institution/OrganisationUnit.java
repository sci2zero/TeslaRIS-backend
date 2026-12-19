package rs.teslaris.core.model.institution;

import jakarta.persistence.AttributeOverride;
import jakarta.persistence.AttributeOverrides;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Index;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import jakarta.persistence.Transient;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.DynamicUpdate;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.SQLRestriction;
import org.hibernate.type.SqlTypes;
import rs.teslaris.core.model.commontypes.ApproveStatus;
import rs.teslaris.core.model.commontypes.BaseEntity;
import rs.teslaris.core.model.commontypes.FlexibleDate;
import rs.teslaris.core.model.commontypes.GeoLocation;
import rs.teslaris.core.model.commontypes.MultiLingualContent;
import rs.teslaris.core.model.commontypes.ProfilePhotoOrLogo;
import rs.teslaris.core.model.commontypes.PublicationCandidacyHolder;
import rs.teslaris.core.model.commontypes.ResearchArea;
import rs.teslaris.core.model.identifier.OrganisationUnitIdentifier;
import rs.teslaris.core.model.person.Contact;
import rs.teslaris.core.model.person.PostalAddress;
import rs.teslaris.core.util.deduplication.Accounted;
import rs.teslaris.core.util.deduplication.Mergeable;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = true, onlyExplicitlyIncluded = true)
@Entity
@DynamicUpdate
@Table(name = "organisation_units", indexes = {
    @Index(name = "idx_org_unit_scopus_afid", columnList = "scopus_afid")
})
@SQLRestriction("deleted=false")
public class OrganisationUnit extends BaseEntity
    implements Mergeable, Accounted, PublicationCandidacyHolder {

    @Transient
    private static final String CRIS_KEY = "cris";

    @Transient
    private static final String DL_KEY = "digital_library";


    @EqualsAndHashCode.Include
    @OneToMany(fetch = FetchType.EAGER, cascade = CascadeType.ALL)
    private Set<MultiLingualContent> name = new HashSet<>();

    @OneToMany(fetch = FetchType.LAZY, cascade = CascadeType.ALL)
    private Set<MultiLingualContent> nameAbbreviation = new HashSet<>();

    @OneToMany(fetch = FetchType.LAZY, cascade = CascadeType.ALL)
    private Set<MultiLingualContent> description = new HashSet<>();

    @OneToMany(fetch = FetchType.LAZY, cascade = CascadeType.ALL)
    private Set<MultiLingualContent> keyword = new HashSet<>();

    @ManyToMany(fetch = FetchType.LAZY)
    private Set<ResearchArea> researchAreas = new HashSet<>();

    @EqualsAndHashCode.Include
    @Column(name = "scopus_afid")
    private String scopusAfid;

    @EqualsAndHashCode.Include
    @Column(name = "open_alex_id")
    private String openAlexId;

    @EqualsAndHashCode.Include
    @Column(name = "ror")
    private String ror;

    @EqualsAndHashCode.Include
    @Column(name = "ringgold")
    private String ringgold;

    @EqualsAndHashCode.Include
    @Column(name = "fundref")
    private String fundref;

    @EqualsAndHashCode.Include
    @Column(name = "isni")
    private String isni;

    @EqualsAndHashCode.Include
    @Column(name = "fct_id")
    private String fctId;

    @EqualsAndHashCode.Include
    @Column(name = "grid")
    private String grid;

    @EqualsAndHashCode.Include
    @Column(name = "wikidata")
    private String wikidata;

    @EqualsAndHashCode.Include
    @Column(name = "national_id")
    private String nationalId;

    @EqualsAndHashCode.Include
    @Column(name = "tax_number")
    private String taxNumber;

    @OneToMany(fetch = FetchType.LAZY)
    private Set<OrganisationUnitIdentifier> otherIdentifiers = new HashSet<>();

    @Embedded
    private GeoLocation location;

    @Column(name = "approve_status", nullable = false)
    private ApproveStatus approveStatus;

    /**
     * Do not add this field to a DTO, because a change to it must not make a new revision.
     */
    @Column(name = "publication_candidate")
    private Boolean publicationCandidate = true;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb", name = "old_ids")
    private Set<Integer> oldIds = new HashSet<>();

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb", name = "merged_ids")
    private Set<Integer> mergedIds = new HashSet<>();

    @Embedded
    private Contact contact;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb", name = "uris")
    private Set<String> uris = new HashSet<>();

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb", name = "accounting_ids")
    private Set<String> accountingIds = new HashSet<>();

    @Embedded
    private ProfilePhotoOrLogo logo;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb", name = "allowed_thesis_types")
    private Set<String> allowedThesisTypes = new HashSet<>();

    @Column(name = "is_client_institution_cris", nullable = false)
    private Boolean isClientInstitutionCris = false;

    @Column(name = "is_client_institution_dl", nullable = false)
    private Boolean isClientInstitutionDl = false;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb", name = "email_configurations")
    private Map<String, EmailConfiguration> emailConfigurations = new HashMap<>();

    @Column(name = "legal_entity", nullable = false)
    private Boolean legalEntity = false;

    @Column(name = "sector")
    private OrganisationUnitSector sector;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb", name = "internal_identifiers")
    private Set<String> internalIdentifiers = new HashSet<>();

    @Column(name = "startup")
    private Boolean startup;

    @Embedded
    @AttributeOverrides({
        @AttributeOverride(name = "year", column = @Column(name = "date_established_year")),
        @AttributeOverride(name = "month", column = @Column(name = "date_established_month")),
        @AttributeOverride(name = "day", column = @Column(name = "date_established_day")),
        @AttributeOverride(name = "text", column = @Column(name = "date_established_text"))
    })
    private FlexibleDate dateEstablished;

    @Embedded
    @AttributeOverrides({
        @AttributeOverride(name = "year", column = @Column(name = "date_dissolved_year")),
        @AttributeOverride(name = "month", column = @Column(name = "date_dissolved_month")),
        @AttributeOverride(name = "day", column = @Column(name = "date_dissolved_day")),
        @AttributeOverride(name = "text", column = @Column(name = "date_dissolved_text"))
    })
    private FlexibleDate dateDissolved;

    @Column(name = "active")
    private Boolean active;

    @Column(name = "number_of_employees")
    private String numberOfEmployees;

    @Embedded
    private PostalAddress postalAddress;


    public EmailConfiguration getCrisConfig() {
        return emailConfigurations.getOrDefault(CRIS_KEY, new EmailConfiguration());
    }

    public void setCrisConfig(EmailConfiguration config) {
        emailConfigurations.put(CRIS_KEY, config);
    }

    public EmailConfiguration getDlConfig() {
        return emailConfigurations.getOrDefault(DL_KEY, new EmailConfiguration());
    }

    public void setDlConfig(EmailConfiguration config) {
        emailConfigurations.put(DL_KEY, config);
    }
}
