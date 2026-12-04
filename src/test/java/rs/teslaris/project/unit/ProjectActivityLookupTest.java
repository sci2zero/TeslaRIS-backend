package rs.teslaris.project.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import rs.teslaris.core.dto.project.ProjectParticipationPeriodDTO;
import rs.teslaris.core.service.interfaces.institution.OrganisationUnitService;
import rs.teslaris.project.repository.project.ProjectRepository;
import rs.teslaris.project.service.impl.project.ProjectActivityLookupImpl;

@SpringBootTest
public class ProjectActivityLookupTest {

    @Mock
    private ProjectRepository projectRepository;

    @Mock
    private OrganisationUnitService organisationUnitService;

    @InjectMocks
    private ProjectActivityLookupImpl projectActivityLookup;


    @AfterEach
    public void resetRequest() {
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    public void shouldIncludeHiddenProjectsOutsideOfRequest() {
        // given
        RequestContextHolder.resetRequestAttributes();
        var periods = List.of(new ProjectParticipationPeriodDTO(10, LocalDate.of(2022, 1, 1),
            null, null, null));
        when(projectRepository.findParticipationPeriodsForPerson(1, true)).thenReturn(periods);

        // when
        var result = projectActivityLookup.findParticipationPeriodsForPerson(1);

        // then
        assertEquals(periods, result);
    }

    @Test
    public void shouldExcludeHiddenProjectsForAnonymousRequest() {
        // given
        RequestContextHolder.setRequestAttributes(
            new ServletRequestAttributes(new MockHttpServletRequest()));
        var periods = List.of(new ProjectParticipationPeriodDTO(10, LocalDate.of(2022, 1, 1),
            null, null, null));
        when(projectRepository.findParticipationPeriodsForPerson(1, false)).thenReturn(periods);

        // when
        var result = projectActivityLookup.findParticipationPeriodsForPerson(1);

        // then
        assertEquals(periods, result);
    }

    @Test
    public void shouldIncludeSubUnitsOfOrganisationUnit() {
        // given
        RequestContextHolder.resetRequestAttributes();
        var subHierarchy = List.of(1, 2, 3);
        when(organisationUnitService.getOrganisationUnitIdsFromSubHierarchy(1))
            .thenReturn(subHierarchy);
        var periods = List.of(new ProjectParticipationPeriodDTO(10, LocalDate.of(2022, 1, 1),
            null, null, null));
        when(projectRepository.findParticipationPeriodsForOrganisationUnits(subHierarchy, true))
            .thenReturn(periods);

        // when
        var result = projectActivityLookup.findParticipationPeriodsForOrganisationUnit(1);

        // then
        assertEquals(periods, result);
    }
}
