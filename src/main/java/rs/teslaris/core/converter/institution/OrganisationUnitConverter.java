package rs.teslaris.core.converter.institution;

import java.util.Objects;
import java.util.stream.Collectors;
import org.springframework.security.core.context.SecurityContextHolder;
import rs.teslaris.core.converter.commontypes.FlexibleDateConverter;
import rs.teslaris.core.converter.commontypes.GeoLocationConverter;
import rs.teslaris.core.converter.commontypes.MultilingualContentConverter;
import rs.teslaris.core.converter.commontypes.ResearchAreaConverter;
import rs.teslaris.core.converter.person.ContactConverter;
import rs.teslaris.core.dto.institution.OrganisationUnitDTO;
import rs.teslaris.core.dto.person.PostalAddressDTO;
import rs.teslaris.core.model.document.ThesisType;
import rs.teslaris.core.model.institution.OrganisationUnit;

public class OrganisationUnitConverter {

    public static OrganisationUnitDTO toDTO(OrganisationUnit organisationUnit) {
        var dto = new OrganisationUnitDTO();
        dto.setId(organisationUnit.getId());

        dto.setName(MultilingualContentConverter.getMultilingualContentDTO(
            organisationUnit.getName()));

        dto.setNameAbbreviation(MultilingualContentConverter.getMultilingualContentDTO(
            organisationUnit.getNameAbbreviation()));
        dto.setDescription(MultilingualContentConverter.getMultilingualContentDTO(
            organisationUnit.getDescription()));

        dto.setKeyword(MultilingualContentConverter.getMultilingualContentDTO(
            organisationUnit.getKeyword()));

        organisationUnit.getResearchAreas().forEach(researchArea -> {
            dto.getResearchAreas().add(ResearchAreaConverter.toDTO(researchArea));
            dto.getResearchAreasId().add(researchArea.getId());
        });

        dto.setLocation(GeoLocationConverter.toDTO(organisationUnit.getLocation()));
        dto.setContact(ContactConverter.toDTO(organisationUnit.getContact()));
        dto.setScopusAfid(organisationUnit.getScopusAfid());
        dto.setOpenAlexId(organisationUnit.getOpenAlexId());
        dto.setRor(organisationUnit.getRor());
        dto.setRinggold(organisationUnit.getRinggold());
        dto.setFundref(organisationUnit.getFundref());
        dto.setIsni(organisationUnit.getIsni());
        dto.setTaxNumber(organisationUnit.getTaxNumber());
        dto.setFctId(organisationUnit.getFctId());
        dto.setGrid(organisationUnit.getGrid());
        dto.setWikidata(organisationUnit.getWikidata());
        dto.setNationalId(organisationUnit.getNationalId());
        dto.setUris(organisationUnit.getUris());
        dto.setAllowedThesisTypes(
            organisationUnit.getAllowedThesisTypes().stream().map(ThesisType::valueOf).collect(
                Collectors.toSet()));
        dto.setSector(organisationUnit.getSector());
        dto.setStartup(organisationUnit.getStartup());
        dto.setNumberOfEmployees(organisationUnit.getNumberOfEmployees());
        dto.setDateEstablished(FlexibleDateConverter.toDTO(organisationUnit.getDateEstablished()));
        dto.setDateDissolved(FlexibleDateConverter.toDTO(organisationUnit.getDateDissolved()));
        dto.setActive(Objects.requireNonNullElse(organisationUnit.getActive(), false));

        if (Objects.nonNull(organisationUnit.getPostalAddress())) {
            dto.setPostalAddress(new PostalAddressDTO());
            dto.getPostalAddress().setStreetAndNumber(
                MultilingualContentConverter.getMultilingualContentDTO(
                    organisationUnit.getPostalAddress().getStreetAndNumber()));
            dto.getPostalAddress().setCity(
                MultilingualContentConverter.getMultilingualContentDTO(
                    organisationUnit.getPostalAddress().getCity()));
            dto.getPostalAddress().setState(
                MultilingualContentConverter.getMultilingualContentDTO(
                    organisationUnit.getPostalAddress().getState()));
            dto.getPostalAddress()
                .setPostalNumber(organisationUnit.getPostalAddress().getPostalNumber());
        }

        dto.setClientInstitutionCris(
            Objects.nonNull(organisationUnit.getIsClientInstitutionCris()) ?
                organisationUnit.getIsClientInstitutionCris() : false);
        dto.setValidatingEmailDomainCris(
            Objects.nonNull(organisationUnit.getCrisConfig()) ?
                organisationUnit.getCrisConfig().getValidateEmailDomain() : false);
        dto.setAllowingSubdomainsCris(
            Objects.nonNull(organisationUnit.getCrisConfig()) ?
                organisationUnit.getCrisConfig().getAllowSubdomains() : false);
        dto.setInstitutionEmailDomainCris(
            Objects.nonNull(organisationUnit.getCrisConfig()) ?
                organisationUnit.getCrisConfig().getInstitutionEmailDomain() : "");

        dto.setClientInstitutionDl(
            Objects.nonNull(organisationUnit.getIsClientInstitutionDl()) ?
                organisationUnit.getIsClientInstitutionDl() : false);
        dto.setValidatingEmailDomainDl(
            Objects.nonNull(organisationUnit.getDlConfig()) ?
                organisationUnit.getDlConfig().getValidateEmailDomain() : false);
        dto.setAllowingSubdomainsDl(
            Objects.nonNull(organisationUnit.getDlConfig()) ?
                organisationUnit.getDlConfig().getAllowSubdomains() : false);
        dto.setInstitutionEmailDomainDl(
            Objects.nonNull(organisationUnit.getDlConfig()) ?
                organisationUnit.getDlConfig().getInstitutionEmailDomain() : "");

        dto.setLegalEntity(
            Objects.nonNull(organisationUnit.getLegalEntity()) ? organisationUnit.getLegalEntity() :
                false);

        if (Objects.nonNull(organisationUnit.getLogo())) {
            dto.setLogoServerFilename(organisationUnit.getLogo().getImageServerName());
            dto.setLogoBackgroundHex(organisationUnit.getLogo().getBackgroundHex());
        }

        filterSensitiveData(dto);

        return dto;
    }

    public static OrganisationUnitDTO toDTO(OrganisationUnit organisationUnit,
                                            OrganisationUnit superOrganisationUnit) {
        var response = toDTO(organisationUnit);
        response.setSuperInstitutionId(superOrganisationUnit.getId());
        response.setSuperInstitutionName(
            MultilingualContentConverter.getMultilingualContentDTO(
                superOrganisationUnit.getName()));

        return response;
    }

    private static void filterSensitiveData(OrganisationUnitDTO organisationUnitResponse) {
        var authentication = SecurityContextHolder.getContext().getAuthentication();

        if (Objects.isNull(authentication) || !authentication.isAuthenticated() ||
            (authentication.getPrincipal() instanceof String &&
                authentication.getPrincipal().equals("anonymousUser"))) {
            organisationUnitResponse.getContact().setPhoneNumber("");
        }
    }
}
