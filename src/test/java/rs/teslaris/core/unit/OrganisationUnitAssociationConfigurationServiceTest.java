package rs.teslaris.core.unit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.springframework.boot.test.context.SpringBootTest;
import rs.teslaris.core.dto.institution.OrganisationUnitAssociationConfigurationDTO;
import rs.teslaris.core.model.institution.OrganisationUnit;
import rs.teslaris.core.model.institution.OrganisationUnitAssociationConfiguration;
import rs.teslaris.core.repository.institution.OrganisationUnitAssociationConfigurationRepository;
import rs.teslaris.core.service.impl.institution.OrganisationUnitAssociationConfigurationServiceImpl;
import rs.teslaris.core.service.interfaces.institution.OrganisationUnitService;

@SpringBootTest
class OrganisationUnitAssociationConfigurationServiceTest {

    @Mock
    private OrganisationUnitAssociationConfigurationRepository
        associationConfigurationRepository;

    @Mock
    private OrganisationUnitService organisationUnitService;

    @InjectMocks
    private OrganisationUnitAssociationConfigurationServiceImpl service;


    @Test
    void shouldReturnConfigurationWhenConfigurationExists() {
        //given
        var organisationUnitId = 1;
        var existingConfiguration = new OrganisationUnitAssociationConfiguration();
        existingConfiguration.setShowOutputs(false);
        existingConfiguration.setShowProjects(true);
        existingConfiguration.setShowResearchInfrastructure(false);
        existingConfiguration.setIncludeBySpecifiedAffiliation(true);
        existingConfiguration.setIncludeByEmploymentDuringContribution(false);
        existingConfiguration.setIncludeByCurrentEmployment(true);

        when(associationConfigurationRepository.findConfigurationForOrganisationUnit(
            organisationUnitId))
            .thenReturn(Optional.of(existingConfiguration));

        //when
        var result = service.readConfigurationForOrganisationUnit(organisationUnitId);

        //then
        assertThat(result.showOutputs()).isFalse();
        assertThat(result.showProjects()).isTrue();
        assertThat(result.showResearchInfrastructure()).isFalse();
        assertThat(result.includeBySpecifiedAffiliation()).isTrue();
        assertThat(result.includeByEmploymentDuringContribution()).isFalse();
        assertThat(result.includeByCurrentEmployment()).isTrue();
    }

    @Test
    void shouldReturnDefaultConfigurationWhenConfigurationDoesNotExist() {
        //given
        var organisationUnitId = 2;
        when(associationConfigurationRepository.findConfigurationForOrganisationUnit(
            organisationUnitId))
            .thenReturn(Optional.empty());

        //when
        var result = service.readConfigurationForOrganisationUnit(organisationUnitId);

        //then
        assertThat(result.showOutputs()).isTrue();
        assertThat(result.showProjects()).isTrue();
        assertThat(result.showResearchInfrastructure()).isTrue();
        assertThat(result.includeBySpecifiedAffiliation()).isTrue();
        assertThat(result.includeByEmploymentDuringContribution()).isTrue();
        assertThat(result.includeByCurrentEmployment()).isTrue();
    }

    @Test
    void shouldUpdateConfigurationWhenConfigurationExists() {
        //given
        var organisationUnitId = 3;
        var dto = new OrganisationUnitAssociationConfigurationDTO(false, true, false, false,
            true, false);

        var existingConfiguration = new OrganisationUnitAssociationConfiguration();
        existingConfiguration.setShowOutputs(true);
        existingConfiguration.setShowProjects(false);
        existingConfiguration.setShowResearchInfrastructure(true);
        existingConfiguration.setIncludeBySpecifiedAffiliation(true);
        existingConfiguration.setIncludeByEmploymentDuringContribution(true);
        existingConfiguration.setIncludeByCurrentEmployment(true);

        when(associationConfigurationRepository.findConfigurationForOrganisationUnit(
            organisationUnitId))
            .thenReturn(Optional.of(existingConfiguration));

        //when
        var result = service.saveConfiguration(dto, organisationUnitId);

        //then
        assertThat(result).isEqualTo(dto);
        assertThat(existingConfiguration.getShowOutputs()).isFalse();
        assertThat(existingConfiguration.getShowProjects()).isTrue();
        assertThat(existingConfiguration.getShowResearchInfrastructure()).isFalse();
        assertThat(existingConfiguration.getIncludeBySpecifiedAffiliation()).isFalse();
        assertThat(existingConfiguration.getIncludeByEmploymentDuringContribution()).isTrue();
        assertThat(existingConfiguration.getIncludeByCurrentEmployment()).isFalse();
        verify(associationConfigurationRepository).findConfigurationForOrganisationUnit(
            organisationUnitId);
    }

    @Test
    void shouldCreateNewConfigurationWhenConfigurationDoesNotExist() {
        //given
        var organisationUnitId = 4;
        var dto = new OrganisationUnitAssociationConfigurationDTO(true, false, true, false,
            false, true);

        var organisationUnit = new OrganisationUnit();
        organisationUnit.setId(organisationUnitId);

        when(associationConfigurationRepository.findConfigurationForOrganisationUnit(
            organisationUnitId))
            .thenReturn(Optional.empty());
        when(organisationUnitService.findOrganisationUnitById(organisationUnitId))
            .thenReturn(organisationUnit);

        //when
        var result = service.saveConfiguration(dto, organisationUnitId);

        //then
        assertThat(result).isEqualTo(dto);
        verify(associationConfigurationRepository).findConfigurationForOrganisationUnit(
            organisationUnitId);
        verify(organisationUnitService).findOrganisationUnitById(organisationUnitId);
    }
}

