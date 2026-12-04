package rs.teslaris.core.dto.project;

import java.util.List;

/**
 * Project participation of a person or organisation unit within a year range.
 *
 * @param total        number of distinct projects active anywhere in the range
 * @param yearlyCounts number of distinct projects active in each year of the range
 * @param minYear      first year of any participation, regardless of the requested range
 * @param maxYear      last year of any participation, regardless of the requested range
 */
public record ProjectActivityDTO(
    Long total,
    List<YearlyProjectCount> yearlyCounts,
    Integer minYear,
    Integer maxYear
) {

    public record YearlyProjectCount(Integer year, Long count) {
    }
}
