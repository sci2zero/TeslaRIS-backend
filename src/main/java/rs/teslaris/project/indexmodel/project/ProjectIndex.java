package rs.teslaris.project.indexmodel.project;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.persistence.Id;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.elasticsearch.annotations.Document;
import org.springframework.data.elasticsearch.annotations.Field;
import org.springframework.data.elasticsearch.annotations.FieldType;
import org.springframework.data.elasticsearch.annotations.Setting;
import rs.teslaris.core.indexmodel.PubliclyVisibleIndex;
import rs.teslaris.core.model.project.ProjectStatus;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Document(indexName = "project")
@Setting(settingPath = "/configuration/index-config.json")
public class ProjectIndex implements PubliclyVisibleIndex {

    @Id
    private String id;

    @JsonAlias("name_sr")
    @Field(type = FieldType.Text, name = "name_sr", store = true, analyzer = "serbian", searchAnalyzer = "serbian")
    private String nameSr;

    @Field(type = FieldType.Keyword, name = "name_sr_sortable", normalizer = "serbian_normalizer")
    private String nameSrSortable;

    @JsonAlias("name_other")
    @Field(type = FieldType.Text, name = "name_other", store = true, analyzer = "english", searchAnalyzer = "english")
    private String nameOther;

    @Field(type = FieldType.Keyword, name = "name_other_sortable", normalizer = "english_normalizer")
    private String nameOtherSortable;

    @Field(type = FieldType.Text, name = "coordinator_name_sr", analyzer = "serbian", searchAnalyzer = "serbian")
    private String coordinatorNameSr;

    @Field(type = FieldType.Keyword, name = "coordinator_name_sr_sortable", normalizer = "serbian_normalizer")
    private String coordinatorNameSrSortable;

    @Field(type = FieldType.Text, name = "coordinator_name_other", analyzer = "english", searchAnalyzer = "english")
    private String coordinatorNameOther;

    @Field(type = FieldType.Keyword, name = "coordinator_name_other_sortable", normalizer = "english_normalizer")
    private String coordinatorNameOtherSortable;

    @Field(type = FieldType.Integer, name = "coordinatorId", store = true)
    private Integer coordinatorId;

    @Field(type = FieldType.Integer, name = "databaseId", store = true)
    private Integer databaseId;

    @Field(type = FieldType.Date, name = "date_from")
    private LocalDate dateFrom;

    @Field(type = FieldType.Keyword, name = "date_from_display", index = false)
    private String dateFromDisplay;

    @Field(type = FieldType.Date, name = "date_to")
    private LocalDate dateTo;

    @Field(type = FieldType.Keyword, name = "date_to_display", index = false)
    private String dateToDisplay;

    @Field(type = FieldType.Keyword, name = "status")
    private ProjectStatus status;

    @Field(type = FieldType.Boolean, name = "has_contributions")
    private boolean hasContributions;

    @Field(type = FieldType.Integer, name = "person_ids")
    private List<Integer> personIds = new ArrayList<>();

    @Field(type = FieldType.Integer, name = "organisation_unit_ids")
    private List<Integer> organisationUnitIds = new ArrayList<>();

    @Field(type = FieldType.Integer, name = "organisation_unit_ids_direct")
    private List<Integer> organisationUnitIdsDirect = new ArrayList<>();

    @Field(type = FieldType.Integer, name = "organisation_unit_ids_specified")
    private List<Integer> organisationUnitIdsSpecified = new ArrayList<>();

    @Field(type = FieldType.Integer, name = "organisation_unit_ids_employment_during_contribution")
    private List<Integer> organisationUnitIdsEmploymentDuringContribution = new ArrayList<>();

    @Field(type = FieldType.Integer, name = "organisation_unit_ids_active")
    private List<Integer> organisationUnitIdsActive = new ArrayList<>();

    @Field(type = FieldType.Nested, name = "participations")
    private List<ProjectParticipationIndex> participations = new ArrayList<>();

    @Field(type = FieldType.Integer, name = "activities_count", store = true)
    private Integer activitiesCount;

    @Field(type = FieldType.Boolean, name = "is_publicly_visible", store = true)
    private Boolean isPubliclyVisible = true;

    @Field(type = FieldType.Keyword, name = "sdgs", store = true)
    private List<String> sdgs = new ArrayList<>();
}
