package rs.teslaris.core.dto.project;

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
import rs.teslaris.core.annotation.ValidDateRange;
import rs.teslaris.core.dto.commontypes.FlexibleDateDTO;
import rs.teslaris.core.dto.commontypes.MonetaryAmountDTO;
import rs.teslaris.core.dto.commontypes.MultilingualContentDTO;
import rs.teslaris.core.dto.commontypes.SdgGoalScoreDTO;
import rs.teslaris.core.dto.funding.FundingDTO;
import rs.teslaris.core.model.project.ProjectCollaborationType;
import rs.teslaris.core.model.project.ProjectResearchType;
import rs.teslaris.core.model.project.ProjectStatus;

@ValidDateRange(from = "dateFrom", to = "dateTo")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ProjectDTO {

    private Integer id;

    private Set<String> internalIdentifiers = new HashSet<>();

    private Set<String> oldIds = new HashSet<>();

    private String importSource;

    private Set<String> mergedIds = new HashSet<>();

    private String doi;

    private String raid;

    private String nationalId;

    @Valid
    @NotNull(message = "You have to provide a project name.")
    @NotEmpty(message = "You have to provide a project name.")
    private List<MultilingualContentDTO> name;

    private List<MultilingualContentDTO> description = new ArrayList<>();

    private List<MultilingualContentDTO> nameAbbreviation = new ArrayList<>();

    private List<MultilingualContentDTO> keywords = new ArrayList<>();

    private Set<Integer> researchAreasId = new HashSet<>();

    @Valid
    private List<SdgGoalScoreDTO> sdgs;


    private Set<String> uris = new HashSet<>();

    @Valid
    private FlexibleDateDTO dateFrom;

    @Valid
    private FlexibleDateDTO dateTo;

    @NotNull(message = "You have to provide a project status.")
    private ProjectStatus status;

    private ProjectCollaborationType collaborationType;

    private ProjectResearchType researchType;

    private Boolean notFunded;

    private MonetaryAmountDTO costs;

    @Valid
    private List<PersonProjectContributionDTO> persons = new ArrayList<>();

    @Valid
    private List<OrganisationUnitProjectContributionDTO> organisations = new ArrayList<>();

    // only for DOI based creation
    private FundingDTO funding;

    @Valid
    private List<ProjectsRelationDTO> relations = new ArrayList<>();
}
