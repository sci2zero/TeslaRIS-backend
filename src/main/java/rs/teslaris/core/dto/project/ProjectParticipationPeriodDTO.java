package rs.teslaris.core.dto.project;

import java.time.LocalDate;

/**
 * One contribution of a person or organisation unit to a project, together with the project's
 * own date range. Used to compute the period in which the contributor took part in the project.
 */
public record ProjectParticipationPeriodDTO(
    Integer projectId,
    LocalDate projectDateFrom,
    LocalDate projectDateTo,
    LocalDate contributionDateFrom,
    LocalDate contributionDateTo
) {
}
