package rs.teslaris.core.util.visibility;

import java.util.Collection;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Supplier;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import rs.teslaris.core.indexmodel.DocumentPublicationIndex;
import rs.teslaris.core.indexmodel.DocumentPublicationType;
import rs.teslaris.core.indexmodel.PersonIndex;
import rs.teslaris.core.indexmodel.PubliclyVisibleIndex;
import rs.teslaris.core.indexrepository.DocumentPublicationIndexRepository;
import rs.teslaris.core.indexrepository.PersonIndexRepository;
import rs.teslaris.core.model.commontypes.ApproveStatus;
import rs.teslaris.core.model.commontypes.BaseEntity;
import rs.teslaris.core.model.document.Document;
import rs.teslaris.core.model.document.Thesis;
import rs.teslaris.core.model.person.Person;
import rs.teslaris.core.service.interfaces.institution.OrganisationUnitService;
import rs.teslaris.core.util.session.SessionUtil;

@Component
public class ClientVisibility {

    private static boolean crisClientRequired;

    private static boolean dlClientRequired;

    private static OrganisationUnitService organisationUnitService;

    private static DocumentPublicationIndexRepository documentPublicationIndexRepository;

    private static PersonIndexRepository personIndexRepository;


    @Autowired
    public ClientVisibility(
        OrganisationUnitService organisationUnitService,
        DocumentPublicationIndexRepository documentPublicationIndexRepository,
        PersonIndexRepository personIndexRepository,
        @Value("${visibility.require-cris-client:false}") boolean crisClientRequired,
        @Value("${visibility.require-dl-client:false}") boolean dlClientRequired) {
        ClientVisibility.organisationUnitService = organisationUnitService;
        ClientVisibility.documentPublicationIndexRepository = documentPublicationIndexRepository;
        ClientVisibility.personIndexRepository = personIndexRepository;
        ClientVisibility.crisClientRequired = crisClientRequired;
        ClientVisibility.dlClientRequired = dlClientRequired;
    }

    public static boolean isAnyClientRequired() {
        return crisClientRequired || dlClientRequired;
    }

    public static void applyToDocument(DocumentPublicationIndex index, Document document) {
        applyToDocument(index, PublicVisibility.isPubliclyVisible(document),
            isOnPublicReview(document));
    }

    public static void applyToDocument(DocumentPublicationIndex index, boolean baseVisible,
                                       boolean onPublicReview) {
        var organisationUnitIds = index.getOrganisationUnitIds();

        index.setIsPubliclyVisible(
            baseVisible && (onPublicReview || passesCrisCheck(organisationUnitIds)));
        index.setIsPubliclyVisibleDl(
            baseVisible && (onPublicReview || passesDlCheck(organisationUnitIds)));
    }

    public static void applyToPerson(PersonIndex index, Person person) {
        index.setIsPubliclyVisible(
            PublicVisibility.isPubliclyVisible(person.getApproveStatus(),
                person.getPublicationCandidate()) &&
                passesCrisCheckForPerson(index));
    }

    public static boolean passesCrisCheck(Collection<Integer> organisationUnitIds) {
        return !crisClientRequired || isEmpty(organisationUnitIds) ||
            containsClient(organisationUnitIds, false);
    }

    public static boolean isReadable(Document document) {
        if (!PublicVisibility.isPubliclyVisible(document)) {
            return false;
        }

        return !crisClientRequired || documentPublicationIndexRepository
            .findDocumentPublicationIndexByDatabaseId(document.getId())
            .map(ClientVisibility::isReadable)
            .orElse(false);
    }

    public static boolean isReadable(DocumentPublicationIndex index) {
        return Boolean.TRUE.equals(index.getIsPubliclyVisible()) || (crisClientRequired &&
            DocumentPublicationType.THESIS.name().equals(index.getType()) &&
            Boolean.TRUE.equals(index.getIsPubliclyVisibleDl()));
    }

    public static boolean isReadableIndex(PubliclyVisibleIndex index) {
        return index instanceof DocumentPublicationIndex documentIndex ?
            isReadable(documentIndex) : Boolean.TRUE.equals(index.getIsPubliclyVisible());
    }

    public static boolean isPubliclyVisible(Document document) {
        return PublicVisibility.isPubliclyVisible(document) && isIndexVisible(
            () -> documentPublicationIndexRepository.findDocumentPublicationIndexByDatabaseId(
                document.getId()));
    }

    public static boolean isPubliclyVisible(Person person) {
        return PublicVisibility.isPubliclyVisible(person.getApproveStatus(),
            person.getPublicationCandidate()) &&
            isIndexVisible(() -> personIndexRepository.findByDatabaseId(person.getId()));
    }

    public static boolean isHiddenFromCurrentUser(Person person) {
        return isHiddenFromCurrentUser(person.getPublicationCandidate(),
            () -> personIndexRepository.findByDatabaseId(person.getId()));
    }

    public static boolean isHiddenFromCurrentUser(
        Boolean publicationCandidate,
        Supplier<Optional<? extends PubliclyVisibleIndex>> indexLookup) {
        return PublicVisibility.isAnonymousRequest() &&
            !isPubliclyVisible(publicationCandidate, indexLookup);
    }

    public static boolean isPubliclyVisible(
        Boolean publicationCandidate,
        Supplier<Optional<? extends PubliclyVisibleIndex>> indexLookup) {
        return PublicVisibility.isPubliclyVisible(publicationCandidate) &&
            isIndexVisible(indexLookup);
    }

    public static boolean isVisibleInLibrary(DocumentPublicationIndex index) {
        return SessionUtil.isUserLoggedIn() || Boolean.TRUE.equals(
            isAnyClientRequired() ? index.getIsPubliclyVisibleDl() : index.getIsPubliclyVisible());
    }

    public static boolean lacksRequiredClient(BaseEntity entity) {
        if (!crisClientRequired) {
            return false;
        }

        if (entity instanceof Document document) {
            return !isOnPublicReview(document) && !passesOrThrowIfNotIndexed(document,
                document.getApproveStatus(), documentPublicationIndexRepository
                    .findDocumentPublicationIndexByDatabaseId(document.getId())
                    .map(index -> passesCrisCheck(index.getOrganisationUnitIds()) ||
                        (document instanceof Thesis &&
                            passesDlCheck(index.getOrganisationUnitIds()))));
        }

        if (entity instanceof Person person) {
            return !passesOrThrowIfNotIndexed(person, person.getApproveStatus(),
                personIndexRepository.findByDatabaseId(person.getId())
                    .map(ClientVisibility::passesCrisCheckForPerson));
        }

        return false;
    }

    private static boolean passesOrThrowIfNotIndexed(BaseEntity entity,
                                                     ApproveStatus approveStatus,
                                                     Optional<Boolean> checkResult) {
        if (checkResult.isEmpty() && ApproveStatus.APPROVED.equals(approveStatus)) {
            throw new IllegalStateException(
                "Client status of record with ID " + entity.getId() +
                    " is unknown because the record is not indexed.");
        }

        return checkResult.orElse(false);
    }

    private static boolean isIndexVisible(
        Supplier<Optional<? extends PubliclyVisibleIndex>> indexLookup) {
        if (!crisClientRequired) {
            return true;
        }

        var index = indexLookup.get();
        return index.isPresent() && Boolean.TRUE.equals(index.get().getIsPubliclyVisible());
    }

    private static boolean passesCrisCheckForPerson(PersonIndex index) {
        var organisationUnitIds = index.getEmploymentInstitutionsIdHierarchy();

        return !crisClientRequired ||
            (!isEmpty(organisationUnitIds) && containsClient(organisationUnitIds, false));
    }

    private static boolean passesDlCheck(Collection<Integer> organisationUnitIds) {
        return !dlClientRequired || isEmpty(organisationUnitIds) ||
            containsClient(organisationUnitIds, true);
    }

    private static boolean containsClient(Collection<Integer> organisationUnitIds,
                                          boolean digitalLibrary) {
        var clientIds = organisationUnitService.getClientOrganisationUnitIds(digitalLibrary);
        return organisationUnitIds.stream().anyMatch(clientIds::contains);
    }

    private static boolean isEmpty(Collection<Integer> organisationUnitIds) {
        return Objects.isNull(organisationUnitIds) || organisationUnitIds.isEmpty();
    }

    private static boolean isOnPublicReview(Document document) {
        return document instanceof Thesis thesis &&
            Boolean.TRUE.equals(thesis.getIsOnPublicReview());
    }
}
