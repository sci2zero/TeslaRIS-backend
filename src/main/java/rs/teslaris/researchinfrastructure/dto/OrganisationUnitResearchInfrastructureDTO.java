package rs.teslaris.researchinfrastructure.dto;

import java.util.ArrayList;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import rs.teslaris.researchinfrastructure.indexmodel.ResearchInfrastructureIndex;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructureAssociationPath;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class OrganisationUnitResearchInfrastructureDTO {

    private ResearchInfrastructureIndex researchInfrastructure;

    private ResearchInfrastructureAssociationPath associationPath;

    private List<OrganisationUnitResearchInfrastructureContributionDTO> directContributions =
        new ArrayList<>();

    private List<PersonResearchInfrastructureContributionDTO> personContributions =
        new ArrayList<>();
}
