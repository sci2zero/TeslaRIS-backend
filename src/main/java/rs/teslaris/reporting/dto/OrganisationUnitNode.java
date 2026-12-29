package rs.teslaris.reporting.dto;

public record OrganisationUnitNode(
    String id,
    String nameSr,
    String nameOther,
    Integer symbolSize,
    Integer value,
    Integer category
) {
}
