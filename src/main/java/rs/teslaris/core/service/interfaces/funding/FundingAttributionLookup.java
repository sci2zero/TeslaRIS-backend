package rs.teslaris.core.service.interfaces.funding;

import java.util.Collection;
import java.util.List;
import rs.teslaris.core.dto.funding.FundingDrillDownRowDTO;
import rs.teslaris.core.dto.funding.FundingPartAttributionDTO;

/**
 * Gives the attributed funding parts to modules that must not depend on the project module.
 */
public interface FundingAttributionLookup {

    /**
     * Uses the unit share of PI and Co-PI contributions and direct parts not in role OTHER.
     */
    List<FundingPartAttributionDTO> findForPerson(Integer personId);

    List<FundingPartAttributionDTO> findForOrganisationUnit(Integer organisationUnitId);

    List<FundingDrillDownRowDTO> findDrillDownRows(Collection<FundingPartAttributionDTO> parts);
}
