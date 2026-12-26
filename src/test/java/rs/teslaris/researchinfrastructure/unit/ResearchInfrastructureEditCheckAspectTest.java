package rs.teslaris.researchinfrastructure.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.reflect.MethodSignature;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.servlet.HandlerMapping;
import rs.teslaris.core.service.interfaces.institution.OrganisationUnitService;
import rs.teslaris.core.service.interfaces.user.UserService;
import rs.teslaris.core.util.exceptionhandling.exception.CantEditException;
import rs.teslaris.core.util.institution.OrganisationUnitAssociationCalculator.OrganisationUnitAssociation;
import rs.teslaris.core.util.jwt.JwtUtil;
import rs.teslaris.researchinfrastructure.annotation.ResearchInfrastructureEditCheck;
import rs.teslaris.researchinfrastructure.annotation.aspect.ResearchInfrastructureEditCheckAspect;
import rs.teslaris.researchinfrastructure.dto.PersonResearchInfrastructureContributionDTO;
import rs.teslaris.researchinfrastructure.dto.ResearchInfrastructureDTO;
import rs.teslaris.researchinfrastructure.repository.PersonResearchInfrastructureContributionRepository;
import rs.teslaris.researchinfrastructure.service.interfaces.ResearchInfrastructureService;

@ExtendWith(MockitoExtension.class)
public class ResearchInfrastructureEditCheckAspectTest {

    @Mock
    private PersonResearchInfrastructureContributionRepository
        personResearchInfrastructureContributionRepository;

    @Mock
    private ResearchInfrastructureService researchInfrastructureService;

    @Mock
    private OrganisationUnitService organisationUnitService;

    @Mock
    private UserService userService;

    @Mock
    private JwtUtil tokenUtil;

    @Mock
    private ProceedingJoinPoint joinPoint;

    @Mock
    private MethodSignature signature;

    @InjectMocks
    private ResearchInfrastructureEditCheckAspect aspect;

    @BeforeEach
    void setUp() throws NoSuchMethodException {
        annotatedWith("edit");
        var request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer token");
        request.setAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE,
            Map.of("researchInfrastructureId", "5"));
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
        when(tokenUtil.extractUserIdFromToken("token")).thenReturn(1);
    }

    private void annotatedWith(String annotatedMethod) throws NoSuchMethodException {
        when(joinPoint.getSignature()).thenReturn(signature);
        when(signature.getMethod()).thenReturn(
            AnnotatedMethods.class.getDeclaredMethod(annotatedMethod));
    }

    private ResearchInfrastructureDTO creationRequestWithPersons(Integer... personIds) {
        var researchInfrastructureDTO = new ResearchInfrastructureDTO();
        for (var personId : personIds) {
            var contribution = new PersonResearchInfrastructureContributionDTO();
            contribution.setPersonId(personId);
            researchInfrastructureDTO.getPersons().add(contribution);
        }
        return researchInfrastructureDTO;
    }

    @AfterEach
    void tearDown() {
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    void shouldNotCalculateAssociationForAdmin() throws Throwable {
        when(tokenUtil.extractUserRoleFromToken("token")).thenReturn("ADMIN");
        when(joinPoint.proceed()).thenReturn("ok");

        assertEquals("ok", aspect.checkResearchInfrastructureEdit(joinPoint));
        verify(researchInfrastructureService, never()).calculateAssociation(anyInt());
    }

    @Test
    void shouldAllowResearcherWhoContributes() throws Throwable {
        when(tokenUtil.extractUserRoleFromToken("token")).thenReturn("RESEARCHER");
        when(userService.getPersonIdForUser(1)).thenReturn(10);
        when(personResearchInfrastructureContributionRepository.findContributorPersonIds(5))
            .thenReturn(List.of(10, 11));
        when(joinPoint.proceed()).thenReturn("ok");

        assertEquals("ok", aspect.checkResearchInfrastructureEdit(joinPoint));
    }

    @Test
    void shouldRejectResearcherWhoDoesNotContribute() throws Throwable {
        when(tokenUtil.extractUserRoleFromToken("token")).thenReturn("RESEARCHER");
        when(userService.getPersonIdForUser(1)).thenReturn(10);
        when(personResearchInfrastructureContributionRepository.findContributorPersonIds(5))
            .thenReturn(List.of(11));

        assertThrows(CantEditException.class,
            () -> aspect.checkResearchInfrastructureEdit(joinPoint));
        verify(joinPoint, never()).proceed();
    }

    private void editorOfInstitution(Integer institutionId) {
        when(tokenUtil.extractUserRoleFromToken("token")).thenReturn("INSTITUTIONAL_EDITOR");
        when(userService.findOrganisationUnitIdForUser(1)).thenReturn(institutionId);
    }

    private OrganisationUnitAssociation associatedOnlyBy(int criterion,
                                                         Set<Integer> institutionIds) {
        var criteria = new ArrayList<Set<Integer>>(List.of(Set.of(), Set.of(), Set.of(),
            Set.of()));
        criteria.set(criterion, institutionIds);
        return new OrganisationUnitAssociation(criteria.get(0), criteria.get(1),
            criteria.get(2), criteria.get(3));
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 1, 2, 3})
    void shouldAllowInstitutionalEditorWhenAssociatedByAnyCriterion(int criterion)
        throws Throwable {
        editorOfInstitution(20);
        when(organisationUnitService.getOrganisationUnitIdsFromSubHierarchy(20))
            .thenReturn(List.of(20, 21));
        when(researchInfrastructureService.calculateAssociation(5))
            .thenReturn(associatedOnlyBy(criterion, Set.of(21)));
        when(joinPoint.proceed()).thenReturn("ok");

        assertEquals("ok", aspect.checkResearchInfrastructureEdit(joinPoint));
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 1, 2, 3})
    void shouldRejectInstitutionalEditorWhenAssociatedWithOtherInstitutions(int criterion)
        throws Throwable {
        editorOfInstitution(20);
        when(organisationUnitService.getOrganisationUnitIdsFromSubHierarchy(20))
            .thenReturn(List.of(20, 21));
        when(researchInfrastructureService.calculateAssociation(5))
            .thenReturn(associatedOnlyBy(criterion, Set.of(30)));

        assertThrows(CantEditException.class,
            () -> aspect.checkResearchInfrastructureEdit(joinPoint));
        verify(joinPoint, never()).proceed();
    }

    @Test
    void shouldAllowInstitutionalEditorNotBoundToAnInstitution() throws Throwable {
        editorOfInstitution(null);
        when(joinPoint.proceed()).thenReturn("ok");

        assertEquals("ok", aspect.checkResearchInfrastructureEdit(joinPoint));
        verifyNoInteractions(researchInfrastructureService);
    }

    @Test
    void shouldAllowResearcherWhoIsAmongCreatedResearchInfrastructurePersons()
        throws Throwable {
        annotatedWith("create");
        when(tokenUtil.extractUserRoleFromToken("token")).thenReturn("RESEARCHER");
        when(userService.getPersonIdForUser(1)).thenReturn(10);
        when(joinPoint.getArgs()).thenReturn(new Object[] {creationRequestWithPersons(11, 10)});
        when(joinPoint.proceed()).thenReturn("ok");

        assertEquals("ok", aspect.checkResearchInfrastructureEdit(joinPoint));
        verifyNoInteractions(personResearchInfrastructureContributionRepository);
    }

    @Test
    void shouldRejectResearcherWhoIsNotAmongCreatedResearchInfrastructurePersons()
        throws Throwable {
        annotatedWith("create");
        when(tokenUtil.extractUserRoleFromToken("token")).thenReturn("RESEARCHER");
        when(userService.getPersonIdForUser(1)).thenReturn(10);
        when(joinPoint.getArgs()).thenReturn(new Object[] {creationRequestWithPersons(11)});

        assertThrows(CantEditException.class,
            () -> aspect.checkResearchInfrastructureEdit(joinPoint));
        verify(joinPoint, never()).proceed();
    }

    @Test
    void shouldCheckInstitutionalEditorByCreatedResearchInfrastructureData() throws Throwable {
        annotatedWith("create");
        editorOfInstitution(20);
        var researchInfrastructureDTO = creationRequestWithPersons();
        when(joinPoint.getArgs()).thenReturn(new Object[] {researchInfrastructureDTO});
        when(organisationUnitService.getOrganisationUnitIdsFromSubHierarchy(20))
            .thenReturn(List.of(20, 21));
        when(researchInfrastructureService.calculateAssociation(researchInfrastructureDTO))
            .thenReturn(associatedOnlyBy(0, Set.of(21)));
        when(joinPoint.proceed()).thenReturn("ok");

        assertEquals("ok", aspect.checkResearchInfrastructureEdit(joinPoint));
        verify(researchInfrastructureService, never()).calculateAssociation(anyInt());
    }

    @Test
    void shouldRejectInstitutionalEditorWhenCreatedResearchInfrastructureIsNotAssociated()
        throws Throwable {
        annotatedWith("create");
        editorOfInstitution(20);
        var researchInfrastructureDTO = creationRequestWithPersons();
        when(joinPoint.getArgs()).thenReturn(new Object[] {researchInfrastructureDTO});
        when(organisationUnitService.getOrganisationUnitIdsFromSubHierarchy(20))
            .thenReturn(List.of(20, 21));
        when(researchInfrastructureService.calculateAssociation(researchInfrastructureDTO))
            .thenReturn(associatedOnlyBy(0, Set.of(30)));

        assertThrows(CantEditException.class,
            () -> aspect.checkResearchInfrastructureEdit(joinPoint));
        verify(joinPoint, never()).proceed();
    }

    @Test
    void shouldAllowAdminToCreateWithoutAssociationLookup() throws Throwable {
        annotatedWith("create");
        when(tokenUtil.extractUserRoleFromToken("token")).thenReturn("ADMIN");
        when(joinPoint.getArgs()).thenReturn(new Object[] {creationRequestWithPersons()});
        when(joinPoint.proceed()).thenReturn("ok");

        assertEquals("ok", aspect.checkResearchInfrastructureEdit(joinPoint));
        verify(researchInfrastructureService, never()).calculateAssociation(
            any(ResearchInfrastructureDTO.class));
    }

    private static class AnnotatedMethods {

        @ResearchInfrastructureEditCheck
        void edit() {
        }

        @ResearchInfrastructureEditCheck("CREATE")
        void create() {
        }
    }
}
