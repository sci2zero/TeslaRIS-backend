package rs.teslaris.core.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.authentication.TestingAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import rs.teslaris.core.indexmodel.DocumentPublicationIndex;
import rs.teslaris.core.indexmodel.DocumentPublicationType;
import rs.teslaris.core.indexmodel.PersonIndex;
import rs.teslaris.core.indexrepository.DocumentPublicationIndexRepository;
import rs.teslaris.core.indexrepository.PersonIndexRepository;
import rs.teslaris.core.model.commontypes.ApproveStatus;
import rs.teslaris.core.model.document.JournalPublication;
import rs.teslaris.core.model.document.Thesis;
import rs.teslaris.core.model.person.Person;
import rs.teslaris.core.service.interfaces.institution.OrganisationUnitService;
import rs.teslaris.core.util.visibility.ClientVisibility;
import rs.teslaris.core.util.visibility.PublicVisibility;
import rs.teslaris.core.util.visibility.PublicVisibilityQueries;

public class ClientVisibilityTest {

    private static final Integer RECORD_ID = 7;

    private static final Integer CRIS_CLIENT = 1;

    private static final Integer DL_CLIENT = 2;

    private static final Integer NON_CLIENT = 3;

    private OrganisationUnitService organisationUnitService;

    private DocumentPublicationIndexRepository documentIndexRepository;

    private PersonIndexRepository personIndexRepository;

    private static DocumentPublicationIndex documentIndex(Integer... organisationUnitIds) {
        var index = new DocumentPublicationIndex();
        index.setOrganisationUnitIds(new ArrayList<>(List.of(organisationUnitIds)));
        return index;
    }

    private static PersonIndex personIndex(Integer... organisationUnitIds) {
        var index = new PersonIndex();
        index.setEmploymentInstitutionsIdHierarchy(new ArrayList<>(List.of(organisationUnitIds)));
        return index;
    }

    private static JournalPublication approvedDocument() {
        var document = new JournalPublication();
        document.setId(RECORD_ID);
        document.setApproveStatus(ApproveStatus.APPROVED);
        return document;
    }

    private static Thesis approvedThesis(boolean onPublicReview) {
        var thesis = new Thesis();
        thesis.setId(RECORD_ID);
        thesis.setApproveStatus(ApproveStatus.APPROVED);
        thesis.setIsOnPublicReview(onPublicReview);
        return thesis;
    }

    private static Person approvedPerson() {
        var person = new Person();
        person.setId(RECORD_ID);
        person.setApproveStatus(ApproveStatus.APPROVED);
        return person;
    }

    @BeforeEach
    void setUp() {
        organisationUnitService = mock(OrganisationUnitService.class);
        documentIndexRepository = mock(DocumentPublicationIndexRepository.class);
        personIndexRepository = mock(PersonIndexRepository.class);
        when(organisationUnitService.getClientOrganisationUnitIds(false))
            .thenReturn(Set.of(CRIS_CLIENT));
        when(organisationUnitService.getClientOrganisationUnitIds(true))
            .thenReturn(Set.of(DL_CLIENT));
    }

    @AfterEach
    void tearDown() {
        require(false, false);
        RequestContextHolder.resetRequestAttributes();
        SecurityContextHolder.clearContext();
    }

    private void require(boolean cris, boolean dl) {
        new ClientVisibility(organisationUnitService, documentIndexRepository,
            personIndexRepository, cris, dl);
    }

    @ParameterizedTest
    @CsvSource({
        "false, false, true, true",
        "true, false, false, true",
        "false, true, true, false",
        "true, true, false, false"
    })
    void shouldApplyTogglesIndependently(boolean cris, boolean dl, boolean expectedCris,
                                         boolean expectedDl) {
        // Given
        require(cris, dl);
        var index = documentIndex(NON_CLIENT);

        // When
        ClientVisibility.applyToDocument(index, approvedDocument());

        // Then
        assertEquals(expectedCris, index.getIsPubliclyVisible());
        assertEquals(expectedDl, index.getIsPubliclyVisibleDl());
    }

    @Test
    void shouldNotResolveClientsWhenTogglesAreOff() {
        // Given
        require(false, false);

        // When
        ClientVisibility.applyToDocument(documentIndex(NON_CLIENT), approvedDocument());

        // Then
        verify(organisationUnitService, never()).getClientOrganisationUnitIds(anyBoolean());
    }

    @Test
    void shouldShowDocumentWithAtLeastOneClient() {
        // Given
        require(true, true);
        var index = documentIndex(NON_CLIENT, CRIS_CLIENT);

        // When
        ClientVisibility.applyToDocument(index, approvedDocument());

        // Then
        assertTrue(index.getIsPubliclyVisible());
        assertFalse(index.getIsPubliclyVisibleDl());
    }

    @Test
    void shouldShowDocumentWithoutInstitutions() {
        // Given
        require(true, true);
        var index = documentIndex();

        // When
        ClientVisibility.applyToDocument(index, approvedThesis(false));

        // Then
        assertTrue(index.getIsPubliclyVisible());
        assertTrue(index.getIsPubliclyVisibleDl());
    }

    @Test
    void shouldKeepBaseRuleForClientDocument() {
        // Given
        require(true, true);
        var document = approvedDocument();
        document.setPublicationCandidate(false);
        var index = documentIndex(CRIS_CLIENT, DL_CLIENT);

        // When
        ClientVisibility.applyToDocument(index, document);

        // Then
        assertFalse(index.getIsPubliclyVisible());
        assertFalse(index.getIsPubliclyVisibleDl());
    }

    @Test
    void shouldExemptThesisOnPublicReview() {
        // Given
        require(true, true);
        var index = documentIndex(NON_CLIENT);

        // When
        ClientVisibility.applyToDocument(index, approvedThesis(true));

        // Then
        assertTrue(index.getIsPubliclyVisible());
        assertTrue(index.getIsPubliclyVisibleDl());
    }

    @Test
    void shouldHidePersonWithoutClientInstitution() {
        // Given
        require(true, false);
        var client = personIndex(CRIS_CLIENT);
        var nonClient = personIndex(NON_CLIENT);
        var unaffiliated = personIndex();

        // When
        List.of(client, nonClient, unaffiliated)
            .forEach(index -> ClientVisibility.applyToPerson(index, approvedPerson()));

        // Then
        assertTrue(client.getIsPubliclyVisible());
        assertFalse(nonClient.getIsPubliclyVisible());
        assertFalse(unaffiliated.getIsPubliclyVisible());
    }

    @Test
    void shouldShowUnaffiliatedPersonWhenToggleIsOff() {
        // Given
        require(false, true);
        var index = personIndex();

        // When
        ClientVisibility.applyToPerson(index, approvedPerson());

        // Then
        assertTrue(index.getIsPubliclyVisible());
    }

    @Test
    void shouldReadThesisVisibleOnlyInLibrary() {
        // Given
        require(true, true);
        var index = documentIndex(DL_CLIENT);
        index.setType(DocumentPublicationType.THESIS.name());
        var thesis = approvedThesis(false);
        ClientVisibility.applyToDocument(index, thesis);
        when(documentIndexRepository.findDocumentPublicationIndexByDatabaseId(RECORD_ID))
            .thenReturn(Optional.of(index));

        // When / Then
        assertTrue(ClientVisibility.isReadable(thesis));
        assertFalse(ClientVisibility.isPubliclyVisible(thesis));
        assertTrue(ClientVisibility.isVisibleInLibrary(index));
    }

    @Test
    void shouldNotReadOtherDocumentVisibleOnlyInLibrary() {
        // Given
        require(true, true);
        var index = documentIndex(DL_CLIENT);
        index.setType(DocumentPublicationType.JOURNAL_PUBLICATION.name());
        ClientVisibility.applyToDocument(index, approvedDocument());

        // When / Then
        assertFalse(ClientVisibility.isReadable(index));
    }

    @Test
    void shouldNotReadDocumentThatIsNotIndexed() {
        // Given
        require(true, false);

        // When / Then
        assertFalse(ClientVisibility.isReadable(approvedDocument()));
    }

    @Test
    void shouldHidePersonFromAnonymousUserOnly() {
        // Given
        require(true, false);
        var index = personIndex(NON_CLIENT);
        index.setIsPubliclyVisible(false);
        when(personIndexRepository.findByDatabaseId(RECORD_ID)).thenReturn(Optional.of(index));
        RequestContextHolder.setRequestAttributes(
            new ServletRequestAttributes(new MockHttpServletRequest()));

        // When / Then
        assertTrue(ClientVisibility.isHiddenFromCurrentUser(approvedPerson()));

        SecurityContextHolder.getContext().setAuthentication(
            new TestingAuthenticationToken("user", "password", "ROLE_USER"));
        assertFalse(ClientVisibility.isHiddenFromCurrentUser(approvedPerson()));
    }

    @Test
    void shouldReportRecordsWithoutCrisClientForExport() {
        // Given
        require(true, false);
        when(documentIndexRepository.findDocumentPublicationIndexByDatabaseId(RECORD_ID))
            .thenReturn(Optional.of(documentIndex(NON_CLIENT)));
        when(personIndexRepository.findByDatabaseId(RECORD_ID))
            .thenReturn(Optional.of(personIndex(CRIS_CLIENT)));

        // When / Then
        assertTrue(ClientVisibility.lacksRequiredClient(approvedDocument()));
        assertFalse(ClientVisibility.lacksRequiredClient(approvedPerson()));
    }

    @Test
    void shouldExportThesisThatPassesOnlyDlCheck() {
        // Given
        require(true, true);
        var index = documentIndex(DL_CLIENT);
        index.setType(DocumentPublicationType.THESIS.name());
        ClientVisibility.applyToDocument(index, approvedThesis(false));
        when(documentIndexRepository.findDocumentPublicationIndexByDatabaseId(RECORD_ID))
            .thenReturn(Optional.of(index));

        // When / Then
        assertFalse(ClientVisibility.lacksRequiredClient(approvedThesis(false)));
        assertTrue(ClientVisibility.lacksRequiredClient(approvedDocument()));
        assertTrue(ClientVisibility.isReadable(approvedThesis(false)));
    }

    @Test
    void shouldNotExportThesisThatPassesNoCheck() {
        // Given
        require(true, true);
        var index = documentIndex(NON_CLIENT);
        index.setType(DocumentPublicationType.THESIS.name());
        ClientVisibility.applyToDocument(index, approvedThesis(false));
        when(documentIndexRepository.findDocumentPublicationIndexByDatabaseId(RECORD_ID))
            .thenReturn(Optional.of(index));

        // When / Then
        assertTrue(ClientVisibility.lacksRequiredClient(approvedThesis(false)));
        assertFalse(ClientVisibility.isReadable(approvedThesis(false)));
    }

    @Test
    void shouldFailExportOfApprovedRecordThatIsNotIndexed() {
        // Given
        require(true, false);
        var document = approvedDocument();

        // When / Then
        assertThrows(IllegalStateException.class,
            () -> ClientVisibility.lacksRequiredClient(document));
    }

    @Test
    void shouldUseBaseVisibilityInLibraryWhenTogglesAreOff() {
        // Given
        require(false, false);
        var index = new DocumentPublicationIndex();
        index.setIsPubliclyVisible(false);
        index.setIsPubliclyVisibleDl(true);

        // When / Then
        assertFalse(ClientVisibility.isVisibleInLibrary(index));

        index.setIsPubliclyVisible(true);
        assertTrue(ClientVisibility.isVisibleInLibrary(index));
    }

    @ParameterizedTest
    @CsvSource({"false, false", "true, false", "false, true"})
    void shouldUseLibraryFieldWhenAnyToggleIsOn(boolean cris, boolean dl) {
        // Given
        require(cris, dl);

        // When
        var query = PublicVisibilityQueries.publiclyVisibleInLibrary();

        // Then
        assertEquals(cris || dl ? PublicVisibility.DL_INDEX_FIELD : PublicVisibility.INDEX_FIELD,
            query.term().field());
    }
}
