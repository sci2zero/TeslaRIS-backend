package rs.teslaris.core.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.aspectj.lang.ProceedingJoinPoint;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import rs.teslaris.core.annotation.PublicationEditCheck;
import rs.teslaris.core.annotation.aspect.AspectUtil;
import rs.teslaris.core.annotation.aspect.PublicationEditCheckAspect;
import rs.teslaris.core.model.commontypes.FlexibleDate;
import rs.teslaris.core.model.document.JournalPublication;
import rs.teslaris.core.model.document.PersonDocumentContribution;
import rs.teslaris.core.model.institution.OrganisationUnit;
import rs.teslaris.core.model.person.Person;
import rs.teslaris.core.service.interfaces.document.DocumentLookupService;
import rs.teslaris.core.service.interfaces.document.DocumentPublicationService;
import rs.teslaris.core.service.interfaces.institution.OrganisationUnitService;
import rs.teslaris.core.service.interfaces.person.PersonService;
import rs.teslaris.core.service.interfaces.user.UserService;
import rs.teslaris.core.util.exceptionhandling.exception.CantEditException;
import rs.teslaris.core.util.institution.OrganisationUnitAssociationCalculator;
import rs.teslaris.core.util.institution.OrganisationUnitAssociationCalculator.Contribution;
import rs.teslaris.core.util.institution.OrganisationUnitAssociationCalculator.OrganisationUnitAssociation;
import rs.teslaris.core.util.jwt.JwtUtil;

@SpringBootTest
public class PublicationEditCheckAspectTest {

    private static final Integer USER_ID = 1;

    private static final Integer EDITOR_INSTITUTION_ID = 5;

    private static final Integer DOCUMENT_ID = 7;

    private static final Integer CONTRIBUTOR_ID = 11;

    @Mock
    private DocumentPublicationService documentPublicationService;

    @Mock
    private DocumentLookupService documentLookupService;

    @Mock
    private OrganisationUnitService organisationUnitService;

    @Mock
    private PersonService personService;

    @Mock
    private UserService userService;

    @Mock
    private JwtUtil tokenUtil;

    @Mock
    private OrganisationUnitAssociationCalculator organisationUnitAssociationCalculator;

    @Mock
    private ProceedingJoinPoint joinPoint;

    @InjectMocks
    private PublicationEditCheckAspect publicationEditCheckAspect;

    private final JournalPublication publication = new JournalPublication();


    @BeforeEach
    public void setUp() {
        RequestContextHolder.setRequestAttributes(
            new ServletRequestAttributes(new MockHttpServletRequest()));

        when(tokenUtil.extractUserIdFromToken("token")).thenReturn(USER_ID);
        when(userService.getPersonIdForUser(USER_ID)).thenReturn(100);
        when(userService.findOrganisationUnitIdForUser(USER_ID)).thenReturn(
            EDITOR_INSTITUTION_ID);
        when(organisationUnitService.getOrganisationUnitIdsFromSubHierarchy(
            EDITOR_INSTITUTION_ID)).thenReturn(List.of(EDITOR_INSTITUTION_ID, 6));
        when(documentPublicationService.getContributorIds(DOCUMENT_ID)).thenReturn(
            List.of(CONTRIBUTOR_ID));
        when(documentLookupService.fastDocumentLookup(DOCUMENT_ID)).thenReturn(publication);
        when(joinPoint.getArgs()).thenReturn(new Object[] {});
    }

    @AfterEach
    public void tearDown() {
        RequestContextHolder.resetRequestAttributes();
    }

    private void loggedInAs(String role) {
        when(tokenUtil.extractUserRoleFromToken("token")).thenReturn(role);
    }

    private void associatedOnlyBy(int criterion, Set<Integer> institutionIds) {
        var criteria = new ArrayList<Set<Integer>>(List.of(Set.of(), Set.of(), Set.of()));
        criteria.set(criterion, institutionIds);
        when(organisationUnitAssociationCalculator.calculateForPublication(any(), any()))
            .thenReturn(new OrganisationUnitAssociation(Set.of(), criteria.get(0),
                criteria.get(1), criteria.get(2)));
    }

    private void checkEdit(String annotatedMethod) throws Throwable {
        var method = AnnotatedMethods.class.getDeclaredMethod(annotatedMethod);

        try (var aspectUtil = mockStatic(AspectUtil.class)) {
            aspectUtil.when(() -> AspectUtil.extractToken(any())).thenReturn("token");
            aspectUtil.when(() -> AspectUtil.getMethod(joinPoint)).thenReturn(method);
            aspectUtil.when(() -> AspectUtil.getUriVariables(any()))
                .thenReturn(Map.of("documentId", DOCUMENT_ID.toString()));

            publicationEditCheckAspect.checkPublicationEdit(joinPoint);
        }
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 1, 2})
    public void shouldAllowInstitutionalEditorWhenPublicationIsAssociatedByAnyCriterion(
        int criterion) throws Throwable {
        // given
        loggedInAs("INSTITUTIONAL_EDITOR");
        associatedOnlyBy(criterion, Set.of(6));

        // when
        checkEdit("edit");

        // then
        verify(joinPoint).proceed();
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 1, 2})
    public void shouldDenyInstitutionalEditorWhenPublicationIsAssociatedWithOtherInstitutions(
        int criterion) throws Throwable {
        // given
        loggedInAs("INSTITUTIONAL_EDITOR");
        associatedOnlyBy(criterion, Set.of(9));

        // when
        assertThrows(CantEditException.class, () -> checkEdit("edit"));

        // then
        verify(joinPoint, never()).proceed();
    }

    @Test
    public void shouldPassPublicationContributionsAndYearToCalculator() throws Throwable {
        // given
        loggedInAs("INSTITUTIONAL_EDITOR");
        associatedOnlyBy(0, Set.of(EDITOR_INSTITUTION_ID));

        var person = new Person();
        person.setId(CONTRIBUTOR_ID);
        var institution = new OrganisationUnit();
        institution.setId(33);
        var contribution = new PersonDocumentContribution();
        contribution.setPerson(person);
        contribution.getInstitutions().add(institution);
        publication.getContributors().add(contribution);
        publication.setDocumentDate(new FlexibleDate(2020, 5));

        // when
        checkEdit("edit");

        // then
        var contributions = ArgumentCaptor.forClass(Collection.class);
        verify(organisationUnitAssociationCalculator).calculateForPublication(
            contributions.capture(), eq(2020));
        assertEquals(List.of(new Contribution(CONTRIBUTOR_ID, Set.of(33), null, null)),
            List.copyOf(contributions.getValue()));
    }

    @Test
    public void shouldKeepEmploymentCheckForCommission() throws Throwable {
        // given
        loggedInAs("COMMISSION");
        when(personService.isPersonEmployedInOrganisationUnit(CONTRIBUTOR_ID,
            EDITOR_INSTITUTION_ID)).thenReturn(true);

        // when
        checkEdit("assess");

        // then
        verify(joinPoint).proceed();
        verify(organisationUnitAssociationCalculator, never()).calculateForPublication(any(),
            any());
    }

    private static class AnnotatedMethods {

        @PublicationEditCheck
        void edit() {
        }

        @PublicationEditCheck("ASSESS")
        void assess() {
        }
    }
}
