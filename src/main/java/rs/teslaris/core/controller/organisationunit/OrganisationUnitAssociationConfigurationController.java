package rs.teslaris.core.controller.organisationunit;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import rs.teslaris.core.annotation.OrgUnitEditCheck;
import rs.teslaris.core.dto.institution.OrganisationUnitAssociationConfigurationDTO;
import rs.teslaris.core.service.interfaces.institution.OrganisationUnitAssociationConfigurationService;

@RestController
@RequestMapping("/api/organisation-unit/association-configuration")
@RequiredArgsConstructor
public class OrganisationUnitAssociationConfigurationController {

    private final OrganisationUnitAssociationConfigurationService
        organisationUnitAssociationConfigurationService;

    @GetMapping("/{organisationUnitId}")
    public OrganisationUnitAssociationConfigurationDTO readConfigurationForInstitution(
        @PathVariable Integer organisationUnitId) {
        return organisationUnitAssociationConfigurationService.readConfigurationForOrganisationUnit(
            organisationUnitId);
    }

    @PatchMapping("/{organisationUnitId}")
    @PreAuthorize("hasAuthority('SAVE_OU_OUTPUT_CONFIGURATION')")
    @OrgUnitEditCheck
    @ResponseStatus(HttpStatus.ACCEPTED)
    public OrganisationUnitAssociationConfigurationDTO saveConfigurationForInstitution(
        @PathVariable Integer organisationUnitId,
        @RequestBody @Valid OrganisationUnitAssociationConfigurationDTO configuration) {
        return organisationUnitAssociationConfigurationService.saveConfiguration(configuration,
            organisationUnitId);
    }
}
