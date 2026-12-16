package rs.teslaris.core.repository.institution;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import rs.teslaris.core.model.institution.OrganisationUnitAssociationConfiguration;

@Repository
public interface OrganisationUnitAssociationConfigurationRepository
    extends JpaRepository<OrganisationUnitAssociationConfiguration, Integer> {

    @Query("SELECT c FROM OrganisationUnitAssociationConfiguration c WHERE " +
        "c.organisationUnit.id = :organisationUnitId")
    Optional<OrganisationUnitAssociationConfiguration> findConfigurationForOrganisationUnit(
        Integer organisationUnitId);
}
