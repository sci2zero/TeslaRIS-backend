package rs.teslaris.researchinfrastructure.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.ArrayList;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import rs.teslaris.core.dto.commontypes.MultilingualContentDTO;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructureDocumentType;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ResearchInfrastructureDocumentDTO {

    @NotNull(message = "You have to provide a document.")
    private Integer documentId;

    // Required only when the link is managed from the document side
    private Integer researchInfrastructureId;

    @NotNull(message = "You have to provide a relation type.")
    private ResearchInfrastructureDocumentType relationType;

    @Valid
    private List<MultilingualContentDTO> relationDescription = new ArrayList<>();
}
