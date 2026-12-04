package rs.teslaris.exporter.model.common;

import java.util.ArrayList;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import rs.teslaris.core.model.person.Sex;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "personExports")
public class ExportPerson extends BaseExportEntity {

    @Field("name")
    private ExportPersonName name;

    @Field("biography")
    private List<ExportMultilingualContent> biography = new ArrayList<>();

    @Field("keywords")
    private List<ExportMultilingualContent> keywords = new ArrayList<>();

    @Field("identifiers")
    private List<ExportEntityIdentifier> identifiers = new ArrayList<>();

    @Field("orcid")
    private String orcid;

    @Field("scopus_id")
    private String scopusAuthorId;

    @Field("open_alex")
    private String openAlexId;

    @Field("sex")
    private Sex sex;

    @Field("electronic_addresses")
    private List<String> electronicAddresses = new ArrayList<>();

    @Field("employments")
    private List<ExportEmployment> employments = new ArrayList<>();

    // Employments that ended. Only the VIVO push reads them, so the OAI-PMH sets do not change.
    @Field("past_employments")
    private List<ExportEmployment> pastEmployments = new ArrayList<>();

    @Field("educations")
    private List<ExportEducation> educations = new ArrayList<>();

    // IDs of the research areas, sorted. Pushed as links to the research area snapshots.
    @Field("research_area_ids")
    private List<Integer> researchAreaIds = new ArrayList<>();
}
