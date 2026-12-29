package rs.teslaris.project.indexmodel.funding;

import com.fasterxml.jackson.annotation.JsonAlias;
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
public class FundingInvestigatorIndex {

    @JsonAlias("person_id")
    @Field(type = FieldType.Integer, name = "person_id")
    private Integer personId;

    @JsonAlias("contribution_type")
    @Field(type = FieldType.Keyword, name = "contribution_type")
    private String contributionType;

    @JsonAlias("institution_ids")
    @Field(type = FieldType.Integer, name = "institution_ids")
    private List<Integer> institutionIds = new ArrayList<>();
}
