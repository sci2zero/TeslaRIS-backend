package rs.teslaris.researchinfrastructure.converter;

import java.util.Objects;
import rs.teslaris.core.converter.commontypes.FlexibleDateConverter;
import rs.teslaris.core.converter.commontypes.MultilingualContentConverter;
import rs.teslaris.core.converter.document.DocumentFileConverter;
import rs.teslaris.core.converter.person.PersonNameConverter;
import rs.teslaris.researchinfrastructure.dto.OrganisationUnitResearchInfrastructureContributionDTO;
import rs.teslaris.researchinfrastructure.model.OrganisationUnitResearchInfrastructureContribution;

public class OrganisationUnitResearchInfrastructureContributionConverter {

    public static OrganisationUnitResearchInfrastructureContributionDTO toDTO(
        OrganisationUnitResearchInfrastructureContribution contribution) {
        var dto = new OrganisationUnitResearchInfrastructureContributionDTO();

        dto.setId(contribution.getId());

        if (Objects.nonNull(contribution.getOrganisationUnit())) {
            dto.setOrganisationUnitId(contribution.getOrganisationUnit().getId());
            dto.setOrganisationUnitName(MultilingualContentConverter.getMultilingualContentDTO(
                contribution.getOrganisationUnit().getName()));
        }

        dto.setDisplayOrganisationUnit(MultilingualContentConverter.getMultilingualContentDTO(
            contribution.getDisplayOrganisationUnit()));
        dto.setContributionDescription(MultilingualContentConverter.getMultilingualContentDTO(
            contribution.getContributionDescription()));
        dto.setContributionType(contribution.getContributionType());
        dto.setOrderNumber(contribution.getOrderNumber());
        dto.setDateFrom(FlexibleDateConverter.toDTO(contribution.getDateFrom()));
        dto.setDateTo(FlexibleDateConverter.toDTO(contribution.getDateTo()));
        dto.setUris(contribution.getUris());
        dto.setIsMainContributor(contribution.isMainContributor());
        dto.setFavorite(contribution.getFavorite());

        var contactPerson = contribution.getContactPerson();
        if (Objects.nonNull(contactPerson)) {
            dto.setContactPersonId(contactPerson.getId());

            if (Objects.nonNull(contactPerson.getName())) {
                dto.setContactPersonName(PersonNameConverter.toDTO(contactPerson.getName()));
            }
        }

        dto.setProofs(contribution.getProofs().stream()
            .map(DocumentFileConverter::toDTO).toList());

        return dto;
    }
}
