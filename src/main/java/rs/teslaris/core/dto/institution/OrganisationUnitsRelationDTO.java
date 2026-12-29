package rs.teslaris.core.dto.institution;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import rs.teslaris.core.annotation.ValidDateRange;
import rs.teslaris.core.dto.commontypes.FlexibleDateDTO;
import rs.teslaris.core.dto.commontypes.MultilingualContentDTO;
import rs.teslaris.core.dto.document.DocumentFileDTO;
import rs.teslaris.core.model.institution.OrganisationUnitRelationType;

@ValidDateRange(from = "dateFrom", to = "dateTo")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class OrganisationUnitsRelationDTO {

    private Integer id;

    @Valid
    private List<MultilingualContentDTO> sourceAffiliationStatement;

    @Valid
    private List<MultilingualContentDTO> targetAffiliationStatement;

    @NotNull(message = "You have to provide a valid relation type.")
    private OrganisationUnitRelationType relationType;

    @Valid
    private FlexibleDateDTO dateFrom;

    @Valid
    private FlexibleDateDTO dateTo;

    @Valid
    private List<DocumentFileDTO> proofs;

    @Positive(message = "Organisation unit id must be a positive number.")
    private Integer sourceOrganisationUnitId;

    @Positive(message = "Organisation unit id must be a positive number.")
    private Integer targetOrganisationUnitId;
}
