package rs.teslaris.project.converter.funding;

import java.util.Objects;
import rs.teslaris.core.converter.commontypes.FlexibleDateConverter;
import rs.teslaris.core.converter.commontypes.MultilingualContentConverter;
import rs.teslaris.core.converter.commontypes.ResearchAreaConverter;
import rs.teslaris.core.converter.document.DocumentFileConverter;
import rs.teslaris.core.dto.commontypes.MonetaryAmountDTO;
import rs.teslaris.project.dto.funding.FundingProgramDTO;
import rs.teslaris.project.model.funding.FundingProgram;

public class FundingProgramConverter {

    public static FundingProgramDTO toDTO(FundingProgram fundingProgram) {
        var dto = new FundingProgramDTO();

        dto.setId(fundingProgram.getId());
        dto.setName(
            MultilingualContentConverter.getMultilingualContentDTO(fundingProgram.getName()));
        dto.setDescription(MultilingualContentConverter.getMultilingualContentDTO(
            fundingProgram.getDescription()));
        dto.setObjectives(
            MultilingualContentConverter.getMultilingualContentDTO(fundingProgram.getObjectives()));
        dto.setNameAbbreviation(MultilingualContentConverter.getMultilingualContentDTO(
            fundingProgram.getNameAbbreviation()));
        dto.setKeywords(
            MultilingualContentConverter.getMultilingualContentDTO(fundingProgram.getKeywords()));

        fundingProgram.getResearchAreas().forEach(researchArea -> {
            dto.getResearchAreasId().add(researchArea.getId());
            dto.getResearchAreas().add(ResearchAreaConverter.toDTO(researchArea));
        });

        if (Objects.nonNull(fundingProgram.getTotalAmount())) {
            dto.setTotalAmount(new MonetaryAmountDTO());
            dto.getTotalAmount().setAmount(fundingProgram.getTotalAmount().getAmount());
            dto.getTotalAmount()
                .setCurrencyId(fundingProgram.getTotalAmount().getCurrency().getId());
            dto.getTotalAmount()
                .setCurrencyCode(fundingProgram.getTotalAmount().getCurrency().getCode());
            dto.getTotalAmount()
                .setCurrencySymbol(fundingProgram.getTotalAmount().getCurrency().getSymbol());
        }

        dto.setFundingTypes(fundingProgram.getTypes());
        dto.setUris(fundingProgram.getUris());
        dto.setDateFrom(FlexibleDateConverter.toDTO(fundingProgram.getDateFrom()));
        dto.setDateTo(FlexibleDateConverter.toDTO(fundingProgram.getDateTo()));

        if (Objects.nonNull(fundingProgram.getFunder())) {
            dto.setFunderId(fundingProgram.getFunder().getId());
            dto.setFunderName(MultilingualContentConverter.getMultilingualContentDTO(
                fundingProgram.getFunder().getName()));
        }

        dto.setOaMandated(fundingProgram.getOaMandated());
        dto.setOaMandateUrl(fundingProgram.getOaMandateUrl());

        fundingProgram.getProgramDocuments().forEach(
            fileItem -> dto.getFileItems().add(DocumentFileConverter.toDTO(fileItem)));

        return dto;
    }
}
