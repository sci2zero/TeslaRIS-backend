package rs.teslaris.project.service.impl.project;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rs.teslaris.core.dto.project.ProjectParticipationPeriodDTO;
import rs.teslaris.core.service.interfaces.institution.OrganisationUnitService;
import rs.teslaris.core.service.interfaces.project.ProjectActivityLookup;
import rs.teslaris.core.util.visibility.PublicVisibility;
import rs.teslaris.project.repository.project.ProjectRepository;

@Service
@RequiredArgsConstructor
public class ProjectActivityLookupImpl implements ProjectActivityLookup {

    private final ProjectRepository projectRepository;

    private final OrganisationUnitService organisationUnitService;


    @Override
    @Transactional(readOnly = true)
    public List<ProjectParticipationPeriodDTO> findParticipationPeriodsForPerson(
        Integer personId) {
        return projectRepository.findParticipationPeriodsForPerson(personId,
            !PublicVisibility.isAnonymousRequest());
    }

    @Override
    @Transactional(readOnly = true)
    public List<ProjectParticipationPeriodDTO> findParticipationPeriodsForOrganisationUnit(
        Integer organisationUnitId) {
        var organisationUnitIds =
            organisationUnitService.getOrganisationUnitIdsFromSubHierarchy(organisationUnitId);

        return projectRepository.findParticipationPeriodsForOrganisationUnits(
            organisationUnitIds, !PublicVisibility.isAnonymousRequest());
    }
}
