package rs.teslaris.project.converter.funding;

import java.util.Objects;
import rs.teslaris.core.converter.commontypes.FlexibleDateConverter;
import rs.teslaris.core.converter.commontypes.MultilingualContentConverter;
import rs.teslaris.core.converter.commontypes.SdgGoalScoreConverter;
import rs.teslaris.core.converter.document.DocumentFileConverter;
import rs.teslaris.core.dto.commontypes.MonetaryAmountDTO;
import rs.teslaris.project.dto.funding.FundingApplicationDTO;
import rs.teslaris.project.model.funding.FundingApplication;

public class FundingApplicationConverter {

    public static FundingApplicationDTO toDTO(FundingApplication fundingApplication) {
        var dto = new FundingApplicationDTO();

        dto.setId(fundingApplication.getId());

        if (Objects.nonNull(fundingApplication.getProject())) {
            dto.setProjectId(fundingApplication.getProject().getId());
        }

        if (Objects.nonNull(fundingApplication.getFundingCall())) {
            dto.setFundingCallId(fundingApplication.getFundingCall().getId());
        }

        if (Objects.nonNull(fundingApplication.getRevisedFundingApplication())) {
            dto.setRevisedFundingApplicationId(
                fundingApplication.getRevisedFundingApplication().getId());
        }

        if (Objects.nonNull(fundingApplication.getFunding())) {
            dto.setFundingId(fundingApplication.getFunding().getId());
        }

        fundingApplication.getOtherFundingSources().forEach(
            fundingPart -> dto.getOtherFundingSources()
                .add(FundingPartConverter.toDTO(fundingPart)));

        if (Objects.nonNull(fundingApplication.getRequestedAmount())) {
            dto.setRequestedAmount(new MonetaryAmountDTO());
            dto.getRequestedAmount().setAmount(
                fundingApplication.getRequestedAmount().getAmount());
            dto.getRequestedAmount().setCurrencyId(
                fundingApplication.getRequestedAmount().getCurrency().getId());
            dto.getRequestedAmount().setCurrencyCode(
                fundingApplication.getRequestedAmount().getCurrency().getCode());
            dto.getRequestedAmount().setCurrencySymbol(
                fundingApplication.getRequestedAmount().getCurrency().getSymbol());
        }

        dto.setDescription(MultilingualContentConverter.getMultilingualContentDTO(
            fundingApplication.getDescription()));

        dto.setResponseSummary(MultilingualContentConverter.getMultilingualContentDTO(
            fundingApplication.getResponseSummary()));
        dto.setSdgs(SdgGoalScoreConverter.toDTO(fundingApplication.getSdgs()));

        dto.setSubmissionDate(FlexibleDateConverter.toDTO(fundingApplication.getSubmissionDate()));
        dto.setReviewDateFrom(FlexibleDateConverter.toDTO(fundingApplication.getReviewDateFrom()));
        dto.setReviewDateTo(FlexibleDateConverter.toDTO(fundingApplication.getReviewDateTo()));
        dto.setDecisionDate(FlexibleDateConverter.toDTO(fundingApplication.getDecisionDate()));
        dto.setRevisedProposalOrNextRoundDeadlineDate(FlexibleDateConverter.toDTO(
            fundingApplication.getRevisedProposalOrNextRoundDeadlineDate()));
        dto.setResult(fundingApplication.getResult());

        fundingApplication.getDocuments().forEach(
            document -> dto.getDocuments().add(DocumentFileConverter.toDTO(document)));

        if (Objects.nonNull(fundingApplication.getSubmitter())) {
            dto.setSubmitterId(fundingApplication.getSubmitter().getId());
        }

        return dto;
    }
}
