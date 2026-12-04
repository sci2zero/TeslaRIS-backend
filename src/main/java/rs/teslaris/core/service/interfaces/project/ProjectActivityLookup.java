package rs.teslaris.core.service.interfaces.project;

import java.util.List;
import rs.teslaris.core.dto.project.ProjectParticipationPeriodDTO;

/**
 * Gives modules that must not depend on the project module the periods in which a person or
 * organisation unit took part in projects. Implemented there.
 * <p>
 * Projects without a start date are left out, and so are hidden projects when the request is
 * anonymous.
 */
public interface ProjectActivityLookup {

    List<ProjectParticipationPeriodDTO> findParticipationPeriodsForPerson(Integer personId);

    /**
     * Includes the contributions of every organisation unit in the sub-hierarchy of the given one.
     */
    List<ProjectParticipationPeriodDTO> findParticipationPeriodsForOrganisationUnit(
        Integer organisationUnitId);
}
