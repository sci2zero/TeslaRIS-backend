package rs.teslaris.core.service.impl.person;

import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch._types.FieldValue;
import co.elastic.clients.elasticsearch._types.query_dsl.BoolQuery;
import co.elastic.clients.elasticsearch._types.query_dsl.DisMaxQuery;
import co.elastic.clients.elasticsearch._types.query_dsl.MatchPhraseQuery;
import co.elastic.clients.elasticsearch._types.query_dsl.MatchQuery;
import co.elastic.clients.elasticsearch._types.query_dsl.Query;
import co.elastic.clients.elasticsearch._types.query_dsl.TermQuery;
import co.elastic.clients.elasticsearch._types.query_dsl.WildcardQuery;
import com.google.i18n.phonenumbers.NumberParseException;
import com.google.i18n.phonenumbers.PhoneNumberUtil;
import jakarta.annotation.Nullable;
import java.io.IOException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.BiConsumer;
import java.util.function.Supplier;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rs.teslaris.core.annotation.Traceable;
import rs.teslaris.core.applicationevent.PersonResearchAreasChangedEvent;
import rs.teslaris.core.applicationevent.PublicVisibilityChangedEvent;
import rs.teslaris.core.applicationevent.ReindexExternalIndicatorsEvent;
import rs.teslaris.core.applicationevent.RevisionCreateEvent;
import rs.teslaris.core.applicationevent.RevisionType;
import rs.teslaris.core.converter.commontypes.FlexibleDateConverter;
import rs.teslaris.core.converter.person.InvolvementConverter;
import rs.teslaris.core.converter.person.PersonConverter;
import rs.teslaris.core.dto.commontypes.FlexibleDateDTO;
import rs.teslaris.core.dto.commontypes.MultilingualContentDTO;
import rs.teslaris.core.dto.commontypes.ProfilePhotoOrLogoDTO;
import rs.teslaris.core.dto.commontypes.SdgGoalScoreDTO;
import rs.teslaris.core.dto.person.BasicPersonDTO;
import rs.teslaris.core.dto.person.ContactDTO;
import rs.teslaris.core.dto.person.ImportPersonDTO;
import rs.teslaris.core.dto.person.LanguageKnowledgeDTO;
import rs.teslaris.core.dto.person.PersonIdentifierable;
import rs.teslaris.core.dto.person.PersonNameDTO;
import rs.teslaris.core.dto.person.PersonResponseDTO;
import rs.teslaris.core.dto.person.PersonSnapshotDTO;
import rs.teslaris.core.dto.person.PersonUserResponseDTO;
import rs.teslaris.core.dto.person.PersonalInfoDTO;
import rs.teslaris.core.dto.person.PostalAddressDTO;
import rs.teslaris.core.dto.person.involvement.InvolvementDTO;
import rs.teslaris.core.export.ProjectExportSource;
import rs.teslaris.core.indexmodel.DocumentPublicationType;
import rs.teslaris.core.indexmodel.EntityType;
import rs.teslaris.core.indexmodel.PersonIndex;
import rs.teslaris.core.indexrepository.DocumentPublicationIndexRepository;
import rs.teslaris.core.indexrepository.PersonIndexRepository;
import rs.teslaris.core.indexrepository.PrizeIndexRepository;
import rs.teslaris.core.model.commontypes.ApproveStatus;
import rs.teslaris.core.model.commontypes.Country;
import rs.teslaris.core.model.commontypes.FlexibleDate;
import rs.teslaris.core.model.commontypes.MultiLingualContent;
import rs.teslaris.core.model.commontypes.ProfilePhotoOrLogo;
import rs.teslaris.core.model.commontypes.SdgClassificationTarget;
import rs.teslaris.core.model.document.PersonDocumentContribution;
import rs.teslaris.core.model.identifier.PersonIdentifier;
import rs.teslaris.core.model.person.Contact;
import rs.teslaris.core.model.person.Employment;
import rs.teslaris.core.model.person.Involvement;
import rs.teslaris.core.model.person.InvolvementType;
import rs.teslaris.core.model.person.LanguageKnowledge;
import rs.teslaris.core.model.person.Person;
import rs.teslaris.core.model.person.PersonFieldVisibility;
import rs.teslaris.core.model.person.PersonName;
import rs.teslaris.core.model.person.PersonNameType;
import rs.teslaris.core.model.person.PersonalInfo;
import rs.teslaris.core.model.person.PostalAddress;
import rs.teslaris.core.model.user.User;
import rs.teslaris.core.repository.document.DocumentRepository;
import rs.teslaris.core.repository.document.PersonContributionRepository;
import rs.teslaris.core.repository.identifier.PersonIdentifierRepository;
import rs.teslaris.core.repository.person.ExpertiseOrSkillRepository;
import rs.teslaris.core.repository.person.InvolvementRepository;
import rs.teslaris.core.repository.person.PersonFieldVisibilityRepository;
import rs.teslaris.core.repository.person.PersonRepository;
import rs.teslaris.core.repository.person.PrizeRepository;
import rs.teslaris.core.sdg.SdgTextBuilders;
import rs.teslaris.core.sdg.SdgTextChanges;
import rs.teslaris.core.service.impl.JPAServiceImpl;
import rs.teslaris.core.service.impl.person.worker.PersonEmploymentWorker;
import rs.teslaris.core.service.interfaces.commontypes.CountryService;
import rs.teslaris.core.service.interfaces.commontypes.CrisContextInformationService;
import rs.teslaris.core.service.interfaces.commontypes.IndexBulkUpdateService;
import rs.teslaris.core.service.interfaces.commontypes.LanguageService;
import rs.teslaris.core.service.interfaces.commontypes.LanguageTagService;
import rs.teslaris.core.service.interfaces.commontypes.MultilingualContentService;
import rs.teslaris.core.service.interfaces.commontypes.ResearchAreaService;
import rs.teslaris.core.service.interfaces.commontypes.SearchService;
import rs.teslaris.core.service.interfaces.document.FileService;
import rs.teslaris.core.service.interfaces.identifier.IdentifierService;
import rs.teslaris.core.service.interfaces.institution.OrganisationUnitService;
import rs.teslaris.core.service.interfaces.person.PersonNameService;
import rs.teslaris.core.service.interfaces.person.PersonService;
import rs.teslaris.core.util.exceptionhandling.exception.NotFoundException;
import rs.teslaris.core.util.exceptionhandling.exception.PersonReferenceConstraintViolationException;
import rs.teslaris.core.util.files.ImageUtil;
import rs.teslaris.core.util.functional.FunctionalUtil;
import rs.teslaris.core.util.functional.Pair;
import rs.teslaris.core.util.functional.Triple;
import rs.teslaris.core.util.language.LanguageAbbreviations;
import rs.teslaris.core.util.migration.MigrationContext;
import rs.teslaris.core.util.persistence.IdentifierUtil;
import rs.teslaris.core.util.reindex.ReindexResumeState;
import rs.teslaris.core.util.restoration.RestorationSupport;
import rs.teslaris.core.util.sdg.SdgGoalScoreUtil;
import rs.teslaris.core.util.search.ExpressionTransformer;
import rs.teslaris.core.util.search.SearchFieldsLoader;
import rs.teslaris.core.util.search.StringUtil;
import rs.teslaris.core.util.session.SessionUtil;
import rs.teslaris.core.util.visibility.PublicVisibility;
import rs.teslaris.core.util.visibility.PublicVisibilityQueries;
import rs.teslaris.core.util.visibility.VisibilityFilter;

@Service
@RequiredArgsConstructor
@Traceable
@Slf4j
public class PersonServiceImpl extends JPAServiceImpl<Person> implements PersonService {

    private static final Comparator<PersonNameDTO> PERSON_NAME_COMPARATOR =
        Comparator
            .comparing(PersonNameDTO::getLastname,
                Comparator.nullsFirst(String.CASE_INSENSITIVE_ORDER))
            .thenComparing(PersonNameDTO::getFirstname,
                Comparator.nullsFirst(String.CASE_INSENSITIVE_ORDER))
            .thenComparing(PersonNameDTO::getOtherName,
                Comparator.nullsFirst(String.CASE_INSENSITIVE_ORDER))
            .thenComparing(PersonNameDTO::getDateFrom,
                Comparator.nullsFirst(FlexibleDateDTO.COMPONENT_ORDER))
            .thenComparing(PersonNameDTO::getDateTo,
                Comparator.nullsFirst(FlexibleDateDTO.COMPONENT_ORDER))
            .thenComparing(PersonNameDTO::getPersonNameType,
                Comparator.nullsFirst(Enum::compareTo));

    private final PersonRepository personRepository;

    private final PersonIdentifierRepository personIdentifierRepository;

    private final IdentifierService identifierService;

    private final CrisContextInformationService crisContextInformationService;

    private final SearchService<PersonIndex> searchService;

    private final ExpressionTransformer expressionTransformer;

    private final PersonIndexRepository personIndexRepository;

    private final OrganisationUnitService organisationUnitService;

    private final CountryService countryService;

    private final LanguageTagService languageTagService;

    private final LanguageService languageService;

    private final ResearchAreaService researchAreaService;

    private final PersonNameService personNameService;

    private final PersonContributionRepository personContributionRepository;

    private final DocumentRepository documentRepository;

    private final ProjectExportSource projectExportSource;

    private final IndexBulkUpdateService indexBulkUpdateService;

    private final DocumentPublicationIndexRepository documentPublicationIndexRepository;

    private final MultilingualContentService multilingualContentService;

    private final FileService fileService;

    private final SearchFieldsLoader searchFieldsLoader;

    private final ElasticsearchClient elasticsearchClient;

    private final PersonEmploymentWorker personEmploymentWorker;

    private final InvolvementRepository involvementRepository;

    private final ExpertiseOrSkillRepository expertiseOrSkillRepository;

    private final PrizeRepository prizeRepository;

    private final PrizeIndexRepository prizeIndexRepository;

    private final PersonFieldVisibilityRepository personFieldVisibilityRepository;

    private final ApplicationEventPublisher applicationEventPublisher;

    private final Pattern orcidRegexPattern =
        Pattern.compile("^\\d{4}-\\d{4}-\\d{4}-[\\dX]{4}$", Pattern.CASE_INSENSITIVE);

    @Value("${person.approved_by_default}")
    private Boolean approvedByDefault;

    @Value("${default.region-code}")
    private String defaultRegionCode;


    private static PersonNameDTO normalizePersonName(PersonNameDTO dto) {
        return new PersonNameDTO(
            null,
            dto.getFirstname(),
            dto.getOtherName(),
            dto.getLastname(),
            dto.getDateFrom(),
            dto.getDateTo(),
            dto.getPersonNameType()
        );
    }

    @Override
    protected JpaRepository<Person, Integer> getEntityRepository() {
        return personRepository;
    }

    @Override
    @Transactional
    @Deprecated(forRemoval = true)
    public Person findPersonById(Integer id) {
        return personRepository.findById(id)
            .orElseThrow(() -> new NotFoundException("Person with given ID does not exist."));
    }

    @Override
    @Transactional
    @Nullable
    public PersonResponseDTO readPersonByScopusId(String scopusAuthorId) {
        var personOptional = personRepository.findPersonByScopusAuthorId(scopusAuthorId);

        return personOptional.map(PersonConverter::toDTO).orElse(null);
    }

    @Override
    @Transactional
    @Nullable
    public Optional<User> findUserByIdentifier(String identifier) {
        if (Objects.isNull(identifier) || identifier.isBlank()) {
            return Optional.empty();
        }

        return personRepository.findUserForPersonIdentifier(identifier);
    }

    @Override
    @Transactional
    @Nullable
    public Person findPersonByOldId(Integer oldId) {
        return personRepository.findPersonByOldIdsContains(oldId).orElse(null);
    }

    @Override
    @Transactional(readOnly = true)
    public PersonResponseDTO readPersonWithBasicInfo(Integer id) {
        var person = personRepository.findApprovedPersonById(id);

        if (person.isEmpty()) {
            personIndexRepository.findByDatabaseId(id).ifPresent(personIndexRepository::delete);
            throw new NotFoundException("Person with given ID does not exist.");
        }

        if (PublicVisibility.isHiddenFromCurrentUser(person.get().getPublicationCandidate())) {
            throw new NotFoundException("Person with given ID does not exist.");
        }

        return PersonConverter.toDTO(person.get());
    }

    @Override
    @Transactional(readOnly = true)
    public PersonSnapshotDTO readPersonSnapshot(Integer id) {
        return PersonConverter.toSnapshotDTO(findOne(id));
    }

    @Override
    @Transactional(readOnly = true)
    public PersonResponseDTO readPersonWithBasicInfoForOldId(Integer oldId) {
        var personToReturn = findPersonByOldId(oldId);

        if (Objects.isNull(personToReturn) ||
            PublicVisibility.isHiddenFromCurrentUser(personToReturn.getPublicationCandidate())) {
            throw new NotFoundException("Person with given 'OLD ID' does not exist.");
        }

        return PersonConverter.toDTO(personToReturn);
    }

    @Override
    @Transactional(readOnly = true)
    public PersonUserResponseDTO readPersonWithUser(Integer id) {
        var person = personRepository.findApprovedPersonByIdWithUser(id)
            .filter(found -> !PublicVisibility.isHiddenFromCurrentUser(
                found.getPublicationCandidate()))
            .orElseThrow(() -> new NotFoundException("Person with given ID does not exist."));
        return PersonConverter.toDTOWithUser(person);
    }

    @Override
    @Transactional
    public boolean isPersonEmployedInOrganisationUnit(Integer personId,
                                                      Integer organisationUnitId) {
        var person = findOne(personId);

        var allPossibleInstitutions =
            organisationUnitService.getOrganisationUnitIdsFromSubHierarchy(organisationUnitId);

        for (var personInvolvement : person.getInvolvements()) {
            if (Objects.isNull(personInvolvement.getOrganisationUnit())) {
                continue;
            }

            var personOrganisationUnitId = personInvolvement.getOrganisationUnit().getId();

            if (personInvolvement.getInvolvementType().equals(InvolvementType.EMPLOYED_AT) &&
                allPossibleInstitutions.contains(personOrganisationUnitId)) {
                return true;
            }
        }

        return false;
    }

    @Override
    @Transactional
    public Person createPersonWithBasicInfo(BasicPersonDTO personDTO, Boolean index) {
        var status = approvedByDefault ? ApproveStatus.APPROVED : ApproveStatus.REQUESTED;
        var person = buildBasePerson(personDTO, status, false);

        var saved = this.save(person);
        person.setId(saved.getId());

        announceResearchAreasChanged(saved.getId(), personDTO.getResearchAreasId());

        if (status == ApproveStatus.APPROVED && index) {
            indexPerson(saved);
        }

        return person;
    }

    @Override
    @Transactional
    public Person importPersonWithBasicInfo(ImportPersonDTO personDTO, Boolean index) {
        var status = approvedByDefault ? ApproveStatus.APPROVED : ApproveStatus.REQUESTED;
        var person = buildBasePerson(personDTO, status, true);

        var saved = this.save(person);
        person.setId(saved.getId());

        setImportedIdentifiers(saved, personDTO.getAdditionalIdentifiers());

        if (status == ApproveStatus.APPROVED && index) {
            indexPerson(saved);
        }

        return person;
    }

    private void setImportedIdentifiers(Person person, Map<String, String> additionalIdentifiers) {
        if (Objects.isNull(additionalIdentifiers) || additionalIdentifiers.isEmpty()) {
            return;
        }

        additionalIdentifiers.forEach((code, value) -> {
            if (!StringUtil.valueExists(value)) {
                return;
            }

            var identifier = identifierService.getIdentifierByCode(code);

            if (Objects.isNull(identifier)) {
                log.warn("No identifier is configured for code '{}', so the harvested value for " +
                    "person ({}) was skipped.", code, person.getId());
                return;
            }

            if (personIdentifierRepository.existsByValue(value, person.getId())) {
                log.warn("Identifier '{}' with value '{}' is already taken, so it was not " +
                    "attached to person ({}).", code, value, person.getId());
                return;
            }

            var personIdentifier = new PersonIdentifier();
            personIdentifier.setPerson(person);
            personIdentifier.setIdentifier(identifier);
            personIdentifier.setValue(value);

            personIdentifierRepository.save(personIdentifier);
        });
    }

    /**
     * Replaces the person's research areas, mirroring how every other entity that owns research
     * areas handles them. A null list leaves what is stored alone, an empty one clears it.
     */
    private void setResearchAreas(Person person, List<Integer> researchAreaIds) {
        if (Objects.isNull(researchAreaIds)) {
            return;
        }

        if (Objects.isNull(person.getResearchAreas())) {
            person.setResearchAreas(new HashSet<>());
        }

        person.getResearchAreas().clear();
        person.getResearchAreas()
            .addAll(researchAreaService.getResearchAreasByIds(researchAreaIds));
    }

    /**
     * Announced rather than applied directly: the assessment research area belongs to the
     * assessment module, which this one does not depend on. The listener there decides whether the
     * person has an assessment research area to mirror into at all.
     */
    private void announceResearchAreasChanged(Integer personId, List<Integer> researchAreaIds) {
        if (Objects.isNull(researchAreaIds)) {
            return;
        }

        applicationEventPublisher.publishEvent(
            new PersonResearchAreasChangedEvent(personId, List.copyOf(researchAreaIds)));
    }

    private LanguageKnowledge toLanguageKnowledge(LanguageKnowledgeDTO dto, Person person) {
        var language = languageService.findLanguageById(dto.getLanguageId());

        var languageKnowledge = new LanguageKnowledge();
        languageKnowledge.setLanguage(language);
        languageKnowledge.setMotherTongue(dto.getMotherTongue());
        languageKnowledge.setReading(dto.getRead());
        languageKnowledge.setWriting(dto.getWrite());
        languageKnowledge.setSpeaking(dto.getSpeak());
        languageKnowledge.setListening(dto.getUnderstandSpoken());
        languageKnowledge.setAcademicReview(dto.getPeerReview());
        // Expertises are listed by name, so the language names stand in for one
        language.getName().stream()
            .map(MultiLingualContent::new)
            .forEach(languageKnowledge.getName()::add);
        languageKnowledge.setPerson(person);

        return languageKnowledge;
    }

    private Country countryByCode(String code) {
        if (Objects.isNull(code)) {
            return null;
        }

        var country = countryService.findCountryByCode(code);

        if (country.isEmpty()) {
            log.warn("Unknown country code '{}', leaving the address without a country.", code);
        }

        return country.orElse(null);
    }

    private Person buildBasePerson(BasicPersonDTO personDTO, ApproveStatus status,
                                   boolean isImport) {
        var personNameDTO = personDTO.getPersonName();
        var personName = new PersonName(
            personNameDTO.getFirstname(),
            personNameDTO.getOtherName(),
            personNameDTO.getLastname(),
            FlexibleDateConverter.fromDTONullable(personDTO.getBirthDate()),
            null, PersonNameType.FULL_NAME
        );

        var contact = new Contact(personDTO.getContactEmail(), personDTO.getPhoneNumber(),
            personDTO.getFaxNumber(), personDTO.getMobilePhoneNumber());

        PostalAddress address;
        var privateAddress = new PostalAddress();
        var privateContact = new Contact();
        var uris = new HashSet<String>();
        if (isImport) {
            var importDTO = (ImportPersonDTO) personDTO;
            address = new PostalAddress(
                null,
                multilingualContentService.getMultilingualContent(importDTO.getAddressLine()),
                multilingualContentService.getMultilingualContent(importDTO.getAddressCity()),
                multilingualContentService.getMultilingualContent(importDTO.getAddressState()),
                importDTO.getPostalNumber()
            );
            address.setCountry(countryByCode(importDTO.getCountryCode()));
            privateAddress = new PostalAddress(
                null,
                multilingualContentService.getMultilingualContent(
                    importDTO.getPrivateAddressLine()),
                multilingualContentService.getMultilingualContent(
                    importDTO.getPrivateAddressCity()),
                multilingualContentService.getMultilingualContent(
                    importDTO.getPrivateAddressState()),
                importDTO.getPrivatePostalNumber()
            );
            privateAddress.setCountry(countryByCode(importDTO.getPrivateCountryCode()));
            privateContact = new Contact(importDTO.getPrivateContactEmail(),
                importDTO.getPrivatePhoneNumber(), importDTO.getPrivateFaxNumber(),
                importDTO.getPrivateMobilePhoneNumber());
            IdentifierUtil.setUris(uris, importDTO.getUris());
        } else {
            address =
                new PostalAddress(null, new HashSet<>(), new HashSet<>(), new HashSet<>(), null);
        }

        var personalInfo = new PersonalInfo(
            FlexibleDateConverter.fromDTONullable(personDTO.getBirthDate()),
            isImport ? ((ImportPersonDTO) personDTO).getPlaceOfBirth() : null,
            personDTO.getSex(),
            address, privateAddress,
            contact, privateContact,
            uris,
            multilingualContentService.getMultilingualContent(personDTO.getDisplayTitle())
        );

        var person = new Person();
        person.setName(personName);
        person.setPersonalInfo(personalInfo);

        if (Objects.nonNull(personDTO.getOldId())) {
            person.getOldIds().add(personDTO.getOldId());
        }

        person.setApproveStatus(status);

        if (isImport) {
            var importDTO = (ImportPersonDTO) personDTO;
            person.setBiography(
                multilingualContentService.getMultilingualContent(importDTO.getBiography()));
            person.setKeyword(
                multilingualContentService.getMultilingualContent(importDTO.getKeywords()));
            person.setImportSource(importDTO.getImportSource());

            if (Objects.nonNull(importDTO.getLanguageKnowledges())) {
                importDTO.getLanguageKnowledges().forEach(languageKnowledge ->
                    person.getExpertisesAndSkills()
                        .add(toLanguageKnowledge(languageKnowledge, person)));
            }

            if (Objects.nonNull(importDTO.getOtherNames())) {
                importDTO.getOtherNames().forEach(otherName ->
                    person.getOtherNames().add(new PersonName(otherName.getFirstname(),
                        otherName.getOtherName(), otherName.getLastname(),
                        FlexibleDateConverter.fromDTONullable(otherName.getDateFrom()),
                        FlexibleDateConverter.fromDTONullable(otherName.getDateTo()),
                        otherName.getPersonNameType())));
            }
        }

        setAllPersonIdentifiers(person, personDTO);
        setResearchAreas(person, personDTO.getResearchAreasId());

        if (Objects.nonNull(personDTO.getOrganisationUnitId())) {
            var institution =
                organisationUnitService.findOrganisationUnitById(personDTO.getOrganisationUnitId());
            var employment = new Employment(
                null, null, status, new HashSet<>(),
                InvolvementType.EMPLOYED_AT, new HashSet<>(), null,
                institution, false, new HashSet<>(),
                new HashSet<>(), new HashSet<>(), new HashSet<>(), new HashSet<>(), null,
                personDTO.getEmploymentPosition(), new HashSet<>(), null
            );
            person.addInvolvement(employment);
        }

        return person;
    }

    @Override
    @Transactional
    public void setPersonBiography(List<MultilingualContentDTO> biographyDTO, Integer personId) {
        var personToUpdate = findOne(personId);
        var sdgTextBefore = SdgTextBuilders.forPerson(personToUpdate);

        var oldPerson = MigrationContext.isActive()
            ? null : PersonConverter.toSnapshotDTO(personToUpdate);

        personToUpdate.getBiography().clear();
        biographyDTO.stream().map(biography -> {
            // A translation whose language tag is gone is dropped, the rest are kept.
            var languageTag = RestorationSupport.resolveOptional(biography.getLanguageTagId(),
                languageTagService, languageTagService::findOne, "biography.languageTagId",
                "restoreLanguageTagMissingMessage");

            return Objects.isNull(languageTag) ? null
                : new MultiLingualContent(languageTag, biography.getContent(),
                biography.getPriority());
        }).filter(Objects::nonNull).forEach(biography -> {
            personToUpdate.getBiography().add(biography);
            this.save(personToUpdate);
        });

        if (!MigrationContext.isActive()) {
            var newPerson = PersonConverter.toSnapshotDTO(personToUpdate);

            applicationEventPublisher.publishEvent(
                new RevisionCreateEvent(
                    EntityType.PERSON.name(),
                    personId,
                    oldPerson,
                    newPerson,
                    RevisionType.UPDATE
                )
            );
        }

        personIndexRepository.findByDatabaseId(personId).ifPresent(index -> {
            indexPersonBiography(index, personToUpdate);
            personIndexRepository.save(index);
        });

        SdgTextChanges.onSave(applicationEventPublisher, SdgClassificationTarget.PERSON,
            personToUpdate, sdgTextBefore, SdgTextBuilders.forPerson(personToUpdate));
    }

    @Override
    @Transactional
    public void setPersonSdgs(List<SdgGoalScoreDTO> sdgs, Integer personId) {
        var personToUpdate = findOne(personId);
        personToUpdate.setSdgs(
            SdgGoalScoreUtil.applyUserSelection(personToUpdate.getSdgs(), sdgs));
        save(personToUpdate);

        personIndexRepository.findByDatabaseId(personId).ifPresent(index -> {
            index.setSdgs(SdgGoalScoreUtil.goalNames(personToUpdate.getSdgs()));
            personIndexRepository.save(index);
        });
    }

    @Override
    @Transactional
    public void setPersonKeyword(List<MultilingualContentDTO> keywordDTO, Integer personId) {
        var personToUpdate = findOne(personId);
        var sdgTextBefore = SdgTextBuilders.forPerson(personToUpdate);

        var oldPerson = MigrationContext.isActive()
            ? null : PersonConverter.toSnapshotDTO(personToUpdate);

        personToUpdate.getKeyword().clear();
        keywordDTO.stream().map(keyword -> {
            // A translation whose language tag is gone is dropped, the rest are kept.
            var languageTag = RestorationSupport.resolveOptional(keyword.getLanguageTagId(),
                languageTagService, languageTagService::findOne, "keyword.languageTagId",
                "restoreLanguageTagMissingMessage");

            return Objects.isNull(languageTag) ? null
                : new MultiLingualContent(languageTag, keyword.getContent(),
                keyword.getPriority());
        }).filter(Objects::nonNull).forEach(keyword -> {
            personToUpdate.getKeyword().add(keyword);
            this.save(personToUpdate);
        });

        if (!MigrationContext.isActive()) {
            var newPerson = PersonConverter.toSnapshotDTO(personToUpdate);

            applicationEventPublisher.publishEvent(
                new RevisionCreateEvent(
                    EntityType.PERSON.name(),
                    personId,
                    oldPerson,
                    newPerson,
                    RevisionType.UPDATE
                )
            );
        }

        personIndexRepository.findByDatabaseId(personId).ifPresent(index -> {
            setPersonIndexKeywords(index, personToUpdate);
            personIndexRepository.save(index);
        });

        SdgTextChanges.onSave(applicationEventPublisher, SdgClassificationTarget.PERSON,
            personToUpdate, sdgTextBefore, SdgTextBuilders.forPerson(personToUpdate));
    }

    @Override
    @Transactional
    public void updatePersonMainName(Integer personId, PersonNameDTO personNameDTO) {
        var personToUpdate = findOne(personId);

        var oldPerson = MigrationContext.isActive()
            ? null : PersonConverter.toSnapshotDTO(personToUpdate);

        personToUpdate.getName().setFirstname(personNameDTO.getFirstname());
        personToUpdate.getName().setOtherName(personNameDTO.getOtherName());
        personToUpdate.getName().setLastname(personNameDTO.getLastname());
        personToUpdate.getName()
            .setDateFrom(FlexibleDateConverter.fromDTONullable(personNameDTO.getDateFrom()));
        personToUpdate.getName()
            .setDateTo(FlexibleDateConverter.fromDTONullable(personNameDTO.getDateTo()));
        personToUpdate.getName().setNameType(
            Objects.requireNonNullElse(personNameDTO.getPersonNameType(),
                PersonNameType.PRESENTED_NAME));

        updateUserName(personToUpdate);

        save(personToUpdate);

        if (!MigrationContext.isActive()) {
            var newPerson = PersonConverter.toSnapshotDTO(personToUpdate);

            applicationEventPublisher.publishEvent(
                new RevisionCreateEvent(
                    EntityType.PERSON.name(),
                    personId,
                    oldPerson,
                    newPerson,
                    RevisionType.UPDATE
                )
            );
        }

        if (personToUpdate.getApproveStatus().equals(ApproveStatus.APPROVED)) {
            indexPerson(personToUpdate);
        }
    }

    @Override
    @Transactional
    public void setPersonMainName(Integer personNameId, Integer personId) {
        var personToUpdate = findOne(personId);

        var oldPerson = MigrationContext.isActive()
            ? null : PersonConverter.toSnapshotDTO(personToUpdate);

        var chosenName = personNameService.findOne(personNameId);

        personToUpdate.getOtherNames().add(personToUpdate.getName());
        personToUpdate.setName(chosenName);
        personToUpdate.getOtherNames().remove(chosenName);

        updateUserName(personToUpdate);

        this.save(personToUpdate);

        if (!MigrationContext.isActive()) {
            var newPerson = PersonConverter.toSnapshotDTO(personToUpdate);

            applicationEventPublisher.publishEvent(
                new RevisionCreateEvent(
                    EntityType.PERSON.name(),
                    personId,
                    oldPerson,
                    newPerson,
                    RevisionType.UPDATE
                )
            );
        }

        if (personToUpdate.getApproveStatus().equals(ApproveStatus.APPROVED)) {
            indexPerson(personToUpdate);
        }
    }

    @Override
    @Transactional
    public void setPersonOtherNames(List<PersonNameDTO> personNameDTO, Integer personId) {
        var personToUpdate = findOne(personId);

        // Needed regardless of migration: the new names are diffed against it below.
        var oldPerson = PersonConverter.toSnapshotDTO(personToUpdate);

        var currentNames = oldPerson.getPersonOtherNames().stream()
            .map(PersonServiceImpl::normalizePersonName)
            .sorted(PERSON_NAME_COMPARATOR)
            .toList();

        var requestedNames = personNameDTO.stream()
            .map(PersonServiceImpl::normalizePersonName)
            .sorted(PERSON_NAME_COMPARATOR)
            .toList();

        if (currentNames.equals(requestedNames)) {
            return;
        }

        var personNameIds = personToUpdate.getOtherNames().stream()
            .map(PersonName::getId)
            .filter(Objects::nonNull)
            .toList();

        personToUpdate.getOtherNames().clear();
        personNameService.deletePersonNamesWithIds(personNameIds);

        personNameDTO.stream()
            .map(dto -> new PersonName(
                dto.getFirstname(),
                dto.getOtherName(),
                dto.getLastname(),
                FlexibleDateConverter.fromDTONullable(dto.getDateFrom()),
                FlexibleDateConverter.fromDTONullable(dto.getDateTo()),
                dto.getPersonNameType()))
            .forEach(personToUpdate.getOtherNames()::add);

        this.save(personToUpdate);

        if (!MigrationContext.isActive()) {
            var newPerson = PersonConverter.toSnapshotDTO(personToUpdate);

            applicationEventPublisher.publishEvent(
                new RevisionCreateEvent(
                    EntityType.PERSON.name(),
                    personId,
                    oldPerson,
                    newPerson,
                    RevisionType.UPDATE
                )
            );
        }

        if (personToUpdate.getApproveStatus().equals(ApproveStatus.APPROVED)) {
            indexPerson(personToUpdate);
        }
    }

    @Override
    @Transactional
    public void addPersonOtherName(PersonNameDTO personNameDTO, Integer personId) {
        personRepository.findApprovedByIdWithOtherNames(personId).ifPresent(personToUpdate -> {
            var oldPerson = MigrationContext.isActive()
                ? null : PersonConverter.toSnapshotDTO(personToUpdate);

            personToUpdate.getOtherNames().add(
                new PersonName(personNameDTO.getFirstname(), personNameDTO.getOtherName(),
                    personNameDTO.getLastname(),
                    FlexibleDateConverter.fromDTONullable(personNameDTO.getDateFrom()),
                    FlexibleDateConverter.fromDTONullable(personNameDTO.getDateTo()),
                    personNameDTO.getPersonNameType()));
            personRepository.save(personToUpdate);

            if (!MigrationContext.isActive()) {
                var newPerson = PersonConverter.toSnapshotDTO(personToUpdate);

                applicationEventPublisher.publishEvent(
                    new RevisionCreateEvent(
                        EntityType.PERSON.name(),
                        personId,
                        oldPerson,
                        newPerson,
                        RevisionType.UPDATE
                    )
                );
            }

            var savedPerson = save(personToUpdate);

            personIndexRepository.findByDatabaseId(personId).ifPresent(personIndex -> {
                personIndex.setName(savedPerson.getName().toText());

                savedPerson.getOtherNames().forEach(
                    (otherName) ->
                        personIndex.setName(personIndex.getName() + "; " + otherName.toText()));

                personIndex.setNameSortable(personIndex.getName());

                personIndexRepository.save(personIndex);
            });
        });
    }

    @Override
    @Transactional
    public void updatePersonalInfo(Integer personId, PersonalInfoDTO personalInfo) {
        var personToUpdate = findOne(personId);

        personalInfo.setId(personId);

        if (!MigrationContext.isActive()) {
            var oldPerson = PersonConverter.toSnapshotDTO(personToUpdate);
            var newPerson = new PersonSnapshotDTO(oldPerson);
            newPerson.setPersonalInfo(personalInfo);

            applicationEventPublisher.publishEvent(
                new RevisionCreateEvent(
                    EntityType.PERSON.name(),
                    personId,
                    oldPerson,
                    newPerson,
                    RevisionType.UPDATE
                )
            );
        }

        setAllPersonIdentifiers(personToUpdate, personalInfo);
        setResearchAreas(personToUpdate, personalInfo.getResearchAreasId());

        var personalInfoToUpdate = personToUpdate.getPersonalInfo();
        personalInfoToUpdate.setPlaceOfBrith(personalInfo.getPlaceOfBirth());
        personalInfoToUpdate.setBirthDate(
            FlexibleDateConverter.fromDTONullable(personalInfo.getBirthDate()));
        personalInfoToUpdate.setSex(personalInfo.getSex());
        IdentifierUtil.setUris(personalInfoToUpdate.getUris(), personalInfo.getUris());
        personalInfoToUpdate.setDisplayTitle(
            multilingualContentService.getMultilingualContent(personalInfo.getDisplayTitle()));

        if (Objects.isNull(personToUpdate.getPersonalInfo().getProfessionalPostalAddress())) {
            personToUpdate.getPersonalInfo().setProfessionalPostalAddress(new PostalAddress());
        }
        updatePostalAddress(personToUpdate,
            personToUpdate.getPersonalInfo().getProfessionalPostalAddress(),
            personalInfo.getPostalAddress());

        if (Objects.isNull(personToUpdate.getPersonalInfo().getPrivatePostalAddress())) {
            personToUpdate.getPersonalInfo().setPrivatePostalAddress(new PostalAddress());
        }
        updatePostalAddress(personToUpdate,
            personToUpdate.getPersonalInfo().getPrivatePostalAddress(),
            personalInfo.getPrivatePostalAddress());

        if (Objects.isNull(personalInfoToUpdate.getProfessionalContact())) {
            personalInfoToUpdate.setProfessionalContact(new Contact());
        }
        updateContact(personalInfoToUpdate.getProfessionalContact(), personalInfo.getContact(),
            defaultRegionCode);

        if (Objects.isNull(personalInfoToUpdate.getPrivateContact())) {
            personalInfoToUpdate.setPrivateContact(new Contact());
        }
        updateContact(personalInfoToUpdate.getPrivateContact(), personalInfo.getPrivateContact(),
            defaultRegionCode);

        save(personToUpdate);

        announceResearchAreasChanged(personId, personalInfo.getResearchAreasId());

        if (personToUpdate.getApproveStatus().equals(ApproveStatus.APPROVED)) {
            indexPerson(personToUpdate);
        }
    }

    private void updateContact(Contact target, ContactDTO source, String defaultRegionCode) {
        if (Objects.isNull(source)) {
            target.setContactEmail(null);
            target.setPhoneNumber(null);
            target.setFaxNumber(null);
            target.setMobilePhoneNumber(null);
            return;
        }

        target.setContactEmail(source.getContactEmail());

        target.setPhoneNumber(
            formatPhoneNumber(source.getPhoneNumber(), defaultRegionCode)
        );

        target.setFaxNumber(
            formatPhoneNumber(source.getFaxNumber(), defaultRegionCode)
        );

        target.setMobilePhoneNumber(
            formatPhoneNumber(source.getMobilePhoneNumber(), defaultRegionCode)
        );
    }

    private void updatePostalAddress(Person person, PostalAddress target, PostalAddressDTO source) {
        if (Objects.isNull(source)) {
            target.setCountry(null);
            target.getStreetAndNumber().clear();
            target.getCity().clear();
            target.getState().clear();
            target.setPostalNumber(null);
            return;
        }

        target.setCountry(RestorationSupport.resolveOptional(source.getCountryId(),
            countryService, countryService::findOne,
            "personalInfo.postalAddress.countryId",
            "restoreCountryMissingMessage"));

        target.getStreetAndNumber().clear();
        setPersonStreetAndNumberInfo(person, target, source);

        target.getCity().clear();
        setPersonCityInfo(person, target, source);

        target.getState().clear();
        setPersonStateInfo(person, target, source);

        target.setPostalNumber(source.getPostalNumber());
    }

    @Nullable
    private String formatPhoneNumber(String rawNumber, String defaultRegionCode) {
        if (Objects.isNull(rawNumber)) {
            return null;
        }

        var phoneUtil = PhoneNumberUtil.getInstance();

        try {
            if (rawNumber.startsWith("+")) {
                return phoneUtil.format(
                    phoneUtil.parse(rawNumber, null),
                    PhoneNumberUtil.PhoneNumberFormat.INTERNATIONAL
                );
            } else {
                return phoneUtil.format(
                    phoneUtil.parse(rawNumber, defaultRegionCode),
                    PhoneNumberUtil.PhoneNumberFormat.INTERNATIONAL
                );
            }
        } catch (NumberParseException ignored) {
            return rawNumber;
        }
    }

    @Override
    @Transactional
    public void approvePerson(Integer personId, Boolean approve) {
        var personToBeApproved = findOne(personId);

        var approveStatus = approve ? ApproveStatus.APPROVED : ApproveStatus.DECLINED;
        var statusChanged =
            personToBeApproved.getApproveStatus().equals(ApproveStatus.REQUESTED);
        if (statusChanged) {
            personToBeApproved.setApproveStatus(approveStatus);
        }

        var approvedPerson = this.save(personToBeApproved);

        if (approve) {
            indexPerson(approvedPerson);
        }

        if (statusChanged) {
            applicationEventPublisher.publishEvent(new PublicVisibilityChangedEvent(
                EntityType.PERSON.name(), personId,
                PublicVisibility.isPubliclyVisible(approvedPerson.getApproveStatus(),
                    approvedPerson.getPublicationCandidate())));
        }
    }

    @Override
    @Transactional
    public void deletePerson(Integer personId) {
        if (personRepository.hasContribution(personId) ||
            personRepository.isBoundToUser(personId)) {
            throw new PersonReferenceConstraintViolationException(
                "This person is already in use.");
        }

        var person = findOne(personId);
        person.getInvolvements().forEach(involvement -> {
            involvement.setDeleted(true);
            involvementRepository.save(involvement);
        });

        person.getExpertisesAndSkills().forEach(expertiseOrSkill -> {
            expertiseOrSkill.setDeleted(true);
            expertiseOrSkillRepository.save(expertiseOrSkill);
        });

        person.getPrizes().forEach(prize -> {
            prize.setDeleted(true);
            prizeRepository.save(prize);
            prizeIndexRepository.findPrizeIndexByDatabaseId(prize.getId())
                .ifPresent(prizeIndexRepository::delete);
        });

        delete(personId);
        var index = personIndexRepository.findByDatabaseId(personId);
        index.ifPresent(personIndexRepository::delete);
    }

    @Override
    @Transactional
    public void forceDeletePerson(Integer personId) {
        if (personRepository.isBoundToUser(personId)) {
            throw new PersonReferenceConstraintViolationException(
                "This person is already in use.");
        }

        markRecordsOfPersonChanged(personId);

        personContributionRepository.deletePersonEventContributions(personId);
        personContributionRepository.deletePersonPublicationsSeriesContributions(personId);

        deletePersonPublications(personId, true);

        delete(personId);

        var index = personIndexRepository.findByDatabaseId(personId);
        index.ifPresent(personIndexRepository::delete);

        deleteOrUnbindPersonRelatedIndexes(personId);
    }

    @Override
    @Transactional
    public void switchToUnmanagedEntity(Integer personId) {
        if (personRepository.isBoundToUser(personId)) {
            throw new PersonReferenceConstraintViolationException(
                "This person is already in use.");
        }

        markRecordsOfPersonChanged(personId);

        personContributionRepository.deleteInstitutionsForForPersonContributions(personId);
        personContributionRepository
            .makePersonEventContributionsPointToExternalContributor(personId);
        personContributionRepository
            .makePersonPublicationsSeriesContributionsPointToExternalContributor(personId);

        deletePersonPublications(personId, true);

        delete(personId);

        var index = personIndexRepository.findByDatabaseId(personId);
        index.ifPresent(personIndexRepository::delete);
    }

    @Override
    @Transactional
    public void removePersonProfileImage(Integer personId) {
        var person = findOne(personId);

        if (Objects.nonNull(person.getProfilePhoto()) &&
            Objects.nonNull(person.getProfilePhoto().getImageServerName())) {
            fileService.delete(person.getProfilePhoto().getImageServerName());
            person.getProfilePhoto().setImageServerName(null);
            person.getProfilePhoto().setTopOffset(null);
            person.getProfilePhoto().setLeftOffset(null);
            person.getProfilePhoto().setHeight(null);
            person.getProfilePhoto().setWidth(null);
        }

        save(person);
    }

    @Override
    @Transactional
    public String setPersonProfileImage(Integer personId, ProfilePhotoOrLogoDTO profilePhotoDTO)
        throws IOException {
        if (ImageUtil.isMIMETypeInvalid(profilePhotoDTO.getFile(), false)) {
            throw new IllegalArgumentException("mimeTypeValidationFailed");
        }

        var person = findOne(personId);

        if (Objects.nonNull(person.getProfilePhoto()) &&
            Objects.nonNull(person.getProfilePhoto().getImageServerName()) &&
            !profilePhotoDTO.getFile().isEmpty()) {
            fileService.delete(person.getProfilePhoto().getImageServerName());
        } else if (Objects.isNull(person.getProfilePhoto())) {
            person.setProfilePhoto(new ProfilePhotoOrLogo());
        }

        person.getProfilePhoto().setTopOffset(profilePhotoDTO.getTop());
        person.getProfilePhoto().setLeftOffset(profilePhotoDTO.getLeft());
        person.getProfilePhoto().setHeight(profilePhotoDTO.getHeight());
        person.getProfilePhoto().setWidth(profilePhotoDTO.getWidth());

        var serverFilename = person.getProfilePhoto().getImageServerName();
        if (!profilePhotoDTO.getFile().isEmpty()) {
            serverFilename =
                fileService.store(profilePhotoDTO.getFile(), UUID.randomUUID().toString());
            person.getProfilePhoto().setImageServerName(serverFilename);
        }

        save(person);
        return serverFilename;
    }

    public void deletePersonPublications(Integer personId, boolean switchToUnmanaged) {
        var firstPage = fetchDocumentContributions(personId, 0);

        for (int pageNumber = firstPage.getTotalPages() - 1; pageNumber >= 0; pageNumber--) {
            var chunk = pageNumber == 0 ? firstPage :
                fetchDocumentContributions(personId, pageNumber);

            chunk.forEach((contribution) -> {
                var index =
                    documentPublicationIndexRepository.findDocumentPublicationIndexByDatabaseId(
                        contribution.getDocument().getId());
                if (index.isEmpty()) {
                    contribution.getDocument()
                        .setDeleted(true); // is this sound, this should never happen?
                    return;
                }

                if (switchToUnmanaged) {
                    contribution.setPerson(null);
                    if (Objects.nonNull(contribution.getAffiliationStatement())) {
                        if (Objects.nonNull(contribution.getAffiliationStatement().getContact())) {
                            contribution.getAffiliationStatement().getContact()
                                .setPhoneNumber(null);
                            contribution.getAffiliationStatement().getContact()
                                .setContactEmail(null);
                        }

                        if (Objects.nonNull(
                            contribution.getAffiliationStatement().getPostalAddress())) {
                            contribution.getAffiliationStatement().getPostalAddress()
                                .setCountry(null);
                            if (Objects.nonNull(
                                contribution.getAffiliationStatement().getPostalAddress()
                                    .getCity())) {
                                contribution.getAffiliationStatement().getPostalAddress().getCity()
                                    .clear();
                            }

                            if (Objects.nonNull(
                                contribution.getAffiliationStatement().getPostalAddress()
                                    .getStreetAndNumber())) {
                                contribution.getAffiliationStatement().getPostalAddress()
                                    .getStreetAndNumber().clear();
                            }
                        }
                    }

                    BiConsumer<List<Integer>, Integer> replaceIdWithUnmanaged =
                        (list, idToReplace) ->
                            list.replaceAll(id -> id.equals(idToReplace) ? -1 : id);

                    List<Supplier<List<Integer>>> idLists = List.of(
                        index.get()::getAuthorIds,
                        index.get()::getEditorIds,
                        index.get()::getReviewerIds,
                        index.get()::getBoardMemberIds,
                        index.get()::getAdvisorIds
                    );

                    idLists.forEach(
                        idList -> replaceIdWithUnmanaged.accept(idList.get(), personId));

                    contribution.getInstitutions().clear();
                    documentPublicationIndexRepository.save(index.get());
                    return;
                }

                if (index.get().getType().equals(DocumentPublicationType.MONOGRAPH.name()) ||
                    index.get().getType().equals(DocumentPublicationType.PROCEEDINGS.name())) {
                    contribution.setDeleted(true);
                    contribution.getInstitutions().forEach(institution -> {
                        index.get().getOrganisationUnitIds().remove(institution.getId());
                    });
                    contribution.getInstitutions().clear();

                    documentPublicationIndexRepository.save(index.get());
                } else {
                    contribution.getDocument().setDeleted(true);
                }
            });
        }
    }

    private Page<PersonDocumentContribution> fetchDocumentContributions(Integer personId,
                                                                        int pageNumber) {
        return personContributionRepository.fetchAllPersonDocumentContributions(personId,
            PageRequest.of(pageNumber, 100, Sort.by(Sort.Direction.ASC, "id")));
    }

    private void markRecordsOfPersonChanged(Integer personId) {
        documentRepository.markContributionsOfPersonChanged(personId);
        personContributionRepository.markPublicationSeriesOfPersonChanged(personId);
        projectExportSource.markProjectsOfPersonChanged(personId);
    }

    public void deleteOrUnbindPersonRelatedIndexes(Integer personId) {
        documentPublicationIndexRepository.deleteByAuthorIdsAndType(personId,
            DocumentPublicationType.JOURNAL_PUBLICATION.name());
        documentPublicationIndexRepository.deleteByAuthorIdsAndType(personId,
            DocumentPublicationType.PROCEEDINGS_PUBLICATION.name());
        documentPublicationIndexRepository.deleteByAuthorIdsAndType(personId,
            DocumentPublicationType.MONOGRAPH_PUBLICATION.name());
        documentPublicationIndexRepository.deleteByAuthorIdsAndType(personId,
            DocumentPublicationType.INTANGIBLE_PRODUCT.name());
        documentPublicationIndexRepository.deleteByAuthorIdsAndType(personId,
            DocumentPublicationType.INTELLECTUAL_PROPERTY.name());
        documentPublicationIndexRepository.deleteByAuthorIdsAndType(personId,
            DocumentPublicationType.THESIS.name());

        indexBulkUpdateService.removeIdFromListAndRelatedArrayField("document_publication",
            "author_ids", "author_names", "author_names_sortable", personId);
    }

    @Nullable
    public Involvement getLatestResearcherInvolvement(Person person) {
        if (Objects.nonNull(person.getInvolvements())) {
            Optional<Involvement> latestInvolvement = person.getInvolvements().stream()
                .filter(involvement -> Objects.nonNull(involvement.getOrganisationUnit()))
                .filter(involvement ->
                    involvement.getInvolvementType().equals(InvolvementType.EMPLOYED_AT) ||
                        involvement.getInvolvementType().equals(InvolvementType.HIRED_BY) ||
                        involvement.getInvolvementType().equals(InvolvementType.MEMBER_OF))
                .max(Comparator.comparing((involvement) -> {
                    var start = FlexibleDate.toLocalDate(involvement.getDateFrom());
                    if (Objects.nonNull(start)) {
                        return start;
                    }

                    return LocalDate.now(); // Look at it as most recent involvement
                }));

            if (latestInvolvement.isPresent()) {
                return latestInvolvement.get();
            }
        }
        return null;
    }

    @Override
    @Transactional
    public InvolvementDTO getLatestResearcherInvolvement(Integer personId) {
        var person = findOne(personId);
        var latestInvolvement = getLatestResearcherInvolvement(person);
        return Objects.nonNull(latestInvolvement) ?
            InvolvementConverter.toDTO(latestInvolvement) :
            null;
    }

    @Override
    @Async("reindexExecutor")
    @Transactional(readOnly = true)
    public CompletableFuture<Void> reindexPersons(ReindexResumeState resumeState) {
        if (!resumeState.resume()) {
            personIndexRepository.deleteAll();
        }

        FunctionalUtil.performBulkOperation(
            this::findAll,
            Sort.by(Sort.Direction.ASC, "id"),
            (person) -> {
                if (resumeState.isIndexed(person.getId())) {
                    return;
                }

                var index = indexPerson(person);
                personEmploymentWorker.savePersonEmploymentHierarchyIds(person, index);
                applicationEventPublisher.publishEvent(
                    new ReindexExternalIndicatorsEvent(index)
                );
            }
        );

        return null;
    }

    @Transactional
    private void setPersonStreetAndNumberInfo(Person personToUpdate,
                                              PostalAddress postalAddress,
                                              PostalAddressDTO postalAddressDTO) {
        postalAddressDTO.getStreetAndNumber().stream().map(streetAndNumber -> {
            var languageTag =
                languageTagService.findOne(streetAndNumber.getLanguageTagId());
            return new MultiLingualContent(languageTag, streetAndNumber.getContent(),
                streetAndNumber.getPriority());
        }).forEach(streetAndNumberContent -> {
            postalAddress.getStreetAndNumber().add(streetAndNumberContent);
            this.save(personToUpdate);
        });
    }

    @Transactional
    private void setPersonCityInfo(Person personToUpdate, PostalAddress postalAddress,
                                   PostalAddressDTO postalAddressDTO) {
        postalAddressDTO.getCity().stream().map(city -> {
            var languageTag = languageTagService.findOne(city.getLanguageTagId());
            return new MultiLingualContent(languageTag, city.getContent(), city.getPriority());
        }).forEach(city -> {
            postalAddress.getCity().add(city);
            this.save(personToUpdate);
        });
    }

    @Transactional
    private void setPersonStateInfo(Person personToUpdate, PostalAddress postalAddress,
                                    PostalAddressDTO postalAddressDTO) {
        postalAddressDTO.getState().stream().map(state -> {
            var languageTag = languageTagService.findOne(state.getLanguageTagId());
            return new MultiLingualContent(languageTag, state.getContent(), state.getPriority());
        }).forEach(state -> {
            postalAddress.getState().add(state);
            this.save(personToUpdate);
        });
    }

    @Override
    @Transactional(readOnly = true)
    public PersonIndex indexPerson(Person savedPerson) {
        var personIndex = getPersonIndexForId(savedPerson.getId());

        setPersonIndexProperties(personIndex, savedPerson);

        setPersonIndexEmploymentDetails(personIndex, savedPerson);

        personIndexRepository.save(personIndex);

        return personIndex;
    }

    @Override
    @Transactional(readOnly = true)
    public void reindexPersonEmploymentDetails(Person savedPerson) {
        personIndexRepository.findByDatabaseId(savedPerson.getId())
            .ifPresent(personIndex -> {
                setPersonIndexEmploymentDetails(personIndex, savedPerson);
                personIndexRepository.save(personIndex);
            });
    }

    @Override
    @Transactional
    public Integer getPersonIdForUserId(Integer userId) {
        return personRepository.findPersonIdForUserId(userId).orElse(null);
    }

    @Override
    @Transactional
    public List<Integer> findInstitutionIdsForPerson(Integer personId) {
        return personRepository.findInstitutionIdsForPerson(personId);
    }

    @Override
    @Transactional
    public boolean isPersonBoundToAUser(Integer personId) {
        return personRepository.isBoundToUser(personId);
    }

    private PersonIndex getPersonIndexForId(Integer personDatabaseId) {
        return personIndexRepository.findByDatabaseId(personDatabaseId)
            .orElse(new PersonIndex());
    }

    private void setPersonIndexProperties(PersonIndex personIndex, Person savedPerson) {
        personIndex.setLastEdited(
            Objects.nonNull(savedPerson.getLastModification()) ?
                savedPerson.getLastModification() :
                new Date());
        personIndex.setName(savedPerson.getName().toText());

        savedPerson.getOtherNames().forEach(
            (otherName) ->
                personIndex.setName(personIndex.getName() + "; " + otherName.toText()));

        personIndex.setNameSortable(personIndex.getName());
        indexPersonBiography(personIndex, savedPerson);
        setPersonIndexKeywords(personIndex, savedPerson);
        personIndex.setSdgs(SdgGoalScoreUtil.goalNames(savedPerson.getSdgs()));

        personIndex.setBirthdate(
            FlexibleDate.toISOString(savedPerson.getPersonalInfo().getBirthDate()));
        personIndex.setBirthdateSortable(personIndex.getBirthdate());

        if (Objects.nonNull(savedPerson.getUser())) {
            personIndex.setUserId(savedPerson.getUser().getId());
        } else {
            personIndex.setUserId(null);
        }

        personIndex.setDatabaseId(savedPerson.getId());
        personIndex.setIsPubliclyVisible(
            PublicVisibility.isPubliclyVisible(savedPerson.getApproveStatus(),
                savedPerson.getPublicationCandidate()));

        personIndex.setOrcid(
            (Objects.nonNull(savedPerson.getOrcid()) && !savedPerson.getOrcid().isBlank()) ?
                savedPerson.getOrcid() : null);
        personIndex.setScopusAuthorId(
            (Objects.nonNull(savedPerson.getScopusAuthorId()) &&
                !savedPerson.getScopusAuthorId().isBlank()) ? savedPerson.getScopusAuthorId() :
                null);
        personIndex.setOpenAlexId(
            (Objects.nonNull(savedPerson.getOpenAlexId()) &&
                !savedPerson.getOpenAlexId().isBlank()) ? savedPerson.getOpenAlexId() : null);
        personIndex.setWebOfScienceResearcherId(
            (Objects.nonNull(savedPerson.getWebOfScienceResearcherId()) &&
                !savedPerson.getWebOfScienceResearcherId().isBlank()) ?
                savedPerson.getWebOfScienceResearcherId() :
                null);

        personIndex.setDisplayBirthdate(
            personFieldVisibilityRepository.getFieldVisibilityConfiguration(savedPerson.getId())
                .orElse(new PersonFieldVisibility()).getDateOfBirthVisible());
        personIndex.setDisplayBiography(
            personFieldVisibilityRepository.getFieldVisibilityConfiguration(savedPerson.getId())
                .orElse(new PersonFieldVisibility()).getBiographyVisible());
    }

    private void indexPersonBiography(PersonIndex personIndex, Person savedPerson) {
        var srContent = new StringBuilder();
        var otherContent = new StringBuilder();
        multilingualContentService.buildLanguageStringsFromHTMLMC(srContent, otherContent,
            savedPerson.getBiography(), false);
        StringUtil.removeTrailingDelimiters(srContent, otherContent);
        personIndex.setBiographySr(
            !srContent.isEmpty() ? srContent.toString() : otherContent.toString());
        personIndex.setBiographyOther(
            !otherContent.isEmpty() ? otherContent.toString() : srContent.toString());
    }

    @Override
    public void setPersonIndexEmploymentDetails(PersonIndex personIndex, Person savedPerson) {
        if (Objects.isNull(savedPerson)) {
            return;
        }

        personIndex.getEmploymentInstitutionsId().clear();
        personIndex.getEmploymentInstitutionsIdHierarchy().clear();
        personIndex.setEmploymentsSr("");
        personIndex.setEmploymentsOther("");
        personIndex.setEmploymentsSrSortable("");
        personIndex.setEmploymentsOtherSortable("");

        if (Objects.isNull(savedPerson.getInvolvements())) {
            return;
        }

        var currentEmployments = savedPerson.getInvolvements().stream()
            .filter(i -> (i.getInvolvementType().equals(InvolvementType.EMPLOYED_AT) ||
                i.getInvolvementType().equals(InvolvementType.HIRED_BY)) &&
                FlexibleDate.endsAfter(i.getDateTo(), LocalDate.now())).toList();

        var employmentOrCandidateInstitutions = savedPerson.getInvolvements().stream()
            .filter(i -> (i.getInvolvementType().equals(InvolvementType.EMPLOYED_AT) ||
                i.getInvolvementType().equals(InvolvementType.HIRED_BY) ||
                i.getInvolvementType().equals(InvolvementType.CANDIDATE)) &&
                FlexibleDate.endsAfter(i.getDateTo(), LocalDate.now()) &&
                Objects.nonNull(i.getOrganisationUnit()))
            .map(inv -> inv.getOrganisationUnit().getId()).toList();

        personIndex.setEmploymentInstitutionsId(
            currentEmployments.stream()
                .map(employment -> Objects.nonNull(employment.getOrganisationUnit()) ?
                    employment.getOrganisationUnit().getId() : -1)
                .collect(Collectors.toList()));

        personIndex.setEmploymentInstitutionsIdHierarchy(new ArrayList<>());
        employmentOrCandidateInstitutions.forEach(institutionId -> {
            personIndex.getEmploymentInstitutionsIdHierarchy().add(institutionId);
            personIndex.getEmploymentInstitutionsIdHierarchy()
                .addAll(organisationUnitService.getSuperOUsHierarchyRecursive(institutionId));
        });

        personIndex.setPastEmploymentInstitutionIds(savedPerson.getInvolvements().stream()
            .filter(i -> (i.getInvolvementType().equals(InvolvementType.EMPLOYED_AT) ||
                i.getInvolvementType().equals(InvolvementType.HIRED_BY)) &&
                FlexibleDate.endsBefore(i.getDateTo(), LocalDate.now()) &&
                Objects.nonNull(i.getOrganisationUnit()))
            .map(involvement -> involvement.getOrganisationUnit().getId())
            .filter(institutionId -> !personIndex.getEmploymentInstitutionsIdHierarchy()
                .contains(institutionId)).toList());

        var employmentsSr = new StringBuilder();
        var employmentsOther = new StringBuilder();
        for (var employment : currentEmployments) {
            var institutionNameSr = new StringBuilder();

            Set<MultiLingualContent> name;
            if (Objects.nonNull(employment.getOrganisationUnit())) {
                name = employment.getOrganisationUnit().getName();
            } else {
                name = employment.getDisplayOrganisationUnit();
            }

            name.stream()
                .filter(mc -> mc.getLanguage().getLanguageTag()
                    .startsWith(LanguageAbbreviations.SERBIAN))
                .forEach(mc -> institutionNameSr.append(mc.getContent()).append(" | "));
            var institutionNameOther = name.stream()
                .filter(mc -> !mc.getLanguage().getLanguageTag()
                    .startsWith(LanguageAbbreviations.SERBIAN))
                .sorted(Comparator.comparing(mc -> !LanguageAbbreviations.ENGLISH
                    .equals(mc.getLanguage().getLanguageTag())))
                .map(MultiLingualContent::getContent)
                .collect(Collectors.joining(", "));

            employmentsSr.append(
                institutionNameSr.isEmpty() ? institutionNameOther :
                    institutionNameSr);
            employmentsOther.append(
                institutionNameOther.isEmpty() ? institutionNameSr :
                    institutionNameOther);

            Set<MultiLingualContent> abbreviation = null;

            if (Objects.nonNull(employment.getOrganisationUnit())) {
                abbreviation = employment.getOrganisationUnit().getNameAbbreviation();
            }

            if (Objects.nonNull(abbreviation) && !abbreviation.isEmpty()) {

                StringBuilder abbrSr = new StringBuilder();
                StringBuilder abbrOther = new StringBuilder();

                abbreviation.forEach(mc -> {
                    var lang = mc.getLanguage().getLanguageTag();

                    if (lang.startsWith(LanguageAbbreviations.SERBIAN)) {
                        abbrSr.append(mc.getContent());
                    } else {
                        if (lang.equals(LanguageAbbreviations.ENGLISH)) {
                            abbrOther.insert(0, mc.getContent());
                        } else {
                            if (!abbrOther.isEmpty()) {
                                abbrOther.append(", ");
                            }
                            abbrOther.append(mc.getContent());
                        }
                    }
                });

                if (!institutionNameSr.isEmpty() && !abbrSr.isEmpty()) {
                    employmentsSr.append(abbrSr);
                } else if (!institutionNameOther.isEmpty() && !abbrOther.isEmpty()) {
                    employmentsSr.append(abbrOther);
                }
            }

            employmentsSr.append("; ");
        }

        StringUtil.removeTrailingDelimiters(employmentsSr, employmentsOther);
        personIndex.setEmploymentsSr(
            !employmentsSr.isEmpty() ? employmentsSr.toString() : employmentsOther.toString());
        personIndex.setEmploymentsSrSortable(
            !personIndex.getEmploymentsSr().isEmpty() ? personIndex.getEmploymentsSr() : null);
        personIndex.setEmploymentsOther(
            !employmentsOther.isEmpty() ? employmentsOther.toString() :
                employmentsSr.toString());
        personIndex.setEmploymentsOtherSortable(
            !personIndex.getEmploymentsOther().isEmpty() ? personIndex.getEmploymentsOther() :
                null);

        personIndex.setHasInvolvements(personRepository.hasInvolvement(savedPerson.getId()));
        personIndex.setHasContributions(personRepository.hasContribution(savedPerson.getId()));
        personIndex.setActivitiesCount(Objects.requireNonNullElse(
            involvementRepository.countActivitiesForPerson(savedPerson.getId()), 0));
    }

    private void setPersonIndexKeywords(PersonIndex personIndex, Person savedPerson) {
        var keywordsBuilder = new StringBuilder();
        savedPerson.getKeyword().forEach(multiLingualContent -> {
            keywordsBuilder.append(multiLingualContent.getContent()).append(", ");
        });
        personIndex.setKeywords(keywordsBuilder.toString());
    }

    @Override
    @Transactional
    public Page<PersonIndex> findAllIndex(Pageable pageable) {
        var page = PublicVisibility.isAnonymousRequest()
            ? searchService.runQuery(PublicVisibilityQueries.publiclyVisible(), pageable,
            PersonIndex.class, "person")
            : personIndexRepository.findAll(pageable);

        filterSensitiveInformation(page);

        return page;
    }

    @Override
    @Transactional
    public Long getResearcherCount() {
        if (PublicVisibility.isAnonymousRequest()) {
            return personIndexRepository.countByIsPubliclyVisibleTrue();
        }

        return personIndexRepository.count();
    }

    @Override
    @Transactional
    public Page<PersonIndex> findPeopleByNameAndEmployment(List<String> tokens, Pageable
                                                               pageable,
                                                           boolean strict, Integer institutionId,
                                                           boolean onlyHarvestable,
                                                           boolean withoutInvolvements,
                                                           boolean withoutContributions) {
        return findPeopleByNameAndEmployment(tokens, pageable, strict, institutionId,
            onlyHarvestable, withoutInvolvements, withoutContributions, VisibilityFilter.ALL);
    }

    @Override
    @Transactional
    public Page<PersonIndex> findPeopleByNameAndEmployment(List<String> tokens, Pageable
                                                               pageable,
                                                           boolean strict, Integer institutionId,
                                                           boolean onlyHarvestable,
                                                           boolean withoutInvolvements,
                                                           boolean withoutContributions,
                                                           VisibilityFilter visibilityFilter) {
        var page = searchService.runQuery(
            PublicVisibilityQueries.restrictForCurrentUser(
                buildNameAndEmploymentQuery(tokens, strict, institutionId, onlyHarvestable,
                    withoutInvolvements, withoutContributions), visibilityFilter),
            pageable,
            PersonIndex.class, "person");

        filterSensitiveInformation(page);

        return page;
    }

    @Override
    @Transactional
    public Page<PersonIndex> findPeopleForOrganisationUnit(Integer employmentInstitutionId,
                                                           List<String> tokens,
                                                           Pageable pageable, Boolean fetchAlumni) {
        var ouHierarchyIds =
            organisationUnitService.getOrganisationUnitIdsFromSubHierarchy(
                employmentInstitutionId);

        if (Objects.isNull(tokens)) {
            tokens = List.of("*");
        }

        var nameAndEmploymentQuery = buildNameAndEmploymentQuery(
            tokens, false, null,
            false, false, false
        );

        var institutionFilter = Query.of(q -> q
            .bool(b -> {
                if (fetchAlumni) {
                    b.must(m -> m
                        .terms(t -> t
                            .field("past_employment_institution_ids")
                            .terms(v -> v.value(
                                ouHierarchyIds.stream()
                                    .map(String::valueOf)
                                    .map(FieldValue::of)
                                    .toList()
                            ))
                        )
                    );
                    b.mustNot(m -> m
                        .terms(t -> t
                            .field("employment_institutions_id_hierarchy")
                            .terms(v -> v.value(
                                ouHierarchyIds.stream()
                                    .map(String::valueOf)
                                    .map(FieldValue::of)
                                    .toList()
                            ))
                        )
                    );
                } else {
                    b.must(m -> m
                        .terms(t -> t
                            .field("employment_institutions_id_hierarchy")
                            .terms(v -> v.value(
                                ouHierarchyIds.stream()
                                    .map(String::valueOf)
                                    .map(FieldValue::of)
                                    .toList()
                            ))
                        )
                    );
                }
                return b;
            })
        );

        var combinedQuery = BoolQuery.of(bq -> bq
            .must(nameAndEmploymentQuery)
            .must(institutionFilter)
        )._toQuery();

        var page = searchService.runQuery(
            PublicVisibilityQueries.restrictForAnonymous(combinedQuery), pageable,
            PersonIndex.class, "person");

        filterSensitiveInformation(page);

        return page;
    }

    @Override
    @Transactional
    public Page<PersonIndex> advancedSearch(List<String> tokens,
                                            Pageable pageable) {
        return advancedSearch(tokens, pageable, VisibilityFilter.ALL);
    }

    @Override
    @Transactional
    public Page<PersonIndex> advancedSearch(List<String> tokens, Pageable pageable,
                                            VisibilityFilter visibilityFilter) {
        var query = expressionTransformer.parseAdvancedQuery(tokens);
        var page = searchService.runQuery(
            PublicVisibilityQueries.restrictForCurrentUser(query, visibilityFilter),
            pageable, PersonIndex.class, "person");

        filterSensitiveInformation(page);

        return page;
    }

    @Override
    @Transactional
    @Nullable
    public PersonIndex findPersonByImportIdentifier(String identifier) {
        if (Objects.isNull(identifier) || identifier.isBlank()) {
            return null;
        }
        return personIndexRepository.findByScopusAuthorIdOrOpenAlexIdOrWebOfScienceIdOrOrcid(
                identifier)
            .orElse(null);
    }

    private Query buildNameAndEmploymentQuery(List<String> tokens, boolean strict,
                                              Integer institutionId, boolean onlyHarvestable,
                                              boolean withoutInvolvements,
                                              boolean withoutContributions) {
        return BoolQuery.of(q -> {
            var mustClauses = new ArrayList<Query>();

            for (String token : tokens) {
                var cleanedToken = token.replace("\\\"", "");

                var perTokenShould = new ArrayList<Query>();

                if (!strict) {
                    if (token.startsWith("\\\"") && token.endsWith("\\\"")) {
                        perTokenShould.add(MatchPhraseQuery.of(
                            mq -> mq.field("employments_sr").query(cleanedToken))._toQuery());
                        perTokenShould.add(MatchPhraseQuery.of(
                                mq -> mq.field("employments_other").query(cleanedToken))
                            ._toQuery());
                    } else {
                        if (token.contains("\\-") &&
                            orcidRegexPattern.matcher(token.replace("\\-", "-")).matches()) {
                            perTokenShould.add(
                                TermQuery.of(
                                        m -> m.field("orcid").value(token.replace("\\-", "-")))
                                    ._toQuery());
                        } else if (token.endsWith("\\*") || token.endsWith(".")) {
                            var wildcard = token.replace("\\*", "").replace(".", "");
                            perTokenShould.add(
                                WildcardQuery.of(
                                        m -> m.field("name").value(
                                                StringUtil.performSimpleLatinPreprocessing(wildcard) +
                                                    "*")
                                            .caseInsensitive(true))
                                    ._toQuery());
                        } else {
                            perTokenShould.add(WildcardQuery.of(
                                    m -> m.field("name").value(
                                            StringUtil.performSimpleLatinPreprocessing(token) + "*")
                                        .caseInsensitive(true))
                                ._toQuery());
                        }

                        perTokenShould.add(
                            DisMaxQuery.of(dmq -> dmq
                                .queries(List.of(
                                    MatchQuery.of(m -> m
                                        .field("employments_other")
                                        .query(token)
                                        .boost(1.0f)
                                    )._toQuery(),
                                    WildcardQuery.of(m -> m
                                        .field("employments_other")
                                        .value(StringUtil.performSimpleLatinPreprocessing(token,
                                            false) + "*")
                                        .boost(1.0f)
                                    )._toQuery()
                                ))
                                .tieBreaker(0.0)
                            )._toQuery()
                        );

                        perTokenShould.add(
                            DisMaxQuery.of(dmq -> dmq
                                .queries(List.of(
                                    MatchQuery.of(m -> m
                                        .field("employments_sr")
                                        .query(token)
                                        .boost(1.0f)
                                    )._toQuery(),
                                    WildcardQuery.of(m -> m
                                        .field("employments_sr")
                                        .value(StringUtil.performSimpleLatinPreprocessing(token,
                                            false) + "*")
                                        .boost(1.0f)
                                    )._toQuery()
                                ))
                                .tieBreaker(0.0)
                            )._toQuery()
                        );

                        perTokenShould.add(
                            MatchQuery.of(m -> m.field("keywords").query(token).boost(0.7f))
                                ._toQuery());
                    }
                }

                perTokenShould.add(MatchQuery.of(m -> m.field("name").query(token))._toQuery());
                mustClauses.add(BoolQuery.of(b -> b.should(perTokenShould))._toQuery());
            }

            if (Objects.nonNull(institutionId) && institutionId > 0) {
                mustClauses.add(TermQuery.of(
                        t -> t.field("employment_institutions_id_hierarchy").value(institutionId))
                    ._toQuery());
            }

            if (onlyHarvestable) {
                q.must(mbb -> mbb.bool(bq -> bq
                    .should(sh -> sh.exists(e -> e.field("scopus_author_id")))
                    .should(sh -> sh.exists(e -> e.field("open_alex_id")))
                ));
            }

            if (withoutInvolvements) {
                q.must(mbb ->
                    mbb.term(tq -> tq.field("has_involvements").value(false))
                );
            }

            if (withoutContributions) {
                q.must(mbb ->
                    mbb.term(tq -> tq.field("has_contributions").value(false))
                );
            }

            return q.must(mustClauses);
        })._toQuery();
    }

    private void setAllPersonIdentifiers(Person person, PersonIdentifierable personDTO) {
        IdentifierUtil.validateAndSetIdentifier(
            personDTO.getScholarId(),
            person.getId(),
            "^[a-zA-Z0-9_-]{12,}$",
            personRepository::existsByScholarId,
            person::setScholarId,
            "scholarIdFormatError",
            "scholarIdExistsError"
        );

        IdentifierUtil.validateAndSetIdentifier(
            personDTO.getAuthenticusId(),
            person.getId(),
            "^[A-Z]-[0-9A-Z]{3}-[0-9A-Z]{3}$",
            personRepository::existsByAuthenticusId,
            person::setAuthenticusId,
            "authenticusIdFormatError",
            "authenticusIdExistsError"
        );

        IdentifierUtil.validateAndSetIdentifier(
            personDTO.getLattesId(),
            person.getId(),
            "^\\d{16}$",
            personRepository::existsByLattesId,
            person::setLattesId,
            "lattesIdFormatError",
            "lattesIdExistsError"
        );

        IdentifierUtil.validateAndSetIdentifier(
            personDTO.getNationalScienceId(),
            person.getId(),
            crisContextInformationService.readConfigurationForSystem()
                .personNationalIdRegularExpression(),
            personRepository::existsByNationalScienceId,
            person::setNationalScienceId,
            "nationalScienceIdFormatError",
            "nationalScienceIdExistsError"
        );

        if (Objects.nonNull(personDTO.getOrcid()) &&
            personDTO.getOrcid().contains("https://orcid.org/")) {
            personDTO.setOrcid(personDTO.getOrcid().replace("https://orcid.org/", ""));
        }
        IdentifierUtil.validateAndSetIdentifier(
            personDTO.getOrcid(),
            person.getId(),
            "^\\d{4}-\\d{4}-\\d{4}-[\\dX]{4}$",
            personRepository::existsByOrcid,
            person::setOrcid,
            "orcidIdFormatError",
            "orcidIdExistsError"
        );

        IdentifierUtil.validateAndSetIdentifier(
            personDTO.getScopusAuthorId(),
            person.getId(),
            "^\\d+$",
            personRepository::existsByScopusAuthorId,
            person::setScopusAuthorId,
            "scopusAuthorIdFormatError",
            "scopusAuthorIdExistsError"
        );

        IdentifierUtil.validateAndSetIdentifier(
            personDTO.getOpenAlexId(),
            person.getId(),
            "^A\\d{4,10}$",
            personRepository::existsByOpenAlexId,
            person::setOpenAlexId,
            "openAlexIdFormatError",
            "openAlexIdExistsError"
        );

        IdentifierUtil.validateAndSetIdentifier(
            personDTO.getWebOfScienceResearcherId(),
            person.getId(),
            "^[A-Z]{1,3}-\\d{4}-\\d{4}$",
            personRepository::existsByWebOfScienceId,
            person::setWebOfScienceResearcherId,
            "webOfScienceIdFormatError",
            "webOfScienceIdExistsError"
        );
    }

    @Override
    @Transactional
    public boolean isIdentifierInUse(String identifier, Integer personId) {
        return personRepository.existsByOrcid(identifier, personId) ||
            personRepository.existsByScopusAuthorId(identifier, personId) ||
            personRepository.existsByOpenAlexId(identifier, personId) ||
            personRepository.existsByNationalScienceId(identifier, personId) ||
            personRepository.existsByScholarId(identifier, personId) ||
            personRepository.existsByAuthenticusId(identifier, personId) ||
            personRepository.existsByLattesId(identifier, personId) ||
            personIdentifierRepository.existsByValue(identifier, personId);
    }

    @Override
    @Transactional
    public List<Triple<String, List<MultilingualContentDTO>, String>> getSearchFields(
        Boolean onlyExportFields) {
        return searchFieldsLoader.getSearchFields("personSearchFieldConfiguration.json",
            onlyExportFields);
    }

    @Override
    @Transactional
    @Nullable
    public Person findPersonByAccountingId(String accountingId) {
        return personRepository.findApprovedPersonByAccountingId(accountingId).orElse(null);
    }

    @Override
    @Transactional
    public Page<Person> findPersonsByLRUHarvest(Pageable pageable) {
        return personRepository.findPersonsByLRUHarvest(pageable);
    }

    @Override
    @Transactional
    public Person findRaw(Integer personId) {
        return personRepository.findRaw(personId)
            .orElseThrow(() -> new NotFoundException("Person with given ID does not exist."));
    }

    @Override
    @Transactional
    public void addOldId(Integer id, Integer oldId) {
        var person = findOne(id);
        person.getOldIds().add(oldId);
        save(person);
    }

    @Override
    @Transactional
    public Optional<Person> findPersonByIdentifier(String identifier) {
        if (Objects.isNull(identifier) || identifier.isBlank()) {
            return Optional.empty();
        }

        var person = personRepository.findPersonForIdentifier(identifier);

        if (person.isPresent()) {
            return person;
        }

        return personIdentifierRepository.findPersonsByIdentifierValue(identifier).stream()
            .findFirst();
    }

    @Override
    @Transactional
    public List<Pair<String, Integer>> getTopCoauthorsForPerson(Integer personId) {
        if (Objects.isNull(personId)) {
            return List.of();
        }

        var response = new ArrayList<Pair<String, Integer>>();

        findTopCoauthors(personId).forEach(
            coauthorId -> personIndexRepository.findByDatabaseId(coauthorId)
                .ifPresent(coauthor -> response.add(new Pair<>(coauthor.getName(), coauthorId))));

        return response;
    }

    @Override
    public String getPersonProfileImageServerFilename(Integer personId) {
        return personRepository.findProfileImageByPersonId(personId).orElse(null);
    }

    @Override
    public boolean personHasContributions(Integer personId) {
        return documentPublicationIndexRepository.countDocumentsWithAuthorInAnyRole(personId) > 0;
    }

    @Override
    public void savePersonEmploymentHierarchyIds(Person person, PersonIndex index) {
        if (Objects.isNull(index)) {
            var indexOpt = personIndexRepository.findByDatabaseId(person.getId());

            if (indexOpt.isEmpty()) {
                return;
            }

            index = indexOpt.get();
        }

        person.getEmploymentInstitutionsIdHierarchy().addAll(
            index.getEmploymentInstitutionsIdHierarchy());
        personRepository.save(person);
    }

    public List<Integer> findTopCoauthors(Integer authorId) {
        try {
            var response = elasticsearchClient.search(s -> s
                    .index("document_publication")
                    .size(0)
                    .query(q -> q
                        .term(t -> t
                            .field("author_ids")
                            .value(authorId)
                        )
                    )
                    .aggregations("coauthors", a -> a
                        .terms(t -> t
                            .field("author_ids")
                            .size(10)
                            .minDocCount(1)
                        )
                    ),
                Void.class
            );

            var termsAgg = response.aggregations()
                .get("coauthors")
                .lterms();

            if (Objects.isNull(termsAgg)) {
                return Collections.emptyList();
            }

            return termsAgg.buckets().array().stream()
                .map(b -> (int) b.key())
                .filter(id -> id > 0)
                .filter(id -> !id.equals(authorId))
                .limit(3)
                .collect(Collectors.toList());

        } catch (IOException e) {
            log.error("Failed to fetch coauthors for author {}", authorId, e);
            return Collections.emptyList();
        }
    }

    private void filterSensitiveInformation(Page<PersonIndex> page) {
        if (!SessionUtil.isUserLoggedIn()) {
            page.forEach(personIndex -> {
                if (Objects.isNull(personIndex.getDisplayBirthdate()) ||
                    !personIndex.getDisplayBirthdate()) {
                    personIndex.setBirthdate("");
                    personIndex.setBirthdateSortable("");
                }

                if (Objects.isNull(personIndex.getDisplayBiography()) ||
                    !personIndex.getDisplayBiography()) {
                    personIndex.setBiographySr("");
                    personIndex.setBiographyOther("");
                }
            });
        } else if (!SessionUtil.isUserLoggedInAndAdmin()) {
            var userId = SessionUtil.getLoggedInUser().getId();
            if (Objects.isNull(userId)) {
                userId = 0;
            }

            var finalUserId = userId;
            page.forEach(personIndex -> {
                if (Objects.nonNull(personIndex.getDisplayBirthdate()) &&
                    personIndex.getDisplayBirthdate()) {
                    return;
                }

                if (!finalUserId.equals(personIndex.getUserId()) &&
                    Objects.nonNull(personIndex.getBirthdate()) &&
                    personIndex.getBirthdate().length() > 4) {
                    personIndex.setBirthdate(personIndex.getBirthdate().substring(0, 4));
                    personIndex.setBirthdateSortable(
                        personIndex.getBirthdateSortable().substring(0, 4));
                }
            });
        }
    }

    private void updateUserName(Person personToUpdate) {
        if (Objects.nonNull(personToUpdate.getUser())) {
            personToUpdate.getUser().setFirstname(personToUpdate.getName().getFirstname());
            personToUpdate.getUser().setLastName(personToUpdate.getName().getLastname());
        }
    }
}
