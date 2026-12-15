package rs.teslaris.core.applicationevent;

public record FundingReindexRequestEvent(
    Integer fundingId,
    Integer projectId
) {

    public static FundingReindexRequestEvent forFunding(Integer fundingId) {
        return new FundingReindexRequestEvent(fundingId, null);
    }

    public static FundingReindexRequestEvent forProject(Integer projectId) {
        return new FundingReindexRequestEvent(null, projectId);
    }
}
