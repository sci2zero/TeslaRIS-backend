package rs.teslaris.project.unit;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import jakarta.servlet.http.HttpServletRequest;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.aspectj.lang.ProceedingJoinPoint;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.springframework.boot.test.context.SpringBootTest;
import rs.teslaris.core.annotation.aspect.AspectUtil;
import rs.teslaris.core.dto.project.ProjectDTO;
import rs.teslaris.core.service.interfaces.institution.OrganisationUnitService;
import rs.teslaris.core.service.interfaces.user.UserService;
import rs.teslaris.core.util.exceptionhandling.exception.CantEditException;
import rs.teslaris.core.util.institution.OrganisationUnitAssociationCalculator.OrganisationUnitAssociation;
import rs.teslaris.core.util.jwt.JwtUtil;
import rs.teslaris.project.annotation.ProjectEditCheck;
import rs.teslaris.project.annotation.aspect.ProjectEditCheckAspect;
import rs.teslaris.project.model.project.Project;
import rs.teslaris.project.repository.project.ProjectDocumentRepository;
import rs.teslaris.project.repository.project.ProjectEventRepository;
import rs.teslaris.project.service.interfaces.project.ProjectService;
import rs.teslaris.project.util.ProjectScopeCalculator;

@SpringBootTest
public class ProjectEditCheckAspectTest {

    private static final Integer USER_ID = 1;

    private static final Integer EDITOR_INSTITUTION_ID = 5;

    private static final Integer PROJECT_ID = 7;

    @Mock
    private ProjectService projectService;

    @Mock
    private ProjectDocumentRepository projectDocumentRepository;

    @Mock
    private ProjectEventRepository projectEventRepository;

    @Mock
    private OrganisationUnitService organisationUnitService;

    @Mock
    private ProjectScopeCalculator projectScopeCalculator;

    @Mock
    private UserService userService;

    @Mock
    private JwtUtil tokenUtil;

    @Mock
    private ProceedingJoinPoint joinPoint;

    @InjectMocks
    private ProjectEditCheckAspect projectEditCheckAspect;

    private final Project project = new Project();


    @BeforeEach
    public void setUp() {
        when(tokenUtil.extractUserIdFromToken("token")).thenReturn(USER_ID);
        when(userService.getPersonIdForUser(USER_ID)).thenReturn(100);
        when(userService.findOrganisationUnitIdForUser(USER_ID)).thenReturn(
            EDITOR_INSTITUTION_ID);
        when(organisationUnitService.getOrganisationUnitIdsFromSubHierarchy(
            EDITOR_INSTITUTION_ID)).thenReturn(List.of(EDITOR_INSTITUTION_ID, 6));
        when(projectService.getContributorIds(PROJECT_ID)).thenReturn(List.of(11));
        when(projectService.findOne(PROJECT_ID)).thenReturn(project);
    }

    private void loggedInAs(String role) {
        when(tokenUtil.extractUserRoleFromToken("token")).thenReturn(role);
    }

    private OrganisationUnitAssociation associatedOnlyBy(int criterion,
                                                         Set<Integer> institutionIds) {
        var criteria = new ArrayList<Set<Integer>>(List.of(Set.of(), Set.of(), Set.of(),
            Set.of()));
        criteria.set(criterion, institutionIds);
        return new OrganisationUnitAssociation(criteria.get(0), criteria.get(1),
            criteria.get(2), criteria.get(3));
    }

    private void checkEdit(String annotatedMethod) throws Throwable {
        var method = AnnotatedMethods.class.getDeclaredMethod(annotatedMethod);

        try (var aspectUtil = mockStatic(AspectUtil.class)) {
            aspectUtil.when(AspectUtil::getRequest).thenReturn(mock(HttpServletRequest.class));
            aspectUtil.when(() -> AspectUtil.extractToken(any())).thenReturn("token");
            aspectUtil.when(() -> AspectUtil.getMethod(joinPoint)).thenReturn(method);
            aspectUtil.when(() -> AspectUtil.getUriVariables(any()))
                .thenReturn(Map.of("projectId", PROJECT_ID.toString()));

            projectEditCheckAspect.checkProjectEdit(joinPoint);
        }
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 1, 2, 3})
    public void shouldAllowInstitutionalEditorWhenProjectIsAssociatedByAnyCriterion(
        int criterion) throws Throwable {
        // given
        loggedInAs("INSTITUTIONAL_EDITOR");
        when(projectScopeCalculator.association(project)).thenReturn(
            associatedOnlyBy(criterion, Set.of(6)));

        // when
        checkEdit("edit");

        // then
        verify(joinPoint).proceed();
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 1, 2, 3})
    public void shouldDenyInstitutionalEditorWhenProjectIsAssociatedWithOtherInstitutions(
        int criterion) throws Throwable {
        // given
        loggedInAs("INSTITUTIONAL_EDITOR");
        when(projectScopeCalculator.association(project)).thenReturn(
            associatedOnlyBy(criterion, Set.of(9)));

        // when
        assertThrows(CantEditException.class, () -> checkEdit("edit"));

        // then
        verify(joinPoint, never()).proceed();
    }

    @Test
    public void shouldAllowInstitutionalEditorNotBoundToAnInstitution() throws Throwable {
        // given
        loggedInAs("INSTITUTIONAL_EDITOR");
        when(userService.findOrganisationUnitIdForUser(USER_ID)).thenReturn(null);

        // when
        checkEdit("edit");

        // then
        verify(joinPoint).proceed();
        verify(projectScopeCalculator, never()).association(any(Project.class));
    }

    @Test
    public void shouldNotCalculateAssociationForAdmin() throws Throwable {
        // given
        loggedInAs("ADMIN");

        // when
        checkEdit("edit");

        // then
        verify(joinPoint).proceed();
        verify(projectScopeCalculator, never()).association(any(Project.class));
    }

    @Test
    public void shouldCheckCreatedProjectByItsData() throws Throwable {
        // given
        loggedInAs("INSTITUTIONAL_EDITOR");
        var projectDTO = new ProjectDTO();
        when(joinPoint.getArgs()).thenReturn(new Object[] {projectDTO});
        when(projectScopeCalculator.association(projectDTO)).thenReturn(
            associatedOnlyBy(1, Set.of(EDITOR_INSTITUTION_ID)));

        // when
        checkEdit("create");

        // then
        verify(joinPoint).proceed();
        verify(projectService, never()).findOne(any());
    }

    private static class AnnotatedMethods {

        @ProjectEditCheck
        void edit() {
        }

        @ProjectEditCheck("CREATE")
        void create() {
        }
    }
}
