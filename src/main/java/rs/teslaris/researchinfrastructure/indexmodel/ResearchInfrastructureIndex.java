package rs.teslaris.researchinfrastructure.indexmodel;

import com.fasterxml.jackson.annotation.JsonAlias;
import jakarta.persistence.Id;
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
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructureKind;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Document(indexName = "research_infrastructure")
@Setting(settingPath = "/configuration/index-config.json")
public class ResearchInfrastructureIndex implements PubliclyVisibleIndex {

    @Id
    private String id;

    @Field(type = FieldType.Integer, name = "databaseId", store = true)
    private Integer databaseId;

    @JsonAlias("name_sr")
    @Field(type = FieldType.Text, name = "name_sr", store = true, analyzer = "serbian",
        searchAnalyzer = "serbian")
    private String nameSr;

    @Field(type = FieldType.Keyword, name = "name_sr_sortable", normalizer = "serbian_normalizer")
    private String nameSrSortable;

    @JsonAlias("name_other")
    @Field(type = FieldType.Text, name = "name_other", store = true, analyzer = "english",
        searchAnalyzer = "english")
    private String nameOther;

    @Field(type = FieldType.Keyword, name = "name_other_sortable",
        normalizer = "english_normalizer")
    private String nameOtherSortable;

    @Field(type = FieldType.Text, name = "name_abbreviation_sr", store = true,
        analyzer = "serbian", searchAnalyzer = "serbian")
    private String nameAbbreviationSr;

    @Field(type = FieldType.Text, name = "name_abbreviation_other", store = true,
        analyzer = "english", searchAnalyzer = "english")
    private String nameAbbreviationOther;

    @Field(type = FieldType.Keyword, name = "kind")
    private ResearchInfrastructureKind kind;

    @Field(type = FieldType.Integer, name = "type_ids")
    private List<Integer> typeIds = new ArrayList<>();

    @Field(type = FieldType.Text, name = "type_names_sr", store = true, analyzer = "serbian",
        searchAnalyzer = "serbian")
    private String typeNamesSr;

    @Field(type = FieldType.Text, name = "type_names_other", store = true, analyzer = "english",
        searchAnalyzer = "english")
    private String typeNamesOther;

    @Field(type = FieldType.Text, name = "organisation_unit_names_sr", store = true,
        analyzer = "serbian", searchAnalyzer = "serbian")
    private String organisationUnitNamesSr;

    @Field(type = FieldType.Text, name = "organisation_unit_names_other", store = true,
        analyzer = "english", searchAnalyzer = "english")
    private String organisationUnitNamesOther;

    @Field(type = FieldType.Text, name = "location", store = true)
    private String location;

    @Field(type = FieldType.Integer, name = "person_ids")
    private List<Integer> personIds = new ArrayList<>();

    @Field(type = FieldType.Integer, name = "organisation_unit_ids")
    private List<Integer> organisationUnitIds = new ArrayList<>();

    @Field(type = FieldType.Integer, name = "person_contribution_institution_ids")
    private List<Integer> personContributionInstitutionIds = new ArrayList<>();

    @Field(type = FieldType.Integer, name = "organisation_unit_ids_direct")
    private List<Integer> organisationUnitIdsDirect = new ArrayList<>();

    @Field(type = FieldType.Integer, name = "organisation_unit_ids_specified")
    private List<Integer> organisationUnitIdsSpecified = new ArrayList<>();

    @Field(type = FieldType.Integer, name = "organisation_unit_ids_employment_during_contribution")
    private List<Integer> organisationUnitIdsEmploymentDuringContribution = new ArrayList<>();

    @Field(type = FieldType.Integer, name = "organisation_unit_ids_active")
    private List<Integer> organisationUnitIdsActive = new ArrayList<>();

    @Field(type = FieldType.Boolean, name = "is_publicly_visible", store = true)
    private Boolean isPubliclyVisible = true;
}
