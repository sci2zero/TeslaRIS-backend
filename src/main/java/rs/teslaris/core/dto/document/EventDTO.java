package rs.teslaris.core.dto.document;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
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
import rs.teslaris.core.dto.commontypes.MultilingualContentDTO;
import rs.teslaris.core.dto.commontypes.ResearchAreaHierarchyDTO;
import rs.teslaris.core.indexmodel.EventType;

@ValidDateRange(from = "dateFrom", to = "dateTo")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class EventDTO {

    private Integer id;

    private Integer oldId;

    @NotNull(message = "You have to provide name.")
    private List<MultilingualContentDTO> name;

    @NotNull(message = "You have to provide nameAbbreviation.")
    private List<MultilingualContentDTO> nameAbbreviation;

    @NotNull(message = "You have to provide description.")
    private List<MultilingualContentDTO> description;

    @NotNull(message = "You have to provide keywords.")
    private List<MultilingualContentDTO> keywords;

    @NotNull(message = "You have to provide serial event information.")
    private Boolean serialEvent;

    @Valid
    private FlexibleDateDTO dateFrom;

    @Valid
    private FlexibleDateDTO dateTo;

    @Positive(message = "Country ID must be a positive number")
    private Integer countryId;

    @NotNull(message = "You have to provide place.")
    private List<MultilingualContentDTO> place;

    @NotNull(message = "You have to provide display organizer.")
    private List<MultilingualContentDTO> displayOrganizer = new ArrayList<>();

    @NotNull(message = "You have to provide contribution list.")
    @Valid
    private List<PersonEventContributionDTO> contributions = new ArrayList<>();

    private Set<String> uris;

    @NotNull(message = "You have to provide research area IDs.")
    private Set<Integer> researchAreasId = new HashSet<>();

    // used only for responses

    private List<ResearchAreaHierarchyDTO> researchAreas = new ArrayList<>();

    private EventType eventType;
}
