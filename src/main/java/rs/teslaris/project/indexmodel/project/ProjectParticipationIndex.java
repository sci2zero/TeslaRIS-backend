package rs.teslaris.project.indexmodel.project;

import com.fasterxml.jackson.annotation.JsonAlias;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.data.elasticsearch.annotations.Field;
import org.springframework.data.elasticsearch.annotations.FieldType;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ProjectParticipationIndex {

    @JsonAlias("person_id")
    @Field(type = FieldType.Integer, name = "person_id")
    private Integer personId;

    @JsonAlias("organisation_unit_id")
    @Field(type = FieldType.Integer, name = "organisation_unit_id")
    private Integer organisationUnitId;

    @JsonAlias("date_from")
    @Field(type = FieldType.Date, name = "date_from")
    private LocalDate dateFrom;

    @JsonAlias("date_to")
    @Field(type = FieldType.Date, name = "date_to")
    private LocalDate dateTo;

    @JsonAlias("organisation_unit_hierarchy_ids")
    @Field(type = FieldType.Integer, name = "organisation_unit_hierarchy_ids")
    private List<Integer> organisationUnitHierarchyIds = new ArrayList<>();
}
