package rs.teslaris.core.service.impl.person;

import jakarta.annotation.Nullable;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Primary;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rs.teslaris.core.annotation.Traceable;
import rs.teslaris.core.converter.commontypes.FlexibleDateConverter;
import rs.teslaris.core.converter.commontypes.MultilingualContentConverter;
import rs.teslaris.core.dto.document.BookSeriesDTO;
import rs.teslaris.core.dto.document.DocumentDTO;
import rs.teslaris.core.dto.document.EventDTO;
import rs.teslaris.core.dto.document.PersonContributionDTO;
import rs.teslaris.core.dto.document.PublicationSeriesDTO;
import rs.teslaris.core.indexmodel.EventType;
import rs.teslaris.core.model.commontypes.ApproveStatus;
import rs.teslaris.core.model.commontypes.MultiLingualContent;
import rs.teslaris.core.model.commontypes.Notification;
import rs.teslaris.core.model.commontypes.NotificationType;
import rs.teslaris.core.model.document.AffiliationStatement;
import rs.teslaris.core.model.document.Document;
import rs.teslaris.core.model.document.DocumentContributionType;
import rs.teslaris.core.model.document.Event;
import rs.teslaris.core.model.document.EventContributionType;
import rs.teslaris.core.model.document.OtherEvent;
import rs.teslaris.core.model.document.OtherEventType;
import rs.teslaris.core.model.document.PersonContribution;
import rs.teslaris.core.model.document.PersonDocumentContribution;
import rs.teslaris.core.model.document.PersonEventContribution;
import rs.teslaris.core.model.document.PersonPublicationSeriesContribution;
import rs.teslaris.core.model.document.PublicationSeries;
import rs.teslaris.core.model.document.Thesis;
import rs.teslaris.core.model.person.Contact;
import rs.teslaris.core.model.person.Person;
import rs.teslaris.core.model.person.PersonName;
import rs.teslaris.core.model.person.PersonNameType;
import rs.teslaris.core.model.person.PostalAddress;
import rs.teslaris.core.model.user.User;
import rs.teslaris.core.repository.commontypes.NotificationRepository;
import rs.teslaris.core.repository.document.PersonContributionRepository;
import rs.teslaris.core.repository.user.UserRepository;
import rs.teslaris.core.service.impl.JPAServiceImpl;
import rs.teslaris.core.service.interfaces.commontypes.MultilingualContentService;
import rs.teslaris.core.service.interfaces.commontypes.ResearchAreaService;
import rs.teslaris.core.service.interfaces.institution.OrganisationUnitService;
import rs.teslaris.core.service.interfaces.person.InvolvementService;
import rs.teslaris.core.service.interfaces.person.PersonContributionService;
import rs.teslaris.core.service.interfaces.person.PersonService;
import rs.teslaris.core.util.exceptionhandling.exception.ReferenceConstraintException;
import rs.teslaris.core.util.exceptionhandling.exception.TypeNotAllowedException;
import rs.teslaris.core.util.functional.FunctionalUtil;
import rs.teslaris.core.util.notificationhandling.NotificationFactory;
import rs.teslaris.core.util.restoration.RestorationSupport;
import rs.teslaris.core.util.sdg.SdgGoalScoreUtil;
import rs.teslaris.core.util.search.CollectionOperations;

@Service
@Primary
@RequiredArgsConstructor
@Traceable
public class PersonContributionServiceImpl extends JPAServiceImpl<PersonContribution>
    implements PersonContributionService {

    private final PersonService personService;

    private final OrganisationUnitService organisationUnitService;

    private final MultilingualContentService multilingualContentService;

    private final PersonContributionRepository personContributionRepository;

    private final UserRepository userRepository;

    private final NotificationRepository notificationRepository;

    private final InvolvementService involvementService;

    private final ResearchAreaService researchAreaService;

    @Value("${contribution.approved_by_default}")
    private Boolean contributionApprovedByDefault;

    @Value("${contribution.allow-external-thesis-associates}")
    private Boolean allowExternalThesisAssociates;


    @Override
    @Transactional
    public void setPersonDocumentContributionsForDocument(Document document,
                                                          DocumentDTO documentDTO) {
        documentDTO.getContributions().forEach(contributionDTO -> {
            var contribution = new PersonDocumentContribution();
            setPersonContributionCommonFields(contribution, contributionDTO);

            if (!allowExternalThesisAssociates && (document instanceof Thesis) &&
                Objects.isNull(contributionDTO.getPersonId())) {
                throw new ReferenceConstraintException(
                    "Thesis can't have an external contributor.");
            }

            if (contributionDTO.getContributionType()
                .equals(DocumentContributionType.BOARD_MEMBER) && !(document instanceof Thesis)) {
                throw new TypeNotAllowedException(
                    "Only thesis can have a board member contributor type.");
            }

            contribution.setContributionType(contributionDTO.getContributionType());
            contribution.setIsMainContributor(contributionDTO.getIsMainContributor());
            contribution.setIsCorrespondingContributor(
                contributionDTO.getIsCorrespondingContributor());

            // TODO: Should we add some checks for these 3?
            contribution.setIsBoardPresident(
                contributionDTO.getIsBoardPresident());
            contribution.setPersonalTitle(contributionDTO.getPersonalTitle());
            contribution.setEmploymentTitle(contributionDTO.getEmploymentTitle());

            var addedPreviously = document.getContributors().stream().anyMatch(
                previousContribution -> compareContributions(previousContribution, contribution));

            if (!addedPreviously) {
                document.addDocumentContribution(contribution);

                if (CollectionOperations.containsValues(
                    contributionDTO.getDisplayAffiliationStatement())) {

                    involvementService.addExternalInvolvementToContributor(
                        contributionDTO.getPersonId(),
                        contributionDTO.getDisplayAffiliationStatement(),
                        Objects.nonNull(contributionDTO.getEmploymentTitle()) ?
                            contributionDTO.getEmploymentTitle().name() : null,
                        true
                    );
                }
            }
        });
    }

    @Override
    @Transactional
    public void setPersonPublicationSeriesContributionsForJournal(
        PublicationSeries publicationSeries,
        PublicationSeriesDTO journalDTO) {

        journalDTO.getContributions().forEach(contributionDTO -> {
            var contribution = new PersonPublicationSeriesContribution();
            setPersonContributionCommonFields(contribution, contributionDTO);

            contribution.setContributionType(contributionDTO.getContributionType());
            contribution.setDateFrom(
                FlexibleDateConverter.fromDTONullable(contributionDTO.getDateFrom()));
            contribution.setDateTo(
                FlexibleDateConverter.fromDTONullable(contributionDTO.getDateTo()));
            contribution.setIsMainContributor(
                Objects.requireNonNullElse(contributionDTO.getIsMainContributor(), false));

            var addedPreviously = publicationSeries.getContributions().stream().anyMatch(
                previousContribution -> compareContributions(previousContribution, contribution));

            if (!addedPreviously) {
                publicationSeries.addContribution(contribution);
            }
        });
    }

    @Override
    @Transactional
    public void setPersonPublicationSeriesContributionsForBookSeries(
        PublicationSeries publicationSeries,
        BookSeriesDTO bookSeriesDTO) {

        bookSeriesDTO.getContributions().forEach(contributionDTO -> {
            var contribution = new PersonPublicationSeriesContribution();
            setPersonContributionCommonFields(contribution, contributionDTO);

            contribution.setContributionType(contributionDTO.getContributionType());
            contribution.setDateFrom(
                FlexibleDateConverter.fromDTONullable(contributionDTO.getDateFrom()));
            contribution.setDateTo(
                FlexibleDateConverter.fromDTONullable(contributionDTO.getDateTo()));

            var addedPreviously = publicationSeries.getContributions().stream().anyMatch(
                previousContribution -> compareContributions(previousContribution, contribution));

            if (!addedPreviously) {
                publicationSeries.addContribution(contribution);
            }
        });
    }

    @Override
    @Transactional
    public void setPersonEventContributionForEvent(Event event, EventType eventType,
                                                   EventDTO eventDTO) {
        eventDTO.getContributions().forEach(contributionDTO -> {
            var contribution = new PersonEventContribution();
            setPersonContributionCommonFields(contribution, contributionDTO);

            contribution.setContributionType(contributionDTO.getEventContributionType());

            if (eventType.equals(EventType.COURSE) &&
                contribution.getContributionType().equals(EventContributionType.SPEAKER)) {
                contribution.setLectureHoursPerWeek(contributionDTO.getLectureHoursPerWeek());
                contribution.setTutorialHoursPerWeek(contributionDTO.getTutorialHoursPerWeek());
                contribution.setLabHoursPerWeek(contributionDTO.getLabHoursPerWeek());
                contribution.setOtherContactHoursPerWeek(
                    contributionDTO.getOtherContactHoursPerWeek());
            } else if (eventType.equals(EventType.CONFERENCE) &&
                contribution.getContributionType().equals(EventContributionType.REVIEWER)) {
                contribution.setNumberOfReviewsOrAssessment(
                    contributionDTO.getNumberOfReviewsOrAssessment());
            } else if (eventType.equals(EventType.OTHER_EVENT) &&
                OtherEventType.TRIAL.equals(((OtherEvent) event).getType()) &&
                contribution.getContributionType().equals(EventContributionType.WITNESS)) {
                contribution.setCaseName(multilingualContentService.getMultilingualContent(
                    contributionDTO.getCaseName()));
                contribution.setLocationJurisdiction(
                    multilingualContentService.getMultilingualContent(
                        contributionDTO.getLocationJurisdiction()));
            }

            if (contribution.getContributionType().equals(EventContributionType.ARGUER)) {
                contribution.setMainArguer(contributionDTO.getMainArguer());
            } else {
                contribution.setMainArguer(false);
            }

            var addedPreviously = event.getContributions().stream().anyMatch(
                previousContribution -> compareContributions(previousContribution, contribution));

            if (!addedPreviously) {
                event.addContribution(contribution);
            }
        });
    }

    @Override
    @Transactional
    public void deleteContribution(Integer contributionId) {
        personContributionRepository.deleteById(contributionId);
    }

    private void setAffiliationStatement(PersonContribution contribution,
                                         PersonContributionDTO contributionDTO,
                                         Person contributor) {
        var personName = getPersonName(contributionDTO, contributor);

        Contact contact = null;
        if (Objects.nonNull(contributor.getPersonalInfo().getProfessionalContact())) {
            contact = new Contact(
                contributor.getPersonalInfo().getProfessionalContact().getContactEmail(),
                contributor.getPersonalInfo().getProfessionalContact().getPhoneNumber(),
                contributor.getPersonalInfo().getProfessionalContact().getFaxNumber(),
                contributor.getPersonalInfo().getProfessionalContact().getMobilePhoneNumber());
        }

        contribution.setAffiliationStatement(new AffiliationStatement(
            new HashSet<>(), personName,
            new PostalAddress(
                contributor.getPersonalInfo().getProfessionalPostalAddress().getCountry(),
                multilingualContentService.deepCopy(
                    contributor.getPersonalInfo().getProfessionalPostalAddress()
                        .getStreetAndNumber()),
                multilingualContentService.deepCopy(
                    contributor.getPersonalInfo().getProfessionalPostalAddress().getCity()),
                multilingualContentService.deepCopy(
                    contributor.getPersonalInfo().getProfessionalPostalAddress().getState()),
                contributor.getPersonalInfo().getProfessionalPostalAddress().getPostalNumber()),
            contact));
    }

    private PersonName getPersonName(PersonContributionDTO contributionDTO,
                                     Person contributor) {
        var personName = new PersonName(contributionDTO.getPersonName().getFirstname(),
            contributionDTO.getPersonName().getOtherName(),
            contributionDTO.getPersonName().getLastname(),
            FlexibleDateConverter.fromDTONullable(contributionDTO.getPersonName().getDateFrom()),
            FlexibleDateConverter.fromDTONullable(contributionDTO.getPersonName().getDateTo()),
            Objects.requireNonNullElse(contributionDTO.getPersonName().getPersonNameType(),
                PersonNameType.CITATION_NAME));
        if (personName.getFirstname().isEmpty() && personName.getLastname().isEmpty() &&
            Objects.nonNull(contributor)) {
            personName = new PersonName(contributor.getName().getFirstname(),
                contributor.getName().getOtherName(),
                contributor.getName().getLastname(),
                contributor.getName().getDateFrom(),
                contributor.getName().getDateTo(),
                Objects.requireNonNullElse(contributor.getName().getNameType(),
                    PersonNameType.CITATION_NAME));
        } else if (Objects.nonNull(contributor)) {
            if (contributor.getName().equals(personName) ||
                contributor.getOtherNames().contains(personName)) {
                return personName;
            }

            var userOptional = userRepository.findForResearcher(contributor.getId());
            if (userOptional.isPresent()) {
                var notificationValues = new HashMap<String, String>();
                notificationValues.put("firstname", contributionDTO.getPersonName().getFirstname());
                notificationValues.put("middlename",
                    contributionDTO.getPersonName().getOtherName());
                notificationValues.put("lastname", contributionDTO.getPersonName().getLastname());
                createNotification(
                    NotificationFactory.contructNewOtherNameDetectedNotification(notificationValues,
                        userOptional.get()));
            }
        }

        return personName;
    }

    private List<String> contributorNameParameters(PersonContributionDTO contributionDTO) {
        if (Objects.isNull(contributionDTO.getPersonName())) {
            return List.of(String.valueOf(contributionDTO.getPersonId()));
        }

        return List.of(
            (Objects.toString(contributionDTO.getPersonName().getFirstname(), "") + " " +
                Objects.toString(contributionDTO.getPersonName().getLastname(), "")).trim(),
            String.valueOf(contributionDTO.getPersonId()));
    }

    protected void setPersonContributionCommonFields(PersonContribution contribution,
                                                     PersonContributionDTO contributionDTO) {
        var affiliationStatement = new AffiliationStatement();

        var contributor = RestorationSupport.resolveDegradable(
            contributionDTO.getPersonId(),
            personService,
            personService::findOne,
            "contributions.personId",
            "restoreContributorUnmanagedMessage",
            contributorNameParameters(contributionDTO)
        );

        if (Objects.nonNull(contributor)) {
            contribution.setPerson(contributor);
            setAffiliationStatement(contribution, contributionDTO, contributor);
        } else {
            affiliationStatement.setDisplayPersonName(getPersonName(contributionDTO, null));
            contribution.setAffiliationStatement(affiliationStatement);
        }

        contribution.setContributionDescription(multilingualContentService.getMultilingualContent(
            contributionDTO.getContributionDescription()));
        contribution.setSdgs(SdgGoalScoreUtil.fromSubmitted(contributionDTO.getSdgs()));

        contribution.setInstitutions(new HashSet<>());
        if (Objects.nonNull(contributor) &&
            Objects.nonNull(contributionDTO.getInstitutionIds()) &&
            !contributionDTO.getInstitutionIds().isEmpty()) {
            contributionDTO.getInstitutionIds().forEach(institutionId -> {
                var organisationUnit = RestorationSupport.resolveOptional(
                    institutionId, organisationUnitService, organisationUnitService::findOne,
                    "contributions.institutionIds", "restoreContributionInstitutionMissingMessage");

                if (Objects.nonNull(organisationUnit)) {
                    contribution.getInstitutions().add(organisationUnit);
                }
            });
        } else {
            contribution.getAffiliationStatement().setDisplayAffiliationStatement(
                multilingualContentService.getMultilingualContent(
                    contributionDTO.getDisplayAffiliationStatement()));
        }

        contribution.setOrderNumber(contributionDTO.getOrderNumber());
        contribution.setApproveStatus(
            contributionApprovedByDefault ? ApproveStatus.APPROVED : ApproveStatus.REQUESTED);

        contribution.setDateFrom(
            FlexibleDateConverter.fromDTONullable(contributionDTO.getDateFrom()));
        contribution.setDateTo(FlexibleDateConverter.fromDTONullable(contributionDTO.getDateTo()));

        var researchAreas = researchAreaService.getResearchAreasByIds(
            contributionDTO.getResearchAreasId().stream().toList());
        contribution.setResearchAreas(new HashSet<>(researchAreas));
    }

    protected boolean compareContributions(PersonContribution previousContribution,
                                           PersonContribution contribution) {
        if (contribution instanceof PersonDocumentContribution &&
            !((PersonDocumentContribution) previousContribution).getContributionType()
                .equals(((PersonDocumentContribution) contribution).getContributionType())) {
            return false;
        } else if (contribution instanceof PersonEventContribution &&
            !((PersonEventContribution) previousContribution).getContributionType()
                .equals(((PersonEventContribution) contribution).getContributionType())) {
            return false;
        } else if (contribution instanceof PersonPublicationSeriesContribution &&
            !((PersonPublicationSeriesContribution) previousContribution).getContributionType()
                .equals(
                    ((PersonPublicationSeriesContribution) contribution).getContributionType())) {
            return false;
        }

        if (Objects.nonNull(previousContribution.getPerson()) &&
            Objects.nonNull(contribution.getPerson())) {
            return previousContribution.getPerson().getId()
                .equals(contribution.getPerson().getId());
        }

        return previousContribution.getAffiliationStatement().getDisplayPersonName()
            .getFirstname().equals(
                contribution.getAffiliationStatement().getDisplayPersonName()
                    .getFirstname()) &&
            previousContribution.getAffiliationStatement().getDisplayPersonName()
                .getLastname().equals(
                    contribution.getAffiliationStatement().getDisplayPersonName()
                        .getLastname()) &&
            previousContribution.getAffiliationStatement().getDisplayPersonName()
                .getOtherName().equals(
                    contribution.getAffiliationStatement().getDisplayPersonName()
                        .getOtherName());
    }

    public Optional<User> getUserForContributor(Integer contributorId) {
        return userRepository.findForResearcher(contributorId);
    }

    @Override
    @Transactional
    public void notifyContributor(Notification notification, NotificationType notificationType) {
        if (notificationType.equals(NotificationType.ADDED_TO_PUBLICATION)) {
            createNotification(notification);
        } else if (notificationType.equals(NotificationType.NEW_AUTHOR_UNBINDING) ||
            notificationType.equals(NotificationType.NEW_EMPLOYED_RESEARCHER_UNBINDED) ||
            notificationType.equals(NotificationType.AUTHOR_UNBINDED_BY_EDITOR)) {
            notificationRepository.save(notification);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<User> getEditorUsersForContributionInstitutionIds(Set<Integer> institutionIds) {
        return userRepository.findInstitutionalEditorUsersForInstitutionIds(institutionIds);
    }

    @Override
    @Transactional
    public void notifyAdminsAboutUnbindedContribution(Document document) {
        userRepository.findAllSystemAdminUsers().forEach(adminUser -> {
            notificationRepository.save(
                NotificationFactory.constructAllAuthorsUnbindedNotification(
                    Map.of("title", document.getTitle().stream()
                            .max(Comparator.comparingInt(MultiLingualContent::getPriority))
                            .get()
                            .getContent(),
                        "documentId", String.valueOf(document.getId())),
                    adminUser)
            );
        });
    }

    @Override
    @Transactional
    public void reorderContributions(Set<PersonContribution> contributions,
                                     Integer contributionId,
                                     Integer oldContributionOrderNumber,
                                     Integer newContributionOrderNumber) {
        if (oldContributionOrderNumber > newContributionOrderNumber) {
            contributions.forEach(contribution -> {
                if (contribution.getId().equals(contributionId)) {
                    contribution.setOrderNumber(newContributionOrderNumber);
                } else if (contribution.getOrderNumber() >= newContributionOrderNumber &&
                    contribution.getOrderNumber() < oldContributionOrderNumber) {
                    contribution.setOrderNumber(contribution.getOrderNumber() + 1);
                }
            });
        } else if (oldContributionOrderNumber < newContributionOrderNumber) {
            contributions.forEach(contribution -> {
                if (contribution.getId().equals(contributionId)) {
                    contribution.setOrderNumber(newContributionOrderNumber);
                } else if (contribution.getOrderNumber() > oldContributionOrderNumber &&
                    contribution.getOrderNumber() <= newContributionOrderNumber) {
                    contribution.setOrderNumber(contribution.getOrderNumber() - 1);
                }
            });
        }
    }

    @Override
    @Transactional(readOnly = true)
    @Nullable
    public PersonDocumentContribution findContributionForResearcherAndDocument(Integer personId,
                                                                               Integer documentId) {
        return personContributionRepository.fetchPersonDocumentContributionOnDocument(personId,
            documentId).orElse(null);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Integer> getIdsOfNonRelatedDocuments(Integer organisationUnitId, Integer personId) {
        return personContributionRepository.fetchAllDocumentsWhereInstitutionIsNotListed(personId,
            organisationUnitId);
    }

    @Override
    @Transactional(readOnly = true)
    public void createInvolvementsForRetroactiveExternalContributions() {
        FunctionalUtil.processAllPages(
            1000,
            Sort.by(Sort.Direction.ASC, "id"),
            personContributionRepository::fetchAllWithExistingResearcherAndExternalAffiliation,
            proceedingsPublication ->
                involvementService.addExternalInvolvementToContributor(
                    proceedingsPublication.getPerson().getId(),
                    MultilingualContentConverter.getMultilingualContentDTO(
                        proceedingsPublication.getAffiliationStatement()
                            .getDisplayAffiliationStatement()),
                    Objects.nonNull(proceedingsPublication.getEmploymentTitle()) ?
                        proceedingsPublication.getEmploymentTitle().name() : null,
                    false
                )
        );
    }

    @Override
    protected JpaRepository<PersonContribution, Integer> getEntityRepository() {
        return personContributionRepository;
    }

    private void createNotification(Notification notification) {
        var newOtherNameNotifications =
            notificationRepository.getNewOtherNameNotificationsForUser(
                notification.getUser().getId());
        for (var oldNotification : newOtherNameNotifications) {
            if (haveSameNameFields(oldNotification, notification)) {
                return;
            }
        }

        notificationRepository.save(notification);
    }

    private boolean haveSameNameFields(Notification oldNotification, Notification newNotification) {
        return haveSameField(oldNotification, newNotification, "firstname") &&
            haveSameField(oldNotification, newNotification, "middlename") &&
            haveSameField(oldNotification, newNotification, "lastname");
    }

    private boolean haveSameField(Notification oldNotif, Notification newNotif, String fieldName) {
        String oldValue = oldNotif.getValues().get(fieldName);
        String newValue = newNotif.getValues().get(fieldName);
        return (Objects.isNull(oldValue) && Objects.isNull(newValue)) ||
            Objects.equals(oldValue, newValue);
    }
}
