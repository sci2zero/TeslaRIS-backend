package rs.teslaris.core.dto.commontypes;

import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import rs.teslaris.core.model.commontypes.ExportableEndpointType;
import rs.teslaris.core.util.visibility.VisibilityFilter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class TableExportRequestDTO {

    private List<String> columns;

    private List<Integer> exportEntityIds;

    private Boolean exportMaxPossibleAmount;

    private Integer bulkExportOffset;

    private String exportLanguage;

    private ExportFileType exportFileType;

    private ExportableEndpointType endpointType;

    private List<String> endpointTokenParameters;

    private Boolean showPublic;

    private Boolean showHidden;

    public VisibilityFilter toVisibilityFilter() {
        return new VisibilityFilter(showPublic, showHidden);
    }
}
