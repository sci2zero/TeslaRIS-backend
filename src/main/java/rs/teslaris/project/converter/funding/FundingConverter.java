package rs.teslaris.project.converter.funding;

import java.util.Objects;
import rs.teslaris.core.converter.commontypes.FlexibleDateConverter;
import rs.teslaris.core.converter.commontypes.MultilingualContentConverter;
import rs.teslaris.core.converter.document.DocumentFileConverter;
import rs.teslaris.core.dto.commontypes.MonetaryAmountDTO;
import rs.teslaris.core.dto.funding.FundingDTO;
import rs.teslaris.project.model.funding.Funding;

public class FundingConverter {

    public static FundingDTO toDTO(Funding funding) {
        var dto = new FundingDTO();

        dto.setId(funding.getId());
        dto.setInternalIdentifiers(funding.getInternalIdentifiers());
        dto.setOldIds(funding.getOldIds());
        dto.setMergedIds(funding.getMergedIds());
        dto.setDoi(funding.getDoi());
        dto.setGrantAgreementId(funding.getGrantAgreementId());
        dto.setUris(funding.getUris());
        dto.setFundingTypes(funding.getFundingTypes());
        dto.setFundingLocationType(funding.getFundingLocationType());
        dto.setCompetitive(funding.getCompetitive());
        dto.setRenewable(funding.getRenewable());
        dto.setDateSubmitted(FlexibleDateConverter.toDTO(funding.getDateSubmitted()));
        dto.setDateAwarded(FlexibleDateConverter.toDTO(funding.getDateAwarded()));
        dto.setDateFrom(FlexibleDateConverter.toDTO(funding.getDateFrom()));
        dto.setDateTo(FlexibleDateConverter.toDTO(funding.getDateTo()));
        dto.setOaMandated(funding.getOaMandated());
        dto.setOaMandateUrl(funding.getOaMandateUrl());
        dto.setInternalInvestment(funding.getInternalInvestment());

        if (Objects.nonNull(funding.getProject())) {
            dto.setProjectId(funding.getProject().getId());
        }

        if (Objects.nonNull(funding.getFunder())) {
            dto.setFunderId(funding.getFunder().getId());
        }

        if (Objects.nonNull(funding.getFundingCall())) {
            dto.setFundingCallId(funding.getFundingCall().getId());
        }

        if (Objects.nonNull(funding.getInvolvement())) {
            dto.setInvolvementId(funding.getInvolvement().getId());
        }

        mapTranslations(funding, dto);
        mapCollectionsAndAmount(funding, dto);

        return dto;
    }

    private static void mapTranslations(Funding funding, FundingDTO dto) {
        dto.setName(MultilingualContentConverter.getMultilingualContentDTO(funding.getName()));
        dto.setDescription(
            MultilingualContentConverter.getMultilingualContentDTO(funding.getDescription()));
        dto.setNameAbbreviation(
            MultilingualContentConverter.getMultilingualContentDTO(funding.getNameAbbreviation()));
        dto.setKeywords(
            MultilingualContentConverter.getMultilingualContentDTO(funding.getKeywords()));
        dto.setDisplayCall(
            MultilingualContentConverter.getMultilingualContentDTO(funding.getDisplayCall()));
        dto.setDisplayProgram(
            MultilingualContentConverter.getMultilingualContentDTO(funding.getDisplayProgram()));
        dto.setDisplayFunder(
            MultilingualContentConverter.getMultilingualContentDTO(funding.getDisplayFunder()));
    }

    private static void mapCollectionsAndAmount(Funding funding, FundingDTO dto) {
        funding.getAgreements()
            .forEach(f -> dto.getAgreements().add(DocumentFileConverter.toDTO(f)));
        funding.getFundingParts()
            .forEach(fp -> dto.getFundingParts().add(FundingPartConverter.toDTO(fp)));
        funding.getResearchAreas().forEach(ra -> dto.getResearchAreasId().add(ra.getId()));

        if (Objects.nonNull(funding.getAmount())) {
            dto.setAmount(new MonetaryAmountDTO());
            dto.getAmount().setAmount(funding.getAmount().getAmount());
            dto.getAmount().setCurrencyId(funding.getAmount().getCurrency().getId());
            dto.getAmount().setCurrencyCode(funding.getAmount().getCurrency().getCode());
            dto.getAmount().setCurrencySymbol(funding.getAmount().getCurrency().getSymbol());
        }
    }

}
