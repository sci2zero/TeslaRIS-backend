package rs.teslaris.thesislibrary.dto;

import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import rs.teslaris.core.model.document.ThesisType;

public record ThesisSearchRequestDTO(
    @NotNull(message = "You have to provide search tokens.")
    List<String> tokens,
    List<Integer> facultyIds,
    List<Integer> authorIds,
    List<Integer> advisorIds,
    List<Integer> boardMemberIds,
    List<Integer> boardPresidentIds,
    List<ThesisType> thesisTypes,
    Boolean showOnlyOpenAccess,
    LocalDate dateFrom,
    LocalDate dateTo
) {

    public ThesisSearchRequestDTO {
        facultyIds = Objects.requireNonNullElse(facultyIds, List.of());
        authorIds = Objects.requireNonNullElse(authorIds, List.of());
        advisorIds = Objects.requireNonNullElse(advisorIds, List.of());
        boardMemberIds = Objects.requireNonNullElse(boardMemberIds, List.of());
        boardPresidentIds = Objects.requireNonNullElse(boardPresidentIds, List.of());
        thesisTypes = Objects.requireNonNullElse(thesisTypes, List.of());
        showOnlyOpenAccess = Objects.requireNonNullElse(showOnlyOpenAccess, false);
    }
}
