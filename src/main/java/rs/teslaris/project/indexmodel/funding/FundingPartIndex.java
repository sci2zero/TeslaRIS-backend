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
public class FundingPartIndex {

    @JsonAlias("funding_part_id")
    @Field(type = FieldType.Integer, name = "funding_part_id")
    private Integer fundingPartId;

    @Field(type = FieldType.Double, name = "amount")
    private Double amount;

    @JsonAlias("currency_code")
    @Field(type = FieldType.Keyword, name = "currency_code")
    private String currencyCode;

    @JsonAlias("organisation_unit_id")
    @Field(type = FieldType.Integer, name = "organisation_unit_id")
    private Integer organisationUnitId;

    @JsonAlias("person_id")
    @Field(type = FieldType.Integer, name = "person_id")
    private Integer personId;

    @JsonAlias("investigation_role")
    @Field(type = FieldType.Keyword, name = "investigation_role")
    private String investigationRole;

    @JsonAlias("organisation_unit_hierarchy_ids")
    @Field(type = FieldType.Integer, name = "organisation_unit_hierarchy_ids")
    private List<Integer> organisationUnitHierarchyIds = new ArrayList<>();
}
