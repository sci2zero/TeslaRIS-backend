package rs.teslaris.importer.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class IgnoredImportDTO {

    private String id;

    private String titleSr;

    private String titleOther;

    private String authorNames;

    private String type;

    private Integer year;

    private String doi;
}
