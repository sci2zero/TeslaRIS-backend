package rs.teslaris.exporter.model.common;

import java.util.ArrayList;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import rs.teslaris.core.model.commontypes.FlexibleDate;
import rs.teslaris.core.model.document.GeneticMaterialType;
import rs.teslaris.core.model.document.IntangibleProductType;
import rs.teslaris.core.model.document.IntellectualPropertyType;
import rs.teslaris.core.model.document.JournalPublicationType;
import rs.teslaris.core.model.document.MaterialProductType;
import rs.teslaris.core.model.document.MonographPublicationType;
import rs.teslaris.core.model.document.MonographType;
import rs.teslaris.core.model.document.PerformanceRelatedOutputType;
import rs.teslaris.core.model.document.ProceedingsPublicationType;
import rs.teslaris.core.model.document.ThesisType;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "documentExports")
public class ExportDocument extends BaseExportEntity {

    @Field("type")
    private ExportPublicationType type;

    @Field("title")
    private List<ExportMultilingualContent> title = new ArrayList<>();

    @Field("name_abbreviation")
    private List<ExportMultilingualContent> nameAbbreviation = new ArrayList<>();

    @Field("subtitle")
    private List<ExportMultilingualContent> subtitle = new ArrayList<>();

    @Field("description")
    private List<ExportMultilingualContent> description = new ArrayList<>();

    @Field("keywords")
    private List<ExportMultilingualContent> keywords = new ArrayList<>();

    @Field("document_date")
    private String documentDate;

    @Field("thesis_defence_date")
    private FlexibleDate thesisDefenceDate;

    @Field("languages")
    private List<String> languageTags = new ArrayList<>();

    @Field("number")
    private String number;

    @Field("volume")
    private String volume;

    @Field("issue")
    private String issue;

    @Field("start_page")
    private String startPage;

    @Field("end_page")
    private String endPage;

    @Field("uris")
    private List<String> uris = new ArrayList<>();

    @Field("doi")
    private String doi;

    @Field("scopus_id")
    private String scopus;

    @Field("open_alex")
    private String openAlex;

    @Field("web_of_science")
    private String webOfScience;

    @Field("e_isbn")
    private String eIsbn;

    @Field("print_isbn")
    private String printIsbn;

    @Field("e_issn")
    private String eIssn;

    @Field("print_issn")
    private String printIssn;

    @Field("open_access")
    private Boolean openAccess;

    @Field("event")
    private ExportEvent event;

    @Field("proceedings")
    private ExportDocument proceedings;

    @Field("edition")
    private String edition;

    @Field("journal")
    private ExportDocument journal;

    @Field("authors")
    private List<ExportContribution> authors = new ArrayList<>();

    @Field("editors")
    private List<ExportContribution> editors = new ArrayList<>();

    @Field("advisors")
    private List<ExportContribution> advisors = new ArrayList<>();

    @Field("board_members")
    private List<ExportContribution> boardMembers = new ArrayList<>();

    @Field("publishers")
    private List<ExportPublisher> publishers = new ArrayList<>();

    // Free-text publisher name. Used only when there is no publisher entity.
    @Field("display_publisher")
    private List<ExportMultilingualContent> displayPublisher = new ArrayList<>();

    @Field("journal_publication_type")
    private JournalPublicationType journalPublicationType;

    @Field("proceedings_publication_type")
    private ProceedingsPublicationType proceedingsPublicationType;

    @Field("monograph_type")
    private MonographType monographType;

    @Field("monograph_publication_type")
    private MonographPublicationType monographPublicationType;

    @Field("intangible_product_type")
    private IntangibleProductType intangibleProductType;

    @Field("monograph")
    private ExportDocument monograph;

    @Field("file_formats")
    private List<String> fileFormats = new ArrayList<>();

    @Field("thesis_type")
    private ThesisType thesisType;

    @Field("material_product_type")
    private MaterialProductType materialProductType;

    @Field("genetic_material_type")
    private GeneticMaterialType geneticMaterialType;

    @Field("performance_related_output_type")
    private PerformanceRelatedOutputType performanceRelatedOutputType;

    // Set only for a NON_RESEARCH_PRESENTATION: true when the event lists one of the authors as
    // an invited speaker.
    @Field("invited_talk")
    private Boolean invitedTalk;

    @Field("intellectual_property_type")
    private IntellectualPropertyType intellectualPropertyType;

    @Field("thesis_grantor")
    private ExportOrganisationUnit thesisGrantor;

    @Field("external_thesis_grantor_name")
    private List<ExportMultilingualContent> externalThesisGrantorName;

    @Field("acronym")
    private List<ExportMultilingualContent> acronym;

    @Field("document_files")
    private List<ExportDocumentFile> documentFiles = new ArrayList<>();

    @Field("research_output")
    private List<Integer> researchOutput = new ArrayList<>();

    @Field("is_archived")
    private Boolean isArchived;

    @Field("official_file_name")
    private String officialFileName;

    @Field("substituted_by")
    private Integer substitutedBy;

    // IDs of the research areas, sorted. Pushed as links to the research area snapshots.
    @Field("research_area_ids")
    private List<Integer> researchAreaIds = new ArrayList<>();

    // IDs of the fundings that paid for this document, sorted. Filled from the project snapshots.
    @Field("funding_ids")
    private List<Integer> fundingIds = new ArrayList<>();
}
