package rs.teslaris.core.service.impl.person;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rs.teslaris.core.annotation.Traceable;
import rs.teslaris.core.applicationevent.PersonEmploymentOUHierarchyStructureChangedEvent;
import rs.teslaris.core.applicationevent.RevisionCreateEvent;
import rs.teslaris.core.applicationevent.RevisionType;
import rs.teslaris.core.converter.commontypes.FlexibleDateConverter;
import rs.teslaris.core.converter.commontypes.MultilingualContentConverter;
import rs.teslaris.core.converter.document.DocumentFileConverter;
import rs.teslaris.core.converter.person.InvolvementConverter;
import rs.teslaris.core.dto.commontypes.MultilingualContentDTO;
import rs.teslaris.core.dto.document.DocumentFileDTO;
import rs.teslaris.core.dto.document.DocumentFileResponseDTO;
import rs.teslaris.core.dto.person.InternalIdentifierMigrationDTO;
import rs.teslaris.core.dto.person.PersonSnapshotDTO;
import rs.teslaris.core.dto.person.involvement.EducationDTO;
import rs.teslaris.core.dto.person.involvement.EmploymentDTO;
import rs.teslaris.core.dto.person.involvement.EmploymentMigrationDTO;
import rs.teslaris.core.dto.person.involvement.ExtraEmploymentMigrationDTO;
import rs.teslaris.core.dto.person.involvement.InvolvementDTO;
import rs.teslaris.core.dto.person.involvement.MembershipDTO;
import rs.teslaris.core.indexmodel.EntityType;
import rs.teslaris.core.model.commontypes.ApproveStatus;
import rs.teslaris.core.model.commontypes.FlexibleDate;
import rs.teslaris.core.model.commontypes.MultiLingualContent;
import rs.teslaris.core.model.commontypes.ResearchArea;
import rs.teslaris.core.model.commontypes.SdgClassificationTarget;
import rs.teslaris.core.model.document.EmploymentTitle;
import rs.teslaris.core.model.institution.OrganisationUnit;
import rs.teslaris.core.model.person.Education;
import rs.teslaris.core.model.person.Employment;
import rs.teslaris.core.model.person.EmploymentPosition;
import rs.teslaris.core.model.person.Involvement;
import rs.teslaris.core.model.person.InvolvementType;
import rs.teslaris.core.model.person.Membership;
import rs.teslaris.core.repository.document.ThesisRepository;
import rs.teslaris.core.repository.person.EmploymentRepository;
import rs.teslaris.core.repository.person.InvolvementRepository;
import rs.teslaris.core.sdg.SdgClassificationText;
import rs.teslaris.core.sdg.SdgTextBuilders;
import rs.teslaris.core.sdg.SdgTextChanges;
import rs.teslaris.core.service.impl.JPAServiceImpl;
import rs.teslaris.core.service.impl.person.worker.EmploymentMigrationWorker;
import rs.teslaris.core.service.interfaces.commontypes.MultilingualContentService;
import rs.teslaris.core.service.interfaces.commontypes.ResearchAreaService;
import rs.teslaris.core.service.interfaces.document.DocumentFileService;
import rs.teslaris.core.service.interfaces.institution.OrganisationUnitService;
import rs.teslaris.core.service.interfaces.person.EmploymentPositionService;
import rs.teslaris.core.service.interfaces.person.InvolvementService;
import rs.teslaris.core.service.interfaces.person.PersonService;
import rs.teslaris.core.service.interfaces.user.UserService;
import rs.teslaris.core.util.exceptionhandling.exception.NotFoundException;
import rs.teslaris.core.util.migration.MigrationContext;
import rs.teslaris.core.util.restoration.RestorationContext;
import rs.teslaris.core.util.restoration.RestorationSupport;
import rs.teslaris.core.util.sdg.SdgGoalScoreUtil;
import rs.teslaris.core.util.search.CollectionOperations;

@Slf4j
@Service
@RequiredArgsConstructor
@Traceable
public class InvolvementServiceImpl extends JPAServiceImpl<Involvement>
    implements InvolvementService {

    private final PersonService personService;

    private final UserService userService;

    private final OrganisationUnitService organisationUnitService;

    private final MultilingualContentService multilingualContentService;

    private final InvolvementRepository involvementRepository;

    private final DocumentFileService documentFileService;

    private final EmploymentRepository employmentRepository;

    private final ApplicationEventPublisher applicationEventPublisher;

    private final EmploymentMigrationWorker employmentMigrationWorker;

    private final ResearchAreaService researchAreaService;

    private final ThesisRepository thesisRepository;

    private final EmploymentPositionService employmentPositionService;


    @Override
    protected JpaRepository<Involvement, Integer> getEntityRepository() {
        return involvementRepository;
    }

    @Override
    @Deprecated(forRemoval = true)
    public Involvement findInvolvementById(Integer involvementId) {
        return involvementRepository.findById(involvementId)
            .orElseThrow(() -> new NotFoundException("Involvement with given ID does not exist."));
    }

    @Override
    @Transactional(readOnly = true)
    public <T extends Involvement, R> R getInvolvement(Integer involvementId,
                                                       Class<T> involvementClass) {
        var involvement = findOne(involvementId);
        return (R) InvolvementConverter.toDTO(involvementClass.cast(involvement));
    }

    @Override
    @Transactional
    public Education addEducation(Integer personId, EducationDTO education) {
        var personInvolved = personService.findOne(personId);
        var personBeforeChange = personSnapshot(personId);

        var newEducation = new Education();
        setCommonFields(newEducation, education);
        setEducationCommonFields(newEducation, education);

        personInvolved.addInvolvement(newEducation);
        userService.updateResearcherCurrentOrganisationUnitIfBound(personId);

        var savedEducation = involvementRepository.save(newEducation);
        notifyInvolvementSdgText(newEducation, null);

        personService.indexPerson(personInvolved);
        publishPersonRevision(personId, personBeforeChange);

        return savedEducation;
    }

    @Override
    @Transactional
    public Membership addMembership(Integer personId, MembershipDTO membership) {
        var personInvolved = personService.findOne(personId);
        var personBeforeChange = personSnapshot(personId);

        var newMembership = new Membership();
        setCommonFields(newMembership, membership);
        setMembershipCommonFields(newMembership, membership);

        personInvolved.addInvolvement(newMembership);
        userService.updateResearcherCurrentOrganisationUnitIfBound(personId);

        var savedMembership = involvementRepository.save(newMembership);
        notifyInvolvementSdgText(newMembership, null);

        personService.indexPerson(personInvolved);
        publishPersonRevision(personId, personBeforeChange);

        return savedMembership;
    }

    @Override
    @Transactional(readOnly = true)
    public List<EmploymentDTO> getDirectAndIndirectEmploymentsForPerson(Integer personId) {
        var directAndIndirectEmployments = new ArrayList<EmploymentDTO>();

        employmentRepository.findByPersonInvolvedId(personId).forEach(employment -> {
            if (Objects.isNull(employment.getOrganisationUnit())) {
                return;
            }

            if (directAndIndirectEmployments.stream()
                .anyMatch(e -> e.getOrganisationUnitId()
                    .equals(employment.getOrganisationUnit().getId()))) {
                return;
            }

            directAndIndirectEmployments.add(InvolvementConverter.toDTO(employment));

            var employmentOU = employment.getOrganisationUnit();
            organisationUnitService.getSuperOUsHierarchyRecursive(employmentOU.getId())
                .forEach(indirectSuperEmployment -> {
                    if (directAndIndirectEmployments.stream()
                        .anyMatch(e -> e.getOrganisationUnitId().equals(indirectSuperEmployment))) {
                        return;
                    }

                    directAndIndirectEmployments.add(new EmploymentDTO() {{
                        setOrganisationUnitId(indirectSuperEmployment);
                        setOrganisationUnitName(
                            MultilingualContentConverter.getMultilingualContentDTO(
                                organisationUnitService.findOne(indirectSuperEmployment)
                                    .getName()));
                    }});
                });
        });

        return directAndIndirectEmployments;
    }

    @Override
    @Transactional(readOnly = true)
    public List<Integer> getDirectEmploymentInstitutionIdsForPerson(Integer personId) {
        var employmentInstitutionIds = new ArrayList<Integer>();

        employmentRepository.findByPersonInvolvedId(personId).forEach(employment -> {
            if (Objects.isNull(employment.getOrganisationUnit())) {
                return;
            }

            employmentInstitutionIds.add(employment.getOrganisationUnit().getId());
        });

        return employmentInstitutionIds;
    }

    @Override
    @Transactional
    public Employment addEmployment(Integer personId, EmploymentDTO employment) {
        var personInvolved = personService.findOne(personId);
        // TODO: import shouldn't bump minor version per added employment
        var personBeforeChange = personSnapshot(personId);

        var newEmployment = new Employment();
        setCommonFields(newEmployment, employment);
        setEmploymentCommonFields(newEmployment, employment);

        personInvolved.addInvolvement(newEmployment);
        userService.updateResearcherCurrentOrganisationUnitIfBound(personId);

        var personIndex = personService.indexPerson(personInvolved);
        personService.savePersonEmploymentHierarchyIds(personInvolved, personIndex);

        var savedEmployment = involvementRepository.save(newEmployment);
        notifyInvolvementSdgText(newEmployment, null);

        // TODO: import shouldn't bump minor version per added employment
        publishPersonRevision(personId, personBeforeChange);

        applicationEventPublisher.publishEvent(
            new PersonEmploymentOUHierarchyStructureChangedEvent(personId));

        return savedEmployment;
    }

    @Override
    @Transactional
    public EmploymentDTO migrateEmployment(EmploymentMigrationDTO employmentMigrationRequest) {
        var employment =
            employmentMigrationWorker.performLegacyMigration(employmentMigrationRequest);

        return InvolvementConverter.toDTO(employment);
    }

    @Override
    public void migrateEmployment(List<ExtraEmploymentMigrationDTO> request,
                                  LocalDate initialMigrationDate,
                                  Integer additionalInstitutionToLook,
                                  LocalDate alumniEmploymentEndDate) {
        var resolvedAlumniEmploymentEndDate = Objects.nonNull(alumniEmploymentEndDate)
            ? alumniEmploymentEndDate
            : LocalDate.of(LocalDate.now().getYear(), 12, 31);

        var handledInstitutionIds = new HashSet<Integer>();

        if (Objects.nonNull(additionalInstitutionToLook)) {
            handledInstitutionIds.addAll(
                organisationUnitService.getOrganisationUnitIdsFromSubHierarchy(
                    additionalInstitutionToLook));
        }

        var handledPersonIds = new HashSet<Integer>();

        for (var migration : request) {
            log.info("Handling migration for {} {} with accounting ID {}",
                migration.personName().getFirstname(),
                migration.personName().getLastname(),
                migration.personAccountingId()
            );

            employmentMigrationWorker.processSingleMigration(migration, handledInstitutionIds,
                handledPersonIds);
        }

        var employmentIdsForDeletion = new ArrayList<Integer>();
        var personIdsForDeletion = new ArrayList<Integer>();

        for (var institutionId : handledInstitutionIds) {
            log.info("Cleaning up alumni for institution with ID {}", institutionId);

            for (var employment :
                employmentRepository.findByEmploymentInstitutionId(institutionId)) {
                employmentMigrationWorker.cleanupAlumni(employment, handledPersonIds,
                    employmentIdsForDeletion, personIdsForDeletion, initialMigrationDate,
                    resolvedAlumniEmploymentEndDate);
            }
        }

        log.info("STALE DATA CLEANUP SUMMARY:");
        log.info("Employment records marked for deletion: {} - IDs: {}",
            employmentIdsForDeletion.size(), employmentIdsForDeletion);
        log.info("Person records marked for deletion: {} - IDs: {}",
            personIdsForDeletion.size(), personIdsForDeletion);
    }

    @Override
    @Transactional
    public void migrateEmployeeInternalIdentifiers(InternalIdentifierMigrationDTO dto) {
        dto.oldToInternalIdMapping().forEach((oldId, internalId) -> {
            var person = personService.findPersonByOldId(oldId);
            if (Objects.isNull(person)) {
                log.warn("Person with old ID {} does not exist.", oldId);
                return;
            }

            if (dto.accountingIds()) {
                person.getAccountingIds()
                    .add(String.valueOf(internalId));
            } else {
                person.getInternalIdentifiers()
                    .add(String.valueOf(internalId));
            }

            personService.save(person);
        });
    }

    @Override
    @Transactional
    public DocumentFileResponseDTO addInvolvementProof(DocumentFileDTO proof,
                                                       Integer involvementId) {
        var involvement = findOne(involvementId);
        var documentFile = documentFileService.saveNewPersonalDocument(proof, false,
            involvement.getPersonInvolved());
        involvement.getProofs().add(documentFile);
        involvementRepository.save(involvement);

        return DocumentFileConverter.toDTO(documentFile);
    }

    @Override
    @Transactional
    public void deleteProof(Integer proofId, Integer involvementId) {
        var involvement = findOne(involvementId);
        var documentFile = documentFileService.findDocumentFileById(proofId);

        involvement.setProofs(involvement.getProofs().stream()
            .filter(proof -> !Objects.equals(proof.getId(), proofId)).collect(
                Collectors.toSet()));
        save(involvement);

        documentFileService.deleteDocumentFile(documentFile.getServerFilename());
    }

    @Override
    @Transactional
    public DocumentFileResponseDTO updateProof(Integer proofId, Integer involvementId,
                                               DocumentFileDTO updatedProof) {
        return documentFileService.editDocumentFile(updatedProof, false);
    }

    @Override
    @Transactional
    public void updateEducation(Integer involvementId, EducationDTO education) {
        var educationToUpdate = castInvolvement(involvementId, Education.class);
        var personId = educationToUpdate.getPersonInvolved().getId();
        var personBeforeChange = personSnapshot(personId);
        var sdgTextBefore = SdgTextBuilders.forInvolvement(educationToUpdate);

        clearCommonCollections(educationToUpdate);
        educationToUpdate.getTitle().clear();
        educationToUpdate.getAbbreviationTitle().clear();
        educationToUpdate.getSupervisors().clear();

        if (Objects.nonNull(educationToUpdate.getCourseCode())) {
            educationToUpdate.getCourseCode().clear();
        }
        if (Objects.nonNull(educationToUpdate.getDegreeClassification())) {
            educationToUpdate.getDegreeClassification().clear();
        }

        setCommonFields(educationToUpdate, education);
        setEducationCommonFields(educationToUpdate, education);

        involvementRepository.save(educationToUpdate);
        notifyInvolvementSdgText(educationToUpdate, sdgTextBefore);
        userService.updateResearcherCurrentOrganisationUnitIfBound(personId);

        personService.indexPerson(educationToUpdate.getPersonInvolved());
        publishPersonRevision(personId, personBeforeChange);
    }

    @Override
    @Transactional
    public void updateMembership(Integer involvementId, MembershipDTO membership) {
        var membershipToUpdate = castInvolvement(involvementId, Membership.class);
        var personId = membershipToUpdate.getPersonInvolved().getId();
        var personBeforeChange = personSnapshot(personId);
        var sdgTextBefore = SdgTextBuilders.forInvolvement(membershipToUpdate);

        clearCommonCollections(membershipToUpdate);
        membershipToUpdate.getContributionDescription().clear();
        membershipToUpdate.getRole().clear();

        setCommonFields(membershipToUpdate, membership);
        setMembershipCommonFields(membershipToUpdate, membership);

        involvementRepository.save(membershipToUpdate);
        notifyInvolvementSdgText(membershipToUpdate, sdgTextBefore);
        userService.updateResearcherCurrentOrganisationUnitIfBound(personId);

        personService.indexPerson(membershipToUpdate.getPersonInvolved());
        publishPersonRevision(personId, personBeforeChange);
    }

    @Override
    @Transactional
    public void updateEmployment(Integer involvementId, EmploymentDTO employment) {
        var employmentToUpdate = castInvolvement(involvementId, Employment.class);
        var personId = employmentToUpdate.getPersonInvolved().getId();
        var personBeforeChange = personSnapshot(personId);
        var sdgTextBefore = SdgTextBuilders.forInvolvement(employmentToUpdate);

        clearCommonCollections(employmentToUpdate);
        employmentToUpdate.getRole().clear();

        setCommonFields(employmentToUpdate, employment);
        setEmploymentCommonFields(employmentToUpdate, employment);

        involvementRepository.save(employmentToUpdate);
        notifyInvolvementSdgText(employmentToUpdate, sdgTextBefore);
        userService.updateResearcherCurrentOrganisationUnitIfBound(personId);

        publishPersonRevision(personId, personBeforeChange);

        var personIndex = personService.indexPerson(employmentToUpdate.getPersonInvolved());
        personService.savePersonEmploymentHierarchyIds(employmentToUpdate.getPersonInvolved(),
            personIndex);

        applicationEventPublisher.publishEvent(
            new PersonEmploymentOUHierarchyStructureChangedEvent(personId));
    }

    @Override
    @Transactional
    public void deleteInvolvement(Integer involvementId) {
        var involvementToDelete = findOne(involvementId);
        var person = involvementToDelete.getPersonInvolved();
        var personBeforeChange = personSnapshot(person.getId());

        involvementToDelete.getProofs()
            .forEach(proof -> documentFileService.deleteDocumentFile(proof.getServerFilename()));

        delete(involvementId);
        userService.updateResearcherCurrentOrganisationUnitIfBound(person.getId());

        if (involvementToDelete instanceof Employment) {
            applicationEventPublisher.publishEvent(
                new PersonEmploymentOUHierarchyStructureChangedEvent(
                    involvementToDelete.getPersonInvolved().getId()));
        }

        person.removeInvolvement(involvementToDelete);

        publishPersonRevision(person.getId(), personBeforeChange);

        var personIndex = personService.indexPerson(person);
        personService.savePersonEmploymentHierarchyIds(person, personIndex);
    }

    @Override
    @Transactional
    public void endEmployment(Integer institutionId, Integer personId) {
        var employment =
            involvementRepository.findActiveEmploymentForPersonAndInstitution(institutionId,
                personId);
        if (employment.isEmpty()) {
            throw new NotFoundException(
                "Employment with that person and institution does not exist.");
        }

        var personBeforeChange = personSnapshot(personId);

        employment.get().setDateTo(FlexibleDate.now());
        employmentRepository.save(employment.get());

        publishPersonRevision(personId, personBeforeChange);

        var personIndex = personService.indexPerson(employment.get().getPersonInvolved());
        personService.savePersonEmploymentHierarchyIds(employment.get().getPersonInvolved(),
            personIndex);

        applicationEventPublisher.publishEvent(new PersonEmploymentOUHierarchyStructureChangedEvent(
            employment.get().getPersonInvolved().getId()));
    }

    @Override
    @Transactional
    public EmploymentTitle getCurrentEmploymentTitle(Integer personId) {
        return employmentRepository.findByPersonInvolvedId(personId).stream()
            .filter(employment -> employment.getDateTo() == null)
            .map(Employment::getEmploymentPosition)
            .map(this::mapToEmploymentTitle)
            .filter(Objects::nonNull)
            .findFirst()
            .orElse(null);
    }

    private EmploymentTitle mapToEmploymentTitle(EmploymentPosition position) {
        if (Objects.isNull(position)) {
            return null;
        }

        return switch (position) {
            case FULL_PROFESSOR -> EmploymentTitle.FULL_PROFESSOR;
            case ASSISTANT_PROFESSOR -> EmploymentTitle.ASSISTANT_PROFESSOR;
            case ASSOCIATE_PROFESSOR -> EmploymentTitle.ASSOCIATE_PROFESSOR;
            case SCIENTIFIC_COLLABORATOR -> EmploymentTitle.SCIENTIFIC_COLLABORATOR;
            case SENIOR_SCIENTIFIC_COLLABORATOR -> EmploymentTitle.SENIOR_SCIENTIFIC_COLLABORATOR;
            case SCIENTIFIC_ADVISOR -> EmploymentTitle.SCIENTIFIC_ADVISOR;
            case PROFESSOR_EMERITUS -> EmploymentTitle.PROFESSOR_EMERITUS;
            case RETIRED_PROFESSOR -> EmploymentTitle.RETIRED_PROFESSOR;
            case PROFESSOR_ENGINEER_HABILITATED -> EmploymentTitle.PROFESSOR_ENGINEER_HABILITATED;
            default -> null;
        };
    }

    /**
     * Involvements are CRUDed on their own endpoints, but a person revision has to describe the
     * person as a whole, so every involvement change records one. The snapshot is read through the
     * person service rather than assembled from the in-memory collection: the converter looks the
     * involvements up, which flushes pending writes, while the entity's own collection can be a
     * statement behind the change that is being recorded.
     */
    private boolean thesisExists(Integer thesisId) {
        return !RestorationContext.isActive() || thesisRepository.existsById(thesisId);
    }

    private PersonSnapshotDTO personSnapshot(Integer personId) {
        // A migration records no revisions, so the snapshot it would be compared against is not
        // worth reading and converting.
        if (MigrationContext.isActive()) {
            return null;
        }

        return personService.readPersonSnapshot(personId);
    }

    private void publishPersonRevision(Integer personId, PersonSnapshotDTO personBeforeChange) {
        if (!MigrationContext.isActive()) {
            applicationEventPublisher.publishEvent(
                new RevisionCreateEvent(
                    EntityType.PERSON.name(),
                    personId,
                    personBeforeChange,
                    personSnapshot(personId),
                    RevisionType.UPDATE
                )
            );
        }
    }

    /**
     * Guards the cast the update methods used to make blindly. An ID whose involvement is of
     * another kind is a caller error rather than a {@code ClassCastException} in the middle of a
     * transaction.
     */
    private <T extends Involvement> T castInvolvement(Integer involvementId,
                                                      Class<T> involvementClass) {
        var involvement = findOne(involvementId);

        if (!involvementClass.isInstance(involvement)) {
            throw new NotFoundException(
                String.format("Involvement with ID %d is not %s.", involvementId,
                    involvementClass.getSimpleName()));
        }

        return involvementClass.cast(involvement);
    }

    private void notifyInvolvementSdgText(Involvement involvement,
                                          SdgClassificationText before) {
        if (Objects.isNull(involvement)) {
            return;
        }

        SdgTextChanges.onSave(applicationEventPublisher, SdgClassificationTarget.INVOLVEMENT,
            involvement, before, SdgTextBuilders.forInvolvement(involvement));
    }

    private void setCommonFields(Involvement involvement, InvolvementDTO commonFields) {
        // An involvement already has a weaker way to name where it happened, so an institution
        // deleted since the revision was captured degrades to the display name instead of failing.
        var organisationUnit = Objects.nonNull(commonFields.getOrganisationUnitId()) &&
            commonFields.getOrganisationUnitId() > 0
            ? RestorationSupport.resolveDegradable(commonFields.getOrganisationUnitId(),
            organisationUnitService, organisationUnitService::findOrganisationUnitById,
            "organisationUnitId", "restoreInvolvementInstitutionExternalMessage",
            List.of(String.valueOf(commonFields.getOrganisationUnitId())))
            : null;

        if (Objects.nonNull(organisationUnit)) {
            involvement.setOrganisationUnit(organisationUnit);
            involvement.getDisplayOrganisationUnit().clear();
        } else {
            involvement.setOrganisationUnit(null);
            var affiliationStatements = multilingualContentService.getMultilingualContent(
                commonFields.getDisplayOrganisationUnit());
            involvement.setDisplayOrganisationUnit(affiliationStatements);
        }

        involvement.setDateFrom(FlexibleDateConverter.fromDTONullable(commonFields.getDateFrom()));
        involvement.setDateTo(FlexibleDateConverter.fromDTONullable(commonFields.getDateTo()));
        involvement.setApproveStatus(ApproveStatus.APPROVED);
        involvement.setInvolvementType(commonFields.getInvolvementType());
        involvement.setFavorite(
            Objects.requireNonNullElse(commonFields.getFavorite(), false));

        if (Objects.nonNull(commonFields.getUris())) {
            if (Objects.isNull(involvement.getUris())) {
                involvement.setUris(new HashSet<>());
            }

            involvement.getUris().addAll(commonFields.getUris());
        }

        var description =
            multilingualContentService.getMultilingualContent(commonFields.getDescription());
        var keywords =
            multilingualContentService.getMultilingualContent(commonFields.getKeywords());
        involvement.setDescription(description);
        involvement.setKeywords(keywords);
        involvement.setSdgs(
            SdgGoalScoreUtil.applyUserSelection(involvement.getSdgs(), commonFields.getSdgs()));

        var requestedResearchAreaIds = commonFields.getResearchAreasId().stream().toList();
        var researchAreas = researchAreaService.getResearchAreasByIds(requestedResearchAreaIds);

        RestorationSupport.reportMissingFromBulkLookup(requestedResearchAreaIds,
            researchAreas.stream().map(ResearchArea::getId).toList(), "researchAreasId",
            "restoreResearchAreaMissingMessage");

        involvement.setResearchAreas(new HashSet<>(researchAreas));

        var requestedHostInstitutionIds = commonFields.getHostInstitutionIds().stream().toList();
        var hostInstitutions =
            organisationUnitService.getOrganisationUnitsByIds(requestedHostInstitutionIds);

        RestorationSupport.reportMissingFromBulkLookup(requestedHostInstitutionIds,
            hostInstitutions.stream().map(OrganisationUnit::getId).toList(), "hostInstitutionIds",
            "restoreHostInstitutionMissingMessage");

        involvement.setHostInstitutions(new HashSet<>(hostInstitutions));
    }

    private void clearCommonCollections(Involvement involvement) {
        involvement.getDisplayOrganisationUnit().clear();
        involvement.getProofs().clear();

        if (Objects.nonNull(involvement.getDescription())) {
            involvement.getDescription().clear();
        }

        if (Objects.nonNull(involvement.getKeywords())) {
            involvement.getKeywords().clear();
        }
    }

    @Override
    @Async("taskExecutor")
    @Transactional
    public void addExternalInvolvementToContributor(Integer personId,
                                                    List<MultilingualContentDTO> externalInstitutionName,
                                                    String employmentTitle,
                                                    boolean performPersonUserCheck) {
        if (Objects.isNull(personId)) {
            return;
        }

        if (performPersonUserCheck &&
            Objects.nonNull(personService.findOne(personId).getUser())) {
            log.info("User account bound to PERSON with ID {}. Skipping...", personId);
            return;
        }

        if (employmentRepository.findExternalByPersonInvolvedId(personId).stream()
            .anyMatch(employment ->
                CollectionOperations.hasCaseInsensitiveMatch(
                    externalInstitutionName.stream().map(MultilingualContentDTO::getContent)
                        .collect(Collectors.toSet()),
                    employment.getDisplayOrganisationUnit().stream()
                        .map(MultiLingualContent::getContent).collect(Collectors.toSet()),
                    false))) {
            log.info("External contribution already exists for PERSON with ID {}. Skipping...",
                personId);
            return;
        }

        log.info("Adding external contribution for PERSON with ID {}.", personId);

        if (Objects.nonNull(employmentTitle) && employmentTitle.equals("ACADEMICIAN")) {
            employmentTitle = "FULL_PROFESSOR";
        }

        var finalEmploymentTitle = employmentTitle;
        addEmployment(personId, new EmploymentDTO() {{
            setInvolvementType(InvolvementType.EMPLOYED_AT);
            setDisplayOrganisationUnit(externalInstitutionName);

            if (Objects.nonNull(finalEmploymentTitle)) {
                setEmploymentPosition(EmploymentPosition.valueOf(finalEmploymentTitle));
            }
        }});

        log.info("Successfully added external contribution for PERSON with ID {}.", personId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<List<MultilingualContentDTO>> getExternalInstitutionSuggestions(Integer personId) {
        return employmentRepository.findExternalByPersonInvolvedId(personId).stream().map(
            employment -> MultilingualContentConverter.getMultilingualContentDTO(
                employment.getDisplayOrganisationUnit())).toList();
    }

    private void setEducationCommonFields(Education target, EducationDTO dto) {
        var title = multilingualContentService.getMultilingualContent(dto.getTitle());
        var abbreviationTitle =
            multilingualContentService.getMultilingualContent(dto.getAbbreviationTitle());
        var courseCode =
            multilingualContentService.getMultilingualContent(dto.getCourseCode());
        var degreeClassification =
            multilingualContentService.getMultilingualContent(dto.getDegreeClassification());

        target.setTitle(title);
        target.setAbbreviationTitle(abbreviationTitle);
        target.setDegreeType(dto.getDegreeType());
        target.setEducationStatus(dto.getEducationStatus());
        target.setCourseCode(courseCode);
        target.setDegreeClassification(degreeClassification);

        if (CollectionOperations.containsValues(dto.getResearchAreasId())) {
            var requestedResearchAreaIds = dto.getResearchAreasId().stream().toList();
            var researchAreas = researchAreaService.getResearchAreasByIds(requestedResearchAreaIds);

            RestorationSupport.reportMissingFromBulkLookup(requestedResearchAreaIds,
                researchAreas.stream().map(ResearchArea::getId).toList(), "researchAreasId",
                "restoreResearchAreaMissingMessage");

            target.setResearchAreas(new HashSet<>(researchAreas));
        }

        // getReferenceById hands back a proxy that only fails when it is touched, which during a
        // restore would surface as an opaque error at flush time rather than a dropped reference.
        if (Objects.nonNull(dto.getThesisId()) &&
            thesisExists(dto.getThesisId())) {
            target.setThesis(thesisRepository.getReferenceById(dto.getThesisId()));
        } else {
            target.setThesis(null);
        }

        if (CollectionOperations.containsValues(dto.getSupervisorIds())) {
            dto.getSupervisorIds().stream()
                .map(id -> RestorationSupport.resolveOptional(id, personService,
                    personService::findOne, "supervisorIds", "restoreSupervisorMissingMessage"))
                .filter(Objects::nonNull)
                .forEach(target.getSupervisors()::add);

            if (target.getSupervisors().isEmpty()) {
                target.setDisplayThesisSupervisors(
                    multilingualContentService.getMultilingualContent(
                        dto.getDisplaySupervisors()));
            }
        } else {
            var displaySupervisors = multilingualContentService.getMultilingualContent(
                dto.getDisplaySupervisors());
            target.setDisplayThesisSupervisors(displaySupervisors);
        }
    }

    private void setMembershipCommonFields(Membership target, MembershipDTO dto) {
        var contributorDescription = multilingualContentService.getMultilingualContent(
            dto.getContributionDescription());
        var role = multilingualContentService.getMultilingualContent(dto.getRole());

        target.setContributionDescription(contributorDescription);
        target.setRole(role);
        target.setMembershipType(dto.getMembershipType());
    }

    private void setEmploymentCommonFields(Employment target, EmploymentDTO dto) {
        target.setEmploymentPosition(dto.getEmploymentPosition());

        if (Objects.nonNull(dto.getEmploymentPositionId())) {
            target.setEmploymentPositionHierarchy(
                RestorationSupport.resolveOptional(dto.getEmploymentPositionId(),
                    employmentPositionService, employmentPositionService::findOne,
                    "employmentPositionId", "restoreEmploymentPositionMissingMessage"));
        } else {
            target.setEmploymentPositionHierarchy(null);
        }

        if (Objects.nonNull(dto.getRole())) {
            target.setRole(
                multilingualContentService.getMultilingualContent(dto.getRole()));
        } else {
            target.setRole(null);
        }
    }

    @Scheduled(cron = "0 0 3 * * ?") // Every day at 03:00 AM
    protected void reindexEmploymentInformationForEmploymentsThatExpireToday() {
        employmentRepository.findEmploymentsExpiringToday().forEach(
            employment -> applicationEventPublisher.publishEvent(
                new PersonEmploymentOUHierarchyStructureChangedEvent(
                    employment.getPersonInvolved().getId())));
    }
}
