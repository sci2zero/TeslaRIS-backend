package rs.teslaris.core.service.impl.institution;

import lombok.RequiredArgsConstructor;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rs.teslaris.core.dto.institution.OrganisationUnitAssociationConfigurationDTO;
import rs.teslaris.core.model.institution.OrganisationUnitAssociationConfiguration;
import rs.teslaris.core.repository.institution.OrganisationUnitAssociationConfigurationRepository;
import rs.teslaris.core.service.impl.JPAServiceImpl;
import rs.teslaris.core.service.interfaces.institution.OrganisationUnitAssociationConfigurationService;
import rs.teslaris.core.service.interfaces.institution.OrganisationUnitService;

@Service
@RequiredArgsConstructor
@Transactional
public class OrganisationUnitAssociationConfigurationServiceImpl
    extends JPAServiceImpl<OrganisationUnitAssociationConfiguration>
    implements OrganisationUnitAssociationConfigurationService {

    private final OrganisationUnitAssociationConfigurationRepository
        associationConfigurationRepository;

    private final OrganisationUnitService organisationUnitService;


    @Override
    protected JpaRepository<OrganisationUnitAssociationConfiguration, Integer>
    getEntityRepository() {
        return associationConfigurationRepository;
    }

    @Override
    public OrganisationUnitAssociationConfigurationDTO readConfigurationForOrganisationUnit(
        Integer organisationUnitId) {
        var configuration =
            associationConfigurationRepository.findConfigurationForOrganisationUnit(
                organisationUnitId);

        return configuration.map(
                associationConfiguration -> new OrganisationUnitAssociationConfigurationDTO(
                    associationConfiguration.getShowOutputs(),
                    associationConfiguration.getShowProjects(),
                    associationConfiguration.getShowResearchInfrastructure(),
                    associationConfiguration.getIncludeBySpecifiedAffiliation(),
                    associationConfiguration.getIncludeByEmploymentDuringContribution(),
                    associationConfiguration.getIncludeByCurrentEmployment()))
            .orElseGet(() -> new OrganisationUnitAssociationConfigurationDTO(true, true, true,
                true, true, true));
    }

    @Override
    public OrganisationUnitAssociationConfigurationDTO saveConfiguration(
        OrganisationUnitAssociationConfigurationDTO dto, Integer organisationUnitId) {
        var configuration =
            associationConfigurationRepository.findConfigurationForOrganisationUnit(
                organisationUnitId).orElseGet(() -> {
                var config = new OrganisationUnitAssociationConfiguration();
                config.setOrganisationUnit(
                    organisationUnitService.findOrganisationUnitById(organisationUnitId));
                return config;
            });

        configuration.setShowOutputs(dto.showOutputs());
        configuration.setShowProjects(dto.showProjects());
        configuration.setShowResearchInfrastructure(dto.showResearchInfrastructure());
        configuration.setIncludeBySpecifiedAffiliation(dto.includeBySpecifiedAffiliation());
        configuration.setIncludeByEmploymentDuringContribution(
            dto.includeByEmploymentDuringContribution());
        configuration.setIncludeByCurrentEmployment(dto.includeByCurrentEmployment());
        save(configuration);

        return dto;
    }
}
