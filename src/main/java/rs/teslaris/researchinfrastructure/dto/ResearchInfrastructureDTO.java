package rs.teslaris.researchinfrastructure.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import rs.teslaris.core.dto.commontypes.FlexibleDateDTO;
import rs.teslaris.core.dto.commontypes.GeoLocationDTO;
import rs.teslaris.core.dto.commontypes.MultilingualContentDTO;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructureKind;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ResearchInfrastructureDTO {

    private Integer id;

    private Set<String> internalIdentifiers = new HashSet<>();

    private Set<String> oldIds = new HashSet<>();

    private Set<String> mergedIds = new HashSet<>();

    @Valid
    @NotNull(message = "You have to provide a research infrastructure name.")
    @NotEmpty(message = "You have to provide a research infrastructure name.")
    private List<MultilingualContentDTO> name;

    @Valid
    private List<MultilingualContentDTO> nameAbbreviation = new ArrayList<>();

    @Valid
    private List<MultilingualContentDTO> description = new ArrayList<>();

    @Valid
    private List<MultilingualContentDTO> keywords = new ArrayList<>();

    private Set<Integer> researchAreasId = new HashSet<>();

    private Set<String> uris = new HashSet<>();

    @NotNull(message = "You have to provide a kind.")
    private ResearchInfrastructureKind kind;

    private Set<Integer> typeIds = new HashSet<>();

    private List<GeoLocationDTO> locations = new ArrayList<>();

    @Valid
    private List<MultilingualContentDTO> accessInformation = new ArrayList<>();

    private Set<String> manufacturerNames = new HashSet<>();

    private String modelName;

    @Valid
    private List<MultilingualContentDTO> modelDescription = new ArrayList<>();

    @Valid
    private List<MultilingualContentDTO> measuredVariables = new ArrayList<>();

    @Valid
    private FlexibleDateDTO dateCommissioned;

    @Valid
    private FlexibleDateDTO dateDecommissioned;

    // Initial contributions, read only on creation
    @Valid
    private List<PersonResearchInfrastructureContributionDTO> persons = new ArrayList<>();

    @Valid
    private List<OrganisationUnitResearchInfrastructureContributionDTO> organisations =
        new ArrayList<>();
}
