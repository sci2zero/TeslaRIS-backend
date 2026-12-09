package rs.teslaris.core.service.interfaces.institution;

import org.springframework.stereotype.Service;
import rs.teslaris.core.dto.institution.OrganisationUnitAssociationConfigurationDTO;
import rs.teslaris.core.model.institution.OrganisationUnitAssociationConfiguration;
import rs.teslaris.core.service.interfaces.JPAService;

@Service
public interface OrganisationUnitAssociationConfigurationService
    extends JPAService<OrganisationUnitAssociationConfiguration> {

    OrganisationUnitAssociationConfigurationDTO readConfigurationForOrganisationUnit(
        Integer organisationUnitId);

    OrganisationUnitAssociationConfigurationDTO saveConfiguration(
        OrganisationUnitAssociationConfigurationDTO dto, Integer organisationUnitId);
}
