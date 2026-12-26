package rs.teslaris.researchinfrastructure.dto;

import java.util.ArrayList;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import rs.teslaris.core.dto.commontypes.MultilingualContentDTO;
import rs.teslaris.core.dto.document.DocumentFileResponseDTO;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructureDocumentType;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructureKind;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ResearchInfrastructureDocumentResponseDTO {

    private Integer id;

    private Integer researchInfrastructureId;

    private List<MultilingualContentDTO> researchInfrastructureName = new ArrayList<>();

    private ResearchInfrastructureKind researchInfrastructureKind;

    private Integer documentId;

    private String documentTitleSr;

    private String documentTitleOther;

    private String documentType;

    private ResearchInfrastructureDocumentType relationType;

    private List<MultilingualContentDTO> relationDescription = new ArrayList<>();

    private List<DocumentFileResponseDTO> proofs = new ArrayList<>();
}
