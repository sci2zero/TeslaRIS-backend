package rs.teslaris.researchinfrastructure.converter;

import rs.teslaris.core.converter.commontypes.MultilingualContentConverter;
import rs.teslaris.core.converter.commontypes.ResearchAreaConverter;
import rs.teslaris.core.converter.document.DocumentFileConverter;
import rs.teslaris.core.converter.person.PersonContributionConverter;
import rs.teslaris.researchinfrastructure.dto.PersonResearchInfrastructureContributionDTO;
import rs.teslaris.researchinfrastructure.model.PersonResearchInfrastructureContribution;

public class PersonResearchInfrastructureContributionConverter {

    public static PersonResearchInfrastructureContributionDTO toDTO(
        PersonResearchInfrastructureContribution contribution) {
        var dto = new PersonResearchInfrastructureContributionDTO();

        PersonContributionConverter.setCommonFields(dto, contribution);

        dto.setContributionType(contribution.getContributionType());
        dto.setFavorite(contribution.getFavorite());
        dto.setKeywords(
            MultilingualContentConverter.getMultilingualContentDTO(contribution.getKeywords()));
        contribution.getResearchAreas().forEach(researchArea -> {
            dto.getResearchAreasId().add(researchArea.getId());
            dto.getResearchAreas().add(ResearchAreaConverter.toDTO(researchArea));
        });
        dto.setDateFrom(contribution.getDateFrom());
        dto.setDateTo(contribution.getDateTo());
        dto.setUris(contribution.getUris());
        dto.setIsMainContributor(contribution.getIsMainContributor());
        dto.setIsInvitedContributor(contribution.getIsInvitedContributor());
        dto.setProofs(contribution.getProofs().stream()
            .map(DocumentFileConverter::toDTO).toList());

        return dto;
    }
}
