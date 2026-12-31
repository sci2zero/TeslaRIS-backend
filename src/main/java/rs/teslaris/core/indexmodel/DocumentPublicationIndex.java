package rs.teslaris.core.indexmodel;


import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.persistence.Id;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.elasticsearch.annotations.Document;
import org.springframework.data.elasticsearch.annotations.Field;
import org.springframework.data.elasticsearch.annotations.FieldType;
import org.springframework.data.elasticsearch.annotations.Setting;
import rs.teslaris.core.util.functional.Triple;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Document(indexName = "document_publication")
@Setting(settingPath = "/configuration/index-config.json")
public class DocumentPublicationIndex implements ExternallyEnrichable, PubliclyVisibleIndex {

    @Id
    private String id;

    @JsonAlias("title_sr")
    @Field(type = FieldType.Text, name = "title_sr", store = true, analyzer = "serbian", searchAnalyzer = "serbian")
    private String titleSr;

    @Field(type = FieldType.Keyword, name = "title_sr_sortable", normalizer = "serbian_normalizer")
    private String titleSrSortable;

    @JsonAlias("title_other")
    @Field(type = FieldType.Text, name = "title_other", store = true, analyzer = "english", searchAnalyzer = "english")
    private String titleOther;

    @Field(type = FieldType.Keyword, name = "title_other_sortable", normalizer = "english_normalizer")
    private String titleOtherSortable;

    @Field(type = FieldType.Text, name = "description_sr", analyzer = "serbian", searchAnalyzer = "serbian")
    private String descriptionSr;

    @Field(type = FieldType.Text, name = "description_other", analyzer = "english", searchAnalyzer = "english")
    private String descriptionOther;

    @Field(type = FieldType.Keyword, name = "keywords_sr", store = true,
        normalizer = "serbian_normalizer")
    private String keywordsSr;

    @Field(type = FieldType.Keyword, name = "keywords_other", store = true,
        normalizer = "english_normalizer")
    private String keywordsOther;

    @Field(type = FieldType.Text, name = "full_text_sr", analyzer = "serbian", searchAnalyzer = "serbian")
    private String fullTextSr;

    @Field(type = FieldType.Text, name = "full_text_other", analyzer = "english", searchAnalyzer = "english")
    private String fullTextOther;

    @Field(type = FieldType.Integer, name = "author_ids", store = true)
    private List<Integer> authorIds = new ArrayList<>();

    @Field(type = FieldType.Text, name = "author_names", store = true, analyzer = "serbian_simple", searchAnalyzer = "serbian_simple")
    private String authorNames = "";

    @Field(type = FieldType.Keyword, name = "author_names_sortable")
    private String authorNamesSortable = "";

    @Field(type = FieldType.Integer, name = "editor_ids", store = true)
    private List<Integer> editorIds = new ArrayList<>();

    @Field(type = FieldType.Text, name = "editor_names", store = true, analyzer = "serbian_simple", searchAnalyzer = "serbian_simple")
    private String editorNames = "";

    @Field(type = FieldType.Integer, name = "reviewer_ids", store = true)
    private List<Integer> reviewerIds = new ArrayList<>();

    @Field(type = FieldType.Integer, name = "board_member_ids", store = true)
    private List<Integer> boardMemberIds = new ArrayList<>();

    @Field(type = FieldType.Integer, name = "board_president_id", store = true)
    private Integer boardPresidentId;

    @Field(type = FieldType.Text, name = "reviewer_names", store = true, analyzer = "serbian_simple", searchAnalyzer = "serbian_simple")
    private String reviewerNames = "";

    @Field(type = FieldType.Text, name = "board_member_names", store = true, analyzer = "serbian_simple", searchAnalyzer = "serbian_simple")
    private String boardMemberNames = "";

    @Field(type = FieldType.Text, name = "board_president_name", store = true, analyzer = "serbian_simple", searchAnalyzer = "serbian_simple")
    private String boardPresidentName = "";

    @Field(type = FieldType.Integer, name = "advisor_ids", store = true)
    private List<Integer> advisorIds = new ArrayList<>();

    @Field(type = FieldType.Text, name = "advisor_names", store = true, analyzer = "serbian_simple", searchAnalyzer = "serbian_simple")
    private String advisorNames = "";

    @Field(type = FieldType.Integer, name = "presenter_ids", store = true)
    private List<Integer> presenterIds = new ArrayList<>();

    @Field(type = FieldType.Integer, name = "translator_ids", store = true)
    private List<Integer> translatorIds = new ArrayList<>();

    @Field(type = FieldType.Integer, name = "assistant_staff_ids", store = true)
    private List<Integer> assistantStaffIds = new ArrayList<>();

    @Field(type = FieldType.Integer, name = "arguer_ids", store = true)
    private List<Integer> arguerIds = new ArrayList<>();

    @Field(type = FieldType.Integer, name = "owner_ids", store = true)
    private List<Integer> ownerIds = new ArrayList<>();

    @Field(type = FieldType.Integer, name = "associated_editor_ids", store = true)
    private List<Integer> associatedEditorIds = new ArrayList<>();

    @Field(type = FieldType.Integer, name = "invited_editor_ids", store = true)
    private List<Integer> invitedEditorIds = new ArrayList<>();

    @Field(type = FieldType.Integer, name = "year", store = true)
    private Integer year;

    @Field(type = FieldType.Keyword, name = "type", store = true)
    private String type;

    @Field(type = FieldType.Keyword, name = "publication_type", store = true)
    private String publicationType;

    @Field(type = FieldType.Integer, name = "publication_series_id", store = true)
    private Integer publicationSeriesId;

    @Field(type = FieldType.Integer, name = "event_id", store = true)
    private Integer eventId;

    @Field(type = FieldType.Integer, name = "proceedings_id", store = true)
    private Integer proceedingsId;

    @Field(type = FieldType.Integer, name = "publisher_id", store = true)
    private Integer publisherId;

    @Field(type = FieldType.Integer, name = "journal_id", store = true)
    private Integer journalId;

    @Field(type = FieldType.Integer, name = "monograph_id", store = true)
    private Integer monographId;

    @Field(type = FieldType.Integer, name = "databaseId", store = true)
    private Integer databaseId;

    @Field(type = FieldType.Keyword, name = "doi", store = true, normalizer = "doi_normalizer")
    private String doi;

    @Field(type = FieldType.Keyword, name = "scopus_id", store = true)
    private String scopusId;

    @Field(type = FieldType.Keyword, name = "open_alex_id", store = true)
    private String openAlexId;

    @Field(type = FieldType.Keyword, name = "web_of_science_id", store = true)
    private String webOfScienceId;

    @Field(type = FieldType.Integer, name = "organisation_unit_ids", store = true)
    private List<Integer> organisationUnitIds = new ArrayList<>();

    @Field(type = FieldType.Integer, name = "organisation_unit_ids_specified", store = true)
    private List<Integer> organisationUnitIdsSpecified = new ArrayList<>();

    @Field(type = FieldType.Integer, name = "organisation_unit_ids_year_of_publication", store = true)
    private List<Integer> organisationUnitIdsYearOfPublication = new ArrayList<>();

    @Field(type = FieldType.Integer, name = "organisation_unit_ids_active", store = true)
    private List<Integer> organisationUnitIdsActive = new ArrayList<>();

    @Field(type = FieldType.Integer, name = "claimer_ids", store = true)
    private List<Integer> claimerIds = new ArrayList<>();

    @Field(type = FieldType.Integer, name = "claimer_ordinals", store = true)
    private List<Integer> claimerOrdinals = new ArrayList<>();

    @Field(type = FieldType.Date, name = "last_edited")
    private Date lastEdited;

    @Field(type = FieldType.Date, name = "created_at")
    private Date createdAt;

    @Field(type = FieldType.Integer, name = "assessed_by", store = true)
    private List<Integer> assessedBy = new ArrayList<>();

    @Field(type = FieldType.Object, name = "commission_assessment_groups")
    private List<Triple<Integer, String, Boolean>> commissionAssessmentGroups = new ArrayList<>();

    @Field(type = FieldType.Object, name = "commission_assessments")
    private List<Triple<Integer, String, Boolean>> commissionAssessments = new ArrayList<>();

    @Field(type = FieldType.Integer, name = "research_outputs", store = true)
    private List<Integer> researchOutputIds = new ArrayList<>();

    @Field(type = FieldType.Date, name = "topic_acceptance_date", store = true)
    private LocalDate topicAcceptanceDate;

    @Field(type = FieldType.Date, name = "thesis_defence_date", store = true)
    private LocalDate thesisDefenceDate;

    @Field(type = FieldType.Date, name = "topic_acceptance_date_end", store = true)
    private LocalDate topicAcceptanceDateEnd;

    @Field(type = FieldType.Date, name = "thesis_defence_date_end", store = true)
    private LocalDate thesisDefenceDateEnd;

    @Field(type = FieldType.Date, name = "public_review_start_dates", store = true)
    private List<LocalDate> publicReviewStartDates = new ArrayList<>();

    @Field(type = FieldType.Date, name = "public_review_end_dates", store = true)
    private List<LocalDate> publicReviewEndDates = new ArrayList<>();

    @Field(type = FieldType.Keyword, name = "scientific_field_sr", store = true)
    private String scientificFieldSr;

    @Field(type = FieldType.Keyword, name = "scientific_field_other", store = true)
    private String scientificFieldOther;

    @Field(type = FieldType.Date, name = "latest_public_review_start_date", store = true)
    private LocalDate latestPublicReviewStartDate;

    @Field(type = FieldType.Boolean, name = "is_on_public_review", store = true)
    private Boolean isOnPublicReview;

    @Field(type = FieldType.Boolean, name = "is_on_public_review_shortened", store = true)
    private Boolean isOnPublicReviewShortened;

    @Field(type = FieldType.Boolean, name = "is_public_review_completed", store = true)
    private Boolean isPublicReviewCompleted;

    @Field(type = FieldType.Integer, name = "thesis_institution_id", store = true)
    private Integer thesisInstitutionId;

    @Field(type = FieldType.Text, name = "thesis_institution_name_sr", store = true, analyzer = "serbian", searchAnalyzer = "serbian")
    private String thesisInstitutionNameSr;

    @Field(type = FieldType.Text, name = "thesis_institution_name_other", store = true, analyzer = "english", searchAnalyzer = "english")
    private String thesisInstitutionNameOther;

    @Field(type = FieldType.Text, name = "thesis_author_name", store = true, analyzer = "serbian_simple", searchAnalyzer = "serbian_simple")
    private String thesisAuthorName;

    @Field(type = FieldType.Boolean, name = "is_open_access", store = true)
    private Boolean isOpenAccess;

    @Field(type = FieldType.Keyword, name = "wordcloud_tokens_sr", normalizer = "serbian_normalizer")
    private List<String> wordcloudTokensSr = new ArrayList<>();

    @Field(type = FieldType.Keyword, name = "wordcloud_tokens_other", normalizer = "english_normalizer")
    private List<String> wordcloudTokensOther = new ArrayList<>();

    @Field(type = FieldType.Boolean, name = "is_approved", store = true)
    private Boolean isApproved = false;

    @Field(type = FieldType.Boolean, name = "are_files_valid", store = true)
    private Boolean areFilesValid;

    @Field(type = FieldType.Keyword, name = "internal_identifiers", store = true)
    private Set<String> internalIdentifiers = new HashSet<>();

    @Field(type = FieldType.Boolean, name = "author_reprint", store = true)
    private Boolean authorReprint;

    @Field(type = FieldType.Keyword, name = "apa", index = false)
    private String apa;

    @Field(type = FieldType.Nested, name = "assessment_points")
    private List<Triple<Integer, Integer, Double>> assessmentPoints = new ArrayList<>();

    @Field(type = FieldType.Long, name = "total_citations", store = true)
    private Long totalCitations;

    @Field(type = FieldType.Boolean, name = "contains_files", store = true)
    private Boolean containsFiles;

    @Field(type = FieldType.Boolean, name = "is_archived", store = true)
    private Boolean isArchived;

    @Field(type = FieldType.Boolean, name = "is_added_to_registry_book", store = true)
    private Boolean isAddedToRegistryBook;

    @Field(type = FieldType.Boolean, name = "has_sr_content", store = true)
    private Boolean hasSrContent;

    @Field(type = FieldType.Integer, name = "number_of_pages", store = true)
    private Integer numberOfPages;

    @Field(type = FieldType.Boolean, name = "has_publications", store = true)
    private Boolean hasPublications;

    @Field(type = FieldType.Boolean, name = "has_contributions", store = true)
    private Boolean hasContributions;

    @Field(type = FieldType.Boolean, name = "is_substituted", store = true)
    private Boolean isSubstituted;

    @Field(type = FieldType.Integer, name = "substitute_for", store = true)
    private Integer substituteFor;

    @Field(type = FieldType.Integer, name = "substituted_by", store = true)
    private Integer substitutedBy;

    @Field(type = FieldType.Integer, name = "project_id", store = true)
    private Integer projectId;

    @Field(type = FieldType.Integer, name = "activities_count", store = true)
    private Integer activitiesCount;

    @Field(type = FieldType.Boolean, name = "is_publicly_visible", store = true)
    private Boolean isPubliclyVisible = true;

    @Field(type = FieldType.Boolean, name = "is_publicly_visible_dl", store = true)
    private Boolean isPubliclyVisibleDl;

    @Field(type = FieldType.Keyword, name = "sdgs", store = true)
    private List<String> sdgs = new ArrayList<>();
}
