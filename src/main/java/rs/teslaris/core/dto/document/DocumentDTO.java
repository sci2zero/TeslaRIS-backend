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
import rs.teslaris.core.dto.commontypes.FlexibleDateDTO;
import rs.teslaris.core.dto.commontypes.MultilingualContentDTO;
import rs.teslaris.core.dto.commontypes.ResearchAreaHierarchyDTO;
import rs.teslaris.core.dto.commontypes.SdgGoalScoreDTO;
import rs.teslaris.core.model.document.PublicationStatus;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class DocumentDTO {

    private Integer id;

    private Integer oldId;

    @Valid
    @NotNull(message = "You have to provide a title.")
    private List<MultilingualContentDTO> title;

    @Valid
    @NotNull(message = "You have to provide a subtitle.")
    private List<MultilingualContentDTO> subTitle;

    @Valid
    @NotNull(message = "You have to provide a description.")
    private List<MultilingualContentDTO> description;

    @Valid
    @NotNull(message = "You have to provide keywords.")
    private List<MultilingualContentDTO> keywords;

    @Valid
    @NotNull(message = "You have to provide contributions.")
    private List<PersonDocumentContributionDTO> contributions = new ArrayList<>();

    @NotNull(message = "You have to provide a list of URIs.")
    private Set<String> uris;

    @Valid
    private FlexibleDateDTO documentDate;

    private String doi;

    private String scopusId;

    private String openAlexId;

    private String webOfScienceId;

    private String handleId;

    private String arxivId;

    private String pubmedId;

    private String ssrnId;

    private String nationalId;

    @Positive(message = "Event Id must be a positive number.")
    private Integer eventId;

    @Positive(message = "Country ID must be a positive number.")
    private Integer countryId;

    private List<MultilingualContentDTO> geoSpaceDescription = new ArrayList<>();

    private List<MultilingualContentDTO> chronologicalSpaceDescription = new ArrayList<>();

    private List<MultilingualContentDTO> city = new ArrayList<>();

    private List<MultilingualContentDTO> edition = new ArrayList<>();

    private Boolean peerReviewed = false;

    private Boolean openAccess = false;

    private PublicationStatus publicationStatus;

    private Boolean authorReprint;

    private Set<Integer> researchAreasId = new HashSet<>();

    @Valid
    private List<SdgGoalScoreDTO> sdgs;

    // Used only for responses

    private List<ResearchAreaHierarchyDTO> researchAreas = new ArrayList<>();

    private List<DocumentFileResponseDTO> fileItems = new ArrayList<>();

    private List<DocumentFileResponseDTO> proofs = new ArrayList<>();

    private Boolean isMetadataValid;

    private Boolean areFilesValid;

    private Boolean isArchived;

    private List<MultilingualContentDTO> remark = new ArrayList<>();

    private String note;

    private List<MultilingualContentDTO> countryName = new ArrayList<>();
}
