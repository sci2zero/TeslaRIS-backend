package rs.teslaris.core.unit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.io.IOException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.multipart.MultipartFile;
import rs.teslaris.core.converter.commontypes.FlexibleDateConverter;
import rs.teslaris.core.converter.person.PersonConverter;
import rs.teslaris.core.dto.commontypes.CrisContextInformationDTO;
import rs.teslaris.core.dto.commontypes.FlexibleDateDTO;
import rs.teslaris.core.dto.commontypes.MultilingualContentDTO;
import rs.teslaris.core.dto.commontypes.ProfilePhotoOrLogoDTO;
import rs.teslaris.core.dto.person.BasicPersonDTO;
import rs.teslaris.core.dto.person.ContactDTO;
import rs.teslaris.core.dto.person.ImportPersonDTO;
import rs.teslaris.core.dto.person.PersonNameDTO;
import rs.teslaris.core.dto.person.PersonResponseDTO;
import rs.teslaris.core.dto.person.PersonSnapshotDTO;
import rs.teslaris.core.dto.person.PersonalInfoDTO;
import rs.teslaris.core.dto.person.PostalAddressDTO;
import rs.teslaris.core.export.ProjectExportSource;
import rs.teslaris.core.indexmodel.PersonIndex;
import rs.teslaris.core.indexmodel.PrizeIndex;
import rs.teslaris.core.indexrepository.DocumentPublicationIndexRepository;
import rs.teslaris.core.indexrepository.PersonIndexRepository;
import rs.teslaris.core.indexrepository.PrizeIndexRepository;
import rs.teslaris.core.model.commontypes.ApproveStatus;
import rs.teslaris.core.model.commontypes.Country;
import rs.teslaris.core.model.commontypes.FlexibleDate;
import rs.teslaris.core.model.commontypes.LanguageTag;
import rs.teslaris.core.model.commontypes.MultiLingualContent;
import rs.teslaris.core.model.commontypes.ProfilePhotoOrLogo;
import rs.teslaris.core.model.document.License;
import rs.teslaris.core.model.document.PersonDocumentContribution;
import rs.teslaris.core.model.identifier.Identifier;
import rs.teslaris.core.model.identifier.PersonIdentifier;
import rs.teslaris.core.model.institution.OrganisationUnit;
import rs.teslaris.core.model.person.Contact;
import rs.teslaris.core.model.person.Employment;
import rs.teslaris.core.model.person.EmploymentPosition;
import rs.teslaris.core.model.person.InvolvementType;
import rs.teslaris.core.model.person.Person;
import rs.teslaris.core.model.person.PersonFieldVisibility;
import rs.teslaris.core.model.person.PersonName;
import rs.teslaris.core.model.person.PersonNameType;
import rs.teslaris.core.model.person.PersonalInfo;
import rs.teslaris.core.model.person.PostalAddress;
import rs.teslaris.core.model.person.Prize;
import rs.teslaris.core.model.person.Sex;
import rs.teslaris.core.repository.document.DocumentRepository;
import rs.teslaris.core.repository.document.PersonContributionRepository;
import rs.teslaris.core.repository.identifier.PersonIdentifierRepository;
import rs.teslaris.core.repository.person.InvolvementRepository;
import rs.teslaris.core.repository.person.PersonFieldVisibilityRepository;
import rs.teslaris.core.repository.person.PersonRepository;
import rs.teslaris.core.repository.person.PrizeRepository;
import rs.teslaris.core.service.impl.institution.OrganisationUnitServiceImpl;
import rs.teslaris.core.service.impl.person.PersonServiceImpl;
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
import rs.teslaris.core.service.interfaces.person.PersonNameService;
import rs.teslaris.core.util.exceptionhandling.exception.NotFoundException;
import rs.teslaris.core.util.exceptionhandling.exception.PersonReferenceConstraintViolationException;
import rs.teslaris.core.util.files.ImageUtil;
import rs.teslaris.core.util.functional.Triple;
import rs.teslaris.core.util.language.LanguageAbbreviations;
import rs.teslaris.core.util.reindex.ReindexResumeState;
import rs.teslaris.core.util.search.ExpressionTransformer;
import rs.teslaris.core.util.search.SearchFieldsLoader;

@SpringBootTest
public class PersonServiceTest {

    @Mock
    private OrganisationUnitServiceImpl organisationUnitService;

    @Mock
    private PersonRepository personRepository;

    @Mock
    private PersonIdentifierRepository personIdentifierRepository;

    @Mock
    private IdentifierService identifierService;

    @Mock
    private LanguageTagService languageTagService;

    @Mock
    private PersonNameService personNameService;

    @Mock
    private CountryService countryService;

    @Mock
    private LanguageService languageService;

    @Mock
    private ResearchAreaService researchAreaService;

    @Mock
    private PersonIndexRepository personIndexRepository;

    @Mock
    private PrizeRepository prizeRepository;

    @Mock
    private PrizeIndexRepository prizeIndexRepository;

    @Mock
    private SearchService<PersonIndex> searchService;

    @Mock
    private SearchFieldsLoader searchFieldsLoader;

    @Mock
    private ExpressionTransformer expressionTransformer;

    @Mock
    private DocumentPublicationIndexRepository documentPublicationIndexRepository;

    @Mock
    private PersonContributionRepository personContributionRepository;

    @Mock
    private IndexBulkUpdateService indexBulkUpdateService;

    @Mock
    private MultilingualContentService multilingualContentService;

    @Mock
    private FileService fileService;

    @Mock
    private PersonFieldVisibilityRepository personFieldVisibilityRepository;

    @Mock
    private ApplicationEventPublisher applicationEventPublisher;

    @Mock
    private InvolvementRepository involvementRepository;

    @Mock
    private CrisContextInformationService crisContextInformationService;
    @Mock
    private DocumentRepository documentRepository;

    @Mock
    private ProjectExportSource projectExportSource;

    @InjectMocks
    private PersonServiceImpl personService;


    private MockedStatic<PersonConverter> personConverter;


    /**
     * {@code PersonConverter} keeps its repositories in static fields set at context startup, so it
     * reaches the real database rather than the mocks wired here - and a person snapshot walks the
     * lazy involvement graph, which outside a session fails on detached entities. The converter is
     * not the unit under test, so it is stubbed away wholesale; tests that care about its output
     * stub the individual call.
     */
    @BeforeEach
    public void setUp() {
        when(crisContextInformationService.readConfigurationForSystem()).thenReturn(
            new CrisContextInformationDTO(true, true, true, false,
                ".*", ".*", ".*", ".*", License.CC0, null,
                List.of(), List.of(), List.of(), List.of(), "", "", "", "", List.of(), false));
        ReflectionTestUtils.setField(personService, "approvedByDefault", true);

        personConverter = mockStatic(PersonConverter.class);
        personConverter.when(() -> PersonConverter.toSnapshotDTO(any()))
            .thenAnswer(invocation -> {
                // setPersonOtherNames compares the snapshot's names against the requested ones, so
                // the stub has to be an empty person rather than an empty object.
                var snapshot = new PersonSnapshotDTO();
                snapshot.setPersonOtherNames(new ArrayList<>());

                return snapshot;
            });
    }

    @AfterEach
    public void tearDown() {
        personConverter.close();
    }

    @Test
    public void shouldReturnPersonWhenPersonExists() {
        // given
        var expectedPerson = new Person();

        when(personRepository.findById(1)).thenReturn(Optional.of(expectedPerson));

        // when
        Person actualPerson = personService.findOne(1);

        // then
        assertEquals(expectedPerson, actualPerson);
    }

    @Test
    public void shouldThrowNotFoundExceptionWhenPersonDoesNotExist() {
        // given
        when(personRepository.findById(1)).thenReturn(Optional.empty());

        // when
        assertThrows(NotFoundException.class, () -> personService.findOne(1));

        // then (NotFoundException should be thrown)
    }

    @Test
    public void shouldReturnPersonByOldIdWhenPersonExists() {
        // given
        var expectedPerson = new Person();
        expectedPerson.setId(10);
        expectedPerson.setName(new PersonName());
        var personalInfo = new PersonalInfo();
        personalInfo.setProfessionalPostalAddress(new PostalAddress());
        expectedPerson.setPersonalInfo(personalInfo);

        when(personRepository.findPersonByOldIdsContains(1)).thenReturn(
            Optional.of(expectedPerson));

        // when
        var actualPerson = personService.readPersonWithBasicInfoForOldId(1);

        // then
        verify(personRepository, times(1)).findPersonByOldIdsContains(1);
    }

    @Test
    public void shouldThrowNotFoundExceptionWhenPersonDoesNotExistWithOldId() {
        // given
        when(personRepository.findPersonByOldIdsContains(1)).thenReturn(Optional.empty());

        // when
        assertThrows(NotFoundException.class,
            () -> personService.readPersonWithBasicInfoForOldId(1));

        // then (NotFoundException should be thrown)
    }

    @Test
    public void shouldReadPersonWhenPersonIsApproved() {
        // given
        var expectedPerson = new Person();
        var expectedResponse = new PersonResponseDTO();

        when(personRepository.findApprovedPersonById(1)).thenReturn(Optional.of(expectedPerson));

        personConverter.when(() -> PersonConverter.toDTO(expectedPerson))
            .thenReturn(expectedResponse);

        // when
        var personDto = personService.readPersonWithBasicInfo(1);

        // then
        assertEquals(personDto, expectedResponse);
    }

    @Test
    public void shouldThrowNotFoundExceptionWhenPersonIsNotApproved() {
        // given
        when(personRepository.findApprovedPersonById(1)).thenReturn(Optional.empty());

        // when
        assertThrows(NotFoundException.class, () -> personService.readPersonWithBasicInfo(1));

        // then (NotFoundException should be thrown)
    }

    @Test
    void shouldCreatePersonWithBasicInfoWhenInfoIsValid() {
        // given
        var personDTO = new BasicPersonDTO();
        var personNameDTO = new PersonNameDTO();
        personNameDTO.setFirstname("John");
        personNameDTO.setLastname("Doe");
        personDTO.setPersonName(personNameDTO);
        personDTO.setContactEmail("john.doe@example.com");
        personDTO.setSex(Sex.MALE);
        personDTO.setBirthDate(new FlexibleDateDTO(1985, 5, 15, null));
        personDTO.setPhoneNumber("+1-555-555-5555");
        personDTO.setOrcid("0000-0002-1825-0097");
        personDTO.setScopusAuthorId("00000000000");
        personDTO.setOrganisationUnitId(1);
        personDTO.setEmploymentPosition(EmploymentPosition.ASSISTANT_PROFESSOR);

        var personalInfo = new PersonalInfo();
        personalInfo.setBirthDate(FlexibleDate.now());

        var person = new Person();
        person.setName(new PersonName());
        person.setPersonalInfo(personalInfo);
        person.setApproveStatus(ApproveStatus.APPROVED);

        // when
        var employmentInstitution = new OrganisationUnit();
        when(organisationUnitService.findOrganisationUnitById(2)).thenReturn(
            employmentInstitution);
        when(personRepository.save(any(Person.class))).thenReturn(person);
        when(personFieldVisibilityRepository.getFieldVisibilityConfiguration(any())).thenReturn(
            Optional.of(new PersonFieldVisibility()));

        // then
        var result = personService.createPersonWithBasicInfo(personDTO, true);
        assertNotNull(result);
        assertEquals("John", result.getName().getFirstname());
        assertEquals("Doe", result.getName().getLastname());
        assertEquals("john.doe@example.com",
            result.getPersonalInfo().getProfessionalContact().getContactEmail());
        assertEquals(Sex.MALE, result.getPersonalInfo().getSex());
        assertEquals(LocalDate.of(1985, 5, 15),
            FlexibleDate.toLocalDate(result.getPersonalInfo().getBirthDate()));
        assertEquals("+1-555-555-5555",
            result.getPersonalInfo().getProfessionalContact().getPhoneNumber());
        assertEquals("0000-0002-1825-0097", result.getOrcid());
        assertEquals("00000000000", result.getScopusAuthorId());
        assertEquals(ApproveStatus.APPROVED, result.getApproveStatus());
        assertEquals(1, result.getInvolvements().size());
        var currentEmployment = result.getInvolvements().iterator().next();
        assertEquals(ApproveStatus.APPROVED, currentEmployment.getApproveStatus());
        assertEquals(InvolvementType.EMPLOYED_AT, currentEmployment.getInvolvementType());
        assertEquals(EmploymentPosition.ASSISTANT_PROFESSOR,
            ((Employment) currentEmployment).getEmploymentPosition());
    }

    @Test
    void shouldImportPersonWithBasicInfoWhenInfoIsValid() {
        // given
        var personDTO = new ImportPersonDTO();
        var personNameDTO = new PersonNameDTO();
        personNameDTO.setFirstname("Jane");
        personNameDTO.setLastname("Smith");
        personDTO.setPersonName(personNameDTO);
        personDTO.setContactEmail("jane.smith@example.com");
        personDTO.setSex(Sex.FEMALE);
        personDTO.setBirthDate(new FlexibleDateDTO(1990, 3, 10, null));
        personDTO.setPhoneNumber("+1-444-444-4444");
        personDTO.setPlaceOfBirth("New York");
        personDTO.setAddressLine(new ArrayList<>());
        personDTO.setAddressCity(new ArrayList<>());
        personDTO.setBiography(new ArrayList<>());
        personDTO.setKeywords(new ArrayList<>());
        personDTO.setOrcid("0000-0002-1825-0000");
        personDTO.setScopusAuthorId("11111111111");
        personDTO.setOrganisationUnitId(2);
        personDTO.setEmploymentPosition(EmploymentPosition.RESEARCH_ASSOCIATE);

        var personalInfo = new PersonalInfo();
        personalInfo.setBirthDate(
            FlexibleDateConverter.fromDTO(personDTO.getBirthDate()));

        var person = new Person();
        person.setName(new PersonName());
        person.setPersonalInfo(personalInfo);
        person.setApproveStatus(ApproveStatus.APPROVED);

        // when
        var employmentInstitution = new OrganisationUnit();
        when(organisationUnitService.findOrganisationUnitById(2)).thenReturn(employmentInstitution);
        when(multilingualContentService.getMultilingualContent(any())).thenReturn(new HashSet<>());
        when(personRepository.save(any(Person.class))).thenReturn(person);
        when(personFieldVisibilityRepository.getFieldVisibilityConfiguration(any())).thenReturn(
            Optional.of(new PersonFieldVisibility()));

        // then
        var result = personService.importPersonWithBasicInfo(personDTO, true);
        assertNotNull(result);
        assertEquals("Jane", result.getName().getFirstname());
        assertEquals("Smith", result.getName().getLastname());
        assertEquals("jane.smith@example.com",
            result.getPersonalInfo().getProfessionalContact().getContactEmail());
        assertEquals(Sex.FEMALE, result.getPersonalInfo().getSex());
        assertEquals(LocalDate.of(1990, 3, 10),
            FlexibleDate.toLocalDate(result.getPersonalInfo().getBirthDate()));
        assertEquals("+1-444-444-4444",
            result.getPersonalInfo().getProfessionalContact().getPhoneNumber());
        assertEquals("0000-0002-1825-0000", result.getOrcid());
        assertEquals("11111111111", result.getScopusAuthorId());
        assertEquals(ApproveStatus.APPROVED, result.getApproveStatus());
        assertEquals(1, result.getInvolvements().size());
        var currentEmployment = result.getInvolvements().iterator().next();
        assertEquals(ApproveStatus.APPROVED, currentEmployment.getApproveStatus());
        assertEquals(InvolvementType.EMPLOYED_AT, currentEmployment.getInvolvementType());
        assertEquals(EmploymentPosition.RESEARCH_ASSOCIATE,
            ((Employment) currentEmployment).getEmploymentPosition());
    }

    private ImportPersonDTO minimalImportPersonDTO() {
        var personDTO = new ImportPersonDTO();
        var personNameDTO = new PersonNameDTO();
        personNameDTO.setFirstname("Jane");
        personNameDTO.setLastname("Smith");
        personDTO.setPersonName(personNameDTO);
        personDTO.setContactEmail("jane.smith@example.com");
        personDTO.setSex(Sex.FEMALE);
        personDTO.setBirthDate(new FlexibleDateDTO(1990, 3, 10, null));
        personDTO.setPhoneNumber("+1-444-444-4444");
        personDTO.setPlaceOfBirth("New York");
        personDTO.setAddressLine(new ArrayList<>());
        personDTO.setAddressCity(new ArrayList<>());
        personDTO.setBiography(new ArrayList<>());
        personDTO.setKeywords(new ArrayList<>());

        return personDTO;
    }

    private void stubPersonSave(Person person) {
        when(multilingualContentService.getMultilingualContent(any())).thenReturn(new HashSet<>());
        when(personRepository.save(any(Person.class))).thenReturn(person);
        when(personFieldVisibilityRepository.getFieldVisibilityConfiguration(any())).thenReturn(
            Optional.of(new PersonFieldVisibility()));
    }

    private Person savedPersonStub() {
        var person = new Person();
        person.setId(7);
        person.setName(new PersonName());
        person.setPersonalInfo(new PersonalInfo());

        return person;
    }

    @Test
    void shouldAttachHarvestedIdentifierToImportedPerson() {
        // given
        var personDTO = minimalImportPersonDTO();
        personDTO.getAdditionalIdentifiers().put("apvnt", "12345");

        var identifier = new Identifier();
        identifier.setCode("apvnt");

        stubPersonSave(savedPersonStub());
        when(identifierService.getIdentifierByCode("apvnt")).thenReturn(identifier);
        when(personIdentifierRepository.existsByValue("12345", 7)).thenReturn(false);

        // when
        personService.importPersonWithBasicInfo(personDTO, false);

        // then
        var captor = ArgumentCaptor.forClass(PersonIdentifier.class);
        verify(personIdentifierRepository).save(captor.capture());
        assertEquals("12345", captor.getValue().getValue());
        assertEquals("apvnt", captor.getValue().getIdentifier().getCode());
        assertEquals(7, captor.getValue().getPerson().getId().intValue());
    }

    @Test
    void shouldSkipHarvestedIdentifierWithoutConfiguredCode() {
        // given
        var personDTO = minimalImportPersonDTO();
        personDTO.getAdditionalIdentifiers().put("unconfigured", "12345");

        stubPersonSave(savedPersonStub());
        when(identifierService.getIdentifierByCode("unconfigured")).thenReturn(null);

        // when
        personService.importPersonWithBasicInfo(personDTO, false);

        // then
        verify(personIdentifierRepository, never()).save(any(PersonIdentifier.class));
    }

    @Test
    void shouldSkipHarvestedIdentifierValueAlreadyTaken() {
        // given
        var personDTO = minimalImportPersonDTO();
        personDTO.getAdditionalIdentifiers().put("apvnt", "12345");

        var identifier = new Identifier();
        identifier.setCode("apvnt");

        stubPersonSave(savedPersonStub());
        when(identifierService.getIdentifierByCode("apvnt")).thenReturn(identifier);
        when(personIdentifierRepository.existsByValue("12345", 7)).thenReturn(true);

        // when
        personService.importPersonWithBasicInfo(personDTO, false);

        // then
        verify(personIdentifierRepository, never()).save(any(PersonIdentifier.class));
    }


    @Test
    public void shouldSetPersonBiographyWithAnyData() {
        // given
        var person = new Person() {{
            setName(new PersonName());
            setPersonalInfo(new PersonalInfo());
        }};
        var bio1 = new MultilingualContentDTO(1, "EN", "English content", 1);
        var bio2 = new MultilingualContentDTO(2, "FR", "Contenu français", 2);
        var bioList = Arrays.asList(bio1, bio2);

        when(personRepository.findById(1)).thenReturn(Optional.of(person));
        when(languageTagService.findOne(anyInt())).thenReturn(
            new LanguageTag("en", "English"));

        // when
        personService.setPersonBiography(bioList, 1);

        // then
        verify(personRepository, times(2)).save(any(Person.class));
    }

    @Test
    public void shouldSetPersonKeywordWithAnyData() {
        // given
        var person = new Person() {{
            setName(new PersonName());
            setPersonalInfo(new PersonalInfo());
        }};
        var keyword1 = new MultilingualContentDTO(1, "EN", "English content", 1);
        var keyword2 = new MultilingualContentDTO(2, "FR", "Contenu français", 2);
        var keywordList = Arrays.asList(keyword1, keyword2);

        when(personRepository.findById(1)).thenReturn(Optional.of(person));
        when(languageTagService.findOne(anyInt())).thenReturn(
            new LanguageTag("en", "English"));

        // when
        personService.setPersonBiography(keywordList, 1);

        // then
        verify(personRepository, times(2)).save(any(Person.class));
    }

    @Test
    public void shouldSetPersonMainName() {
        // given
        var personName1 =
            new PersonName("Stan", "John", "Doe", null, null, PersonNameType.PRESENTED_NAME);
        var personName2 =
            new PersonName("Stan", "Jonny", "Doe", null, null, PersonNameType.PRESENTED_NAME);

        var personalInfo = new PersonalInfo();
        personalInfo.setBirthDate(FlexibleDate.now());

        var person = new Person();
        person.setId(1);
        person.getOtherNames().add(personName2);
        person.setName(personName1);
        person.setPersonalInfo(personalInfo);
        person.setApproveStatus(ApproveStatus.APPROVED);

        when(personRepository.findById(1)).thenReturn(Optional.of(person));
        when(personNameService.findOne(2)).thenReturn(personName2);
        when(personIndexRepository.findByDatabaseId(anyInt())).thenReturn(
            Optional.of(new PersonIndex()));
        when(personFieldVisibilityRepository.getFieldVisibilityConfiguration(any())).thenReturn(
            Optional.of(new PersonFieldVisibility()));

        // when
        personService.setPersonMainName(2, 1);

        // then
        verify(personRepository, times(1)).save(person);
        assertEquals(person.getName().getOtherName(), personName2.getOtherName());
    }

    @Test
    void setPersonOtherNames_shouldSetOtherNamesForPerson() {
        // given
        var personId = 1;
        var personNameDTOList = new ArrayList<PersonNameDTO>();
        personNameDTOList.add(new PersonNameDTO(null, "John", "Doe", "Smith", null, null,
            PersonNameType.PRESENTED_NAME));
        personNameDTOList.add(new PersonNameDTO(null, "Jane", "Marie", "Doe", null, null,
            PersonNameType.PRESENTED_NAME));

        var personToUpdate = new Person();
        personToUpdate.setId(personId);
        personToUpdate.setApproveStatus(ApproveStatus.APPROVED);
        personToUpdate.setName(new PersonName());
        personToUpdate.setPersonalInfo(new PersonalInfo());

        when(personRepository.findById(personId)).thenReturn(Optional.of(personToUpdate));

        // when
        personService.setPersonOtherNames(personNameDTOList, personId);
        when(personFieldVisibilityRepository.getFieldVisibilityConfiguration(any())).thenReturn(
            Optional.of(new PersonFieldVisibility()));

        // then
        verify(personRepository, times(1)).findById(personId);
        verify(personRepository, times(1)).save(personToUpdate);
    }

    @Test
    void setPersonOtherNames_shouldDeleteExistingOtherNames() {
        // given
        var personId = 1;
        var personNameDTOList = new ArrayList<PersonNameDTO>();
        personNameDTOList.add(new PersonNameDTO(null, "John", "Doe", "Smith", null, null,
            PersonNameType.PRESENTED_NAME));

        var personToUpdate = new Person();
        personToUpdate.setId(personId);
        personToUpdate.setApproveStatus(ApproveStatus.APPROVED);
        personToUpdate.setName(new PersonName());
        personToUpdate.setPersonalInfo(new PersonalInfo());
        when(personFieldVisibilityRepository.getFieldVisibilityConfiguration(any())).thenReturn(
            Optional.of(new PersonFieldVisibility()));

        var personNames = new HashSet<PersonName>();
        personNames.add(
            new PersonName("Jane", "Marie", "Doe", null, null, PersonNameType.DISPLAY_NAME));
        personToUpdate.setOtherNames(personNames);

        when(personRepository.findById(personId)).thenReturn(Optional.of(personToUpdate));
        when(personFieldVisibilityRepository.getFieldVisibilityConfiguration(any())).thenReturn(
            Optional.of(new PersonFieldVisibility()));

        // when
        personService.setPersonOtherNames(personNameDTOList, personId);

        // then
        verify(personNameService, times(1)).deletePersonNamesWithIds(anyList());
        assertEquals(1, personToUpdate.getOtherNames().size());
    }

    @Test
    void setPersonOtherNames_shouldThrowExceptionIfPersonNotFound() {
        // given
        var personId = 1;
        var personNameDTOList = new ArrayList<PersonNameDTO>();
        personNameDTOList.add(new PersonNameDTO(null, "John", "Doe", "Smith", null, null,
            PersonNameType.PRESENTED_NAME));

        when(personRepository.findById(personId)).thenReturn(Optional.empty());

        // when
        assertThrows(NotFoundException.class, () -> {
            personService.setPersonOtherNames(personNameDTOList, personId);
        });

        // then (NotFoundException should be thrown)
    }

    @Test
    void updatePersonalInfo_shouldUpdatePersonalInfoForPerson() {
        // given
        var personId = 1;
        var personalInfoDTO = new PersonalInfoDTO();
        personalInfoDTO.setPlaceOfBirth("City");
        personalInfoDTO.setOrcid("0000-0000-0000-0000");
        personalInfoDTO.setScopusAuthorId("1234567");
        personalInfoDTO.setPostalAddress(
            new PostalAddressDTO(1, new ArrayList<>(), new ArrayList<>(), new ArrayList<>(), null));
        personalInfoDTO.setContact(new ContactDTO("email", "phone", "", ""));
        personalInfoDTO.setBirthDate(new FlexibleDateDTO(1990, 1, 1, null));
        personalInfoDTO.setSex(Sex.MALE);

        var personalInfo = new PersonalInfo();

        var postalAddress = new PostalAddress();
        postalAddress.setCountry(new Country());
        personalInfo.setProfessionalPostalAddress(postalAddress);

        var contact = new Contact();
        personalInfo.setProfessionalContact(contact);

        var personToUpdate = new Person();
        personToUpdate.setId(personId);
        personToUpdate.setPersonalInfo(personalInfo);
        personToUpdate.setName(new PersonName());
        personToUpdate.setApproveStatus(ApproveStatus.APPROVED);

        when(personRepository.findById(personId)).thenReturn(Optional.of(personToUpdate));
        when(countryService.findOne(anyInt())).thenReturn(new Country());
        when(personRepository.save(any(Person.class))).thenReturn(personToUpdate);
        when(personIndexRepository.findByDatabaseId(anyInt())).thenReturn(
            Optional.of(new PersonIndex()));
        when(personFieldVisibilityRepository.getFieldVisibilityConfiguration(any())).thenReturn(
            Optional.of(new PersonFieldVisibility()));

        // when
        personService.updatePersonalInfo(personId, personalInfoDTO);

        // then
        verify(personRepository, times(1)).findById(personId);
        verify(personRepository, times(1)).save(personToUpdate);
        assertEquals("0000-0000-0000-0000", personToUpdate.getOrcid());
        assertEquals("1234567", personToUpdate.getScopusAuthorId());
        assertEquals("City", personalInfo.getPlaceOfBrith());
        assertEquals(LocalDate.of(1990, 1, 1),
            FlexibleDate.toLocalDate(personalInfo.getBirthDate()));
        assertEquals(Sex.MALE, personalInfo.getSex());
        assertNotNull(personalInfo.getProfessionalPostalAddress().getCountry());
        assertEquals(0, personalInfo.getProfessionalPostalAddress().getStreetAndNumber().size());
        assertEquals(0, personalInfo.getProfessionalPostalAddress().getCity().size());
        assertEquals("email", personalInfo.getProfessionalContact().getContactEmail());
        assertEquals("phone", personalInfo.getProfessionalContact().getPhoneNumber());
    }

    @Test
    void updatePersonalInfo_shouldThrowExceptionIfPersonNotFound() {
        // given
        var personId = 1;
        var personalInfoDTO = new PersonalInfoDTO();

        when(personRepository.findById(personId)).thenReturn(Optional.empty());

        // when
        assertThrows(NotFoundException.class, () -> {
            personService.updatePersonalInfo(personId, personalInfoDTO);
        });

        // then (NotFoundException should be thrown)
    }

    @Test
    public void shouldFindAll() {
        // Given
        RequestContextHolder.resetRequestAttributes();
        var pageable = Pageable.ofSize(10).withPage(0);
        var expected = new PageImpl<>(List.of(new PersonIndex(), new PersonIndex()));

        when(personIndexRepository.findAll(pageable)).thenReturn(expected);

        // When
        var actual = personService.findAllIndex(pageable);

        // Then
        assertEquals(expected, actual);
    }

    @Test
    public void shouldFindOnlyPubliclyVisiblePersonsForAnonymousRequest() {
        // Given
        var pageable = Pageable.ofSize(10).withPage(0);
        var expected = new PageImpl<>(List.of(new PersonIndex()));

        when(searchService.runQuery(any(), eq(pageable), eq(PersonIndex.class), eq("person")))
            .thenReturn(expected);

        // When
        var actual = personService.findAllIndex(pageable);

        // Then
        assertEquals(expected, actual);
        verify(personIndexRepository, never()).findAll(any(Pageable.class));
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void shouldFindPeopleByNameAndEmploymentWhenProperQueryIsGiven() {
        // given
        var tokens = Arrays.asList("Ivan", "FTN");
        var pageable = PageRequest.of(0, 10);

        when(searchService.runQuery(any(), any(), any(), any())).thenReturn(
            new PageImpl<>(List.of(new PersonIndex(), new PersonIndex())));

        // when
        var result = personService.findPeopleByNameAndEmployment(
            tokens, pageable, false, 0,
            false, false, false
        );

        // then
        assertEquals(result.getTotalElements(), 2L);
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void shouldFindPeopleForOrganisationUnitWhenGivenValidId(boolean fetchAlumni) {
        // given
        var employmentInstitutionId = 123;
        var pageable = PageRequest.of(0, 10);

        when(organisationUnitService.getOrganisationUnitIdsFromSubHierarchy(
            employmentInstitutionId)).thenReturn(List.of(employmentInstitutionId));
        when(searchService.runQuery(any(), any(), any(), any())).thenReturn(
            new PageImpl<>(List.of(new PersonIndex())));

        // when
        var result =
            personService.findPeopleForOrganisationUnit(employmentInstitutionId, List.of("*"),
                pageable, fetchAlumni);

        // then
        assertEquals(result.getTotalElements(), 1L);
    }

    @Test
    public void shouldFindPersonWhenSearchingWithSimpleQuery() {
        // given
        var tokens = Arrays.asList("name:\"Ime Prezime\"", "employments_sr:ФТН");
        var pageable = PageRequest.of(0, 10);

        when(searchService.runQuery(any(), any(), any(), any())).thenReturn(
            new PageImpl<>(
                List.of(new PersonIndex(), new PersonIndex())));

        // when
        var result = personService.advancedSearch(new ArrayList<>(tokens), pageable);

        // then
        assertEquals(result.getTotalElements(), 2L);
    }

    @Test
    public void shouldGetResearcherCount() {
        // Given
        RequestContextHolder.resetRequestAttributes();
        var expectedCount = 42L;
        when(personIndexRepository.count()).thenReturn(expectedCount);

        // When
        long actualCount = personService.getResearcherCount();

        // Then
        assertEquals(expectedCount, actualCount);
        verify(personIndexRepository, times(1)).count();
    }

    @Test
    public void shouldGetPubliclyVisibleResearcherCountForAnonymousRequest() {
        // Given
        var expectedCount = 40L;
        when(personIndexRepository.countByIsPubliclyVisibleTrue()).thenReturn(expectedCount);

        // When
        long actualCount = personService.getResearcherCount();

        // Then
        assertEquals(expectedCount, actualCount);
        verify(personIndexRepository, never()).count();
    }

    @ParameterizedTest
    @CsvSource({
        "1, true, true",
        "2, true, false",
        "3, false, true",
    })
    void shouldThrowReferenceConstraintViolationExceptionWhenPersonIsUsed(Integer personId,
                                                                          boolean hasProjectContribution,
                                                                          boolean isBoundToUser) {
        // Given
        when(personRepository.hasContribution(personId)).thenReturn(hasProjectContribution);
        when(personRepository.isBoundToUser(personId)).thenReturn(isBoundToUser);

        // When
        assertThrows(PersonReferenceConstraintViolationException.class,
            () -> personService.deletePerson(personId));

        // Then (PersonReferenceConstraintViolationException should be thrown)
        verify(personRepository, never()).findById(personId);
        verify(personRepository, never()).save(any());
        verify(personIndexRepository, never()).delete(any());
    }

    @Test
    void shouldRemoveDeletedPersonPrizesFromIndex() {
        // Given
        var personId = 5;
        var prize = new Prize();
        prize.setId(7);
        var person = new Person();
        person.getPrizes().add(prize);
        var prizeIndex = new PrizeIndex();
        when(personRepository.hasContribution(personId)).thenReturn(false);
        when(personRepository.isBoundToUser(personId)).thenReturn(false);
        when(personRepository.findById(personId)).thenReturn(Optional.of(person));
        when(prizeIndexRepository.findPrizeIndexByDatabaseId(7)).thenReturn(
            Optional.of(prizeIndex));

        // When
        personService.deletePerson(personId);

        // Then
        assertTrue(prize.getDeleted());
        verify(prizeRepository).save(prize);
        verify(prizeIndexRepository).delete(prizeIndex);
    }

    @Test
    void shouldDeleteUnusedPerson() {
        // Given
        var personId = 5;
        when(personRepository.hasContribution(personId)).thenReturn(false);
        when(personRepository.isBoundToUser(personId)).thenReturn(false);
        when(personRepository.findById(personId)).thenReturn(Optional.of(new Person()));
        when(personIndexRepository.findByDatabaseId(personId)).thenReturn(
            Optional.of(new PersonIndex()));

        // When
        personService.deletePerson(personId);

        // Then
        verify(personRepository, times(2)).findById(personId);
        verify(personRepository, times(1)).save(any());
        verify(personIndexRepository, times(1)).delete(any());
    }

    @Test
    public void shouldReindexPersons() {
        // Given
        var person1 = new Person();
        person1.setName(new PersonName());
        person1.setPersonalInfo(new PersonalInfo());
        var person2 = new Person();
        person2.setName(new PersonName());
        person2.setPersonalInfo(new PersonalInfo());
        var person3 = new Person();
        person3.setName(new PersonName());
        person3.setPersonalInfo(new PersonalInfo());
        var persons = Arrays.asList(person1, person2, person3);
        var page1 = new PageImpl<>(persons.subList(0, 2), PageRequest.of(0, 10), persons.size());
        var page2 = new PageImpl<>(persons.subList(2, 3), PageRequest.of(1, 10), persons.size());

        when(personRepository.findAll(any(PageRequest.class))).thenReturn(page1, page2);

        // When
        personService.reindexPersons(ReindexResumeState.fresh());

        // Then
        verify(personIndexRepository, times(1)).deleteAll();
        verify(personRepository, atLeastOnce()).findAll(any(PageRequest.class));
        verify(personIndexRepository, atLeastOnce()).save(any(PersonIndex.class));
    }

    @Test
    void shouldFindPersonByOldId() {
        // Given
        var oldId = 123;
        var expectedPerson = new Person();
        when(personRepository.findPersonByOldIdsContains(oldId)).thenReturn(
            Optional.of(expectedPerson));

        // When
        var actualPerson = personService.findPersonByOldId(oldId);

        // Then
        assertEquals(expectedPerson, actualPerson);
        verify(personRepository, times(1)).findPersonByOldIdsContains(oldId);
    }

    @Test
    void shouldReturnNullWhenOldIdDoesNotExist() {
        // Given
        var oldId = 123;
        when(personRepository.findPersonByOldIdsContains(oldId)).thenReturn(Optional.empty());

        // When
        var actualPerson = personService.findPersonByOldId(oldId);

        // Then
        assertNull(actualPerson);
        verify(personRepository, times(1)).findPersonByOldIdsContains(oldId);
    }

    @Test
    public void shouldGetPersonIdForUserId() {
        // Given
        var userId = 1;
        var expectedPersonId = 100;

        when(personRepository.findPersonIdForUserId(userId)).thenReturn(
            Optional.of(expectedPersonId));

        // When
        var actualPersonId = personService.getPersonIdForUserId(userId);

        // Then
        assertEquals(expectedPersonId, actualPersonId);
    }

    @Test
    public void shouldNotTestGetPersonIdForUserIdWhenNotPresent() {
        // Given
        var userId = 1;

        when(personRepository.findPersonIdForUserId(userId)).thenReturn(Optional.empty());

        // When
        var actualPersonId = personService.getPersonIdForUserId(userId);

        // Then
        assertNull(actualPersonId);
    }

    @Test
    public void testFindPersonByScopusAuthorId_PersonExists() {
        // Given
        var person = new PersonIndex();
        person.setScopusAuthorId("12345");

        when(personIndexRepository.findByScopusAuthorIdOrOpenAlexIdOrWebOfScienceIdOrOrcid(
            "12345")).thenReturn(Optional.of(person));

        // When
        var foundPerson = personService.findPersonByImportIdentifier("12345");

        // Then
        assertEquals(person, foundPerson);
    }

    @Test
    public void testFindPersonByScopusAuthorId_PersonDoesNotExist() {
        // Given
        when(personIndexRepository.findByScopusAuthorIdOrOpenAlexIdOrWebOfScienceIdOrOrcid(
            "12345")).thenReturn(Optional.empty());

        // When
        var foundPerson = personService.findPersonByImportIdentifier("12345");

        // Then
        assertNull(foundPerson);
    }

    @Test
    void shouldForceDeletePerson() {
        // Given
        var personId = 1;

        when(personRepository.findById(personId)).thenReturn(Optional.of(new Person()));
        when(personRepository.isBoundToUser(personId)).thenReturn(false);
        when(personContributionRepository.fetchAllPersonDocumentContributions(eq(personId), any()))
            .thenReturn(Page.empty());
        when(personIndexRepository.findByDatabaseId(personId))
            .thenReturn(Optional.of(new PersonIndex()));

        // When
        personService.forceDeletePerson(personId);

        // Then
        verify(personRepository, times(1)).isBoundToUser(personId);
        verify(personContributionRepository, times(1)).deletePersonEventContributions(personId);
        verify(personContributionRepository, times(1)).deletePersonPublicationsSeriesContributions(
            personId);
        verify(personContributionRepository, times(1)).fetchAllPersonDocumentContributions(
            eq(personId), any());
        verify(personIndexRepository, times(1)).delete(any(PersonIndex.class));
        verify(documentPublicationIndexRepository, times(6)).deleteByAuthorIdsAndType(anyInt(),
            anyString());

        var order = inOrder(documentRepository, personContributionRepository, projectExportSource);
        order.verify(documentRepository).markContributionsOfPersonChanged(personId);
        order.verify(personContributionRepository).markPublicationSeriesOfPersonChanged(personId);
        order.verify(projectExportSource).markProjectsOfPersonChanged(personId);
        order.verify(personContributionRepository).deletePersonEventContributions(personId);
    }

    @Test
    void shouldUnbindPublicationsFromTheLastPageToTheFirst() {
        // Given
        var personId = 1;
        var requestedPages = new ArrayList<Integer>();

        when(personContributionRepository.fetchAllPersonDocumentContributions(eq(personId), any()))
            .thenAnswer(invocation -> {
                Pageable pageable = invocation.getArgument(1);
                requestedPages.add(pageable.getPageNumber());
                return new PageImpl<PersonDocumentContribution>(List.of(), pageable, 250);
            });

        // When
        personService.deletePersonPublications(personId, true);

        // Then
        assertEquals(List.of(0, 2, 1), requestedPages);
    }

    @Test
    void switchToUnmanagedEntityShouldThrowsExceptionWhenPersonIsBoundToUser() {
        // Given
        var personId = 1;

        when(personRepository.isBoundToUser(personId)).thenReturn(true);

        // When
        var exception = assertThrows(PersonReferenceConstraintViolationException.class,
            () -> personService.switchToUnmanagedEntity(personId));

        // Then
        assertEquals("This person is already in use.", exception.getMessage());
        verify(personRepository, times(1)).isBoundToUser(personId);
        verifyNoInteractions(personContributionRepository, personIndexRepository,
            documentPublicationIndexRepository);
    }

    @Test
    void shouldSwitchToUnmanagedEntity() {
        // Given
        var personId = 1;

        when(personRepository.isBoundToUser(personId)).thenReturn(false);
        when(personIndexRepository.findByDatabaseId(personId)).thenReturn(Optional.empty());
        when(personContributionRepository.fetchAllPersonDocumentContributions(eq(1),
            any())).thenReturn(Page.empty());
        when(personRepository.findById(1)).thenReturn(Optional.of(new Person()));

        doNothing().when(personContributionRepository)
            .deleteInstitutionsForForPersonContributions(personId);
        doNothing().when(personContributionRepository)
            .makePersonEventContributionsPointToExternalContributor(personId);
        doNothing().when(personContributionRepository)
            .makePersonPublicationsSeriesContributionsPointToExternalContributor(personId);

        // When
        personService.switchToUnmanagedEntity(personId);

        // Then
        verify(personRepository, times(1)).isBoundToUser(personId);
        verify(personContributionRepository, times(1)).deleteInstitutionsForForPersonContributions(
            personId);
        verify(personContributionRepository,
            times(1)).makePersonEventContributionsPointToExternalContributor(personId);
        verify(personContributionRepository,
            times(1)).makePersonPublicationsSeriesContributionsPointToExternalContributor(personId);
        verify(personIndexRepository, times(1)).findByDatabaseId(personId);
        verifyNoInteractions(documentPublicationIndexRepository);

        verify(documentRepository).markContributionsOfPersonChanged(personId);
        verify(personContributionRepository).markPublicationSeriesOfPersonChanged(personId);
        verify(projectExportSource).markProjectsOfPersonChanged(personId);
    }

    @Test
    void shouldUpdateAndIndexPersonPrimaryNameWhenStatusIsApproved() {
        // Given
        var personId = 1;
        var personNameDTO = new PersonNameDTO(null, "John", "Michael", "Doe", null, null,
            PersonNameType.PRESENTED_NAME);
        var person = new Person();
        person.setId(personId);
        person.setPersonalInfo(new PersonalInfo());
        person.setName(new PersonName("OldFirst", "OldOther", "OldLast", null, null,
            PersonNameType.FULL_NAME));
        person.setApproveStatus(ApproveStatus.APPROVED);

        when(personRepository.findById(personId)).thenReturn(Optional.of(person));
        when(personFieldVisibilityRepository.getFieldVisibilityConfiguration(any())).thenReturn(
            Optional.of(new PersonFieldVisibility()));

        // When
        personService.updatePersonMainName(personId, personNameDTO);

        // Then
        assertEquals("John", person.getName().getFirstname());
        assertEquals("Michael", person.getName().getOtherName());
        assertEquals("Doe", person.getName().getLastname());

        verify(personRepository, times(1)).save(person);
    }

    @Test
    void shouldUpdateButNotIndexPersonPrimaryNameWhenStatusIsNotApproved() {
        // Given
        var personId = 2;
        var personNameDTO =
            new PersonNameDTO(null, "Jane", "Alice", "Smith", null, null, PersonNameType.FULL_NAME);
        var person = new Person() {{
            setName(new PersonName());
            setPersonalInfo(new PersonalInfo());
        }};
        person.setId(personId);
        person.setName(new PersonName("OldFirst", "OldOther", "OldLast", null, null,
            PersonNameType.FULL_NAME));
        person.setApproveStatus(ApproveStatus.REQUESTED);

        when(personRepository.findById(personId)).thenReturn(Optional.of(person));

        // When
        personService.updatePersonMainName(personId, personNameDTO);

        // Then
        assertEquals("Jane", person.getName().getFirstname());
        assertEquals("Alice", person.getName().getOtherName());
        assertEquals("Smith", person.getName().getLastname());

        verify(personRepository).save(person);
    }

    @Test
    void shouldThrowNotFoundExceptionWhenPersonNotFound() {
        // Given
        var personId = 3;
        var personNameDTO =
            new PersonNameDTO(null, "Test", "User", "Test", null, null, PersonNameType.FULL_NAME);
        when(personRepository.findById(personId)).thenThrow(
            new NotFoundException("Person not found"));

        // When & Then
        assertThrows(NotFoundException.class, () -> {
            personService.updatePersonMainName(personId, personNameDTO);
        });

        verify(personRepository, never()).save(any());
    }

    @Test
    void shouldThrowExceptionForInvalidMimeType() {
        // given
        var personId = 1;
        var mockFile = createMockMultipartFile();

        // when / then
        assertThrows(IllegalArgumentException.class,
            () -> personService.setPersonProfileImage(personId,
                new ProfilePhotoOrLogoDTO(1, 2, 3, 4, "", mockFile)));
        verifyNoInteractions(fileService);
    }

    @Test
    void shouldReturnTrueWhenIdentifierExistsInOrcid() {
        // Given
        String identifier = "0000-0001-2345-6789";
        Integer personId = 1;

        when(personRepository.existsByOrcid(identifier, personId)).thenReturn(true);

        // When
        boolean result = personService.isIdentifierInUse(identifier, personId);

        // Then
        assertTrue(result);
        verify(personRepository).existsByOrcid(identifier, personId);
    }

    @Test
    void shouldReturnTrueWhenIdentifierExistsInScopus() {
        // Given
        String identifier = "123456789";
        Integer personId = 1;

        when(personRepository.existsByScopusAuthorId(identifier, personId)).thenReturn(true);

        // When
        boolean result = personService.isIdentifierInUse(identifier, personId);

        // Then
        assertTrue(result);
        verify(personRepository).existsByScopusAuthorId(identifier, personId);
    }

    @Test
    void shouldReturnTrueWhenIdentifierExistsInOtherRepositories() {
        // Given
        String identifier = "ecris-987";
        Integer personId = 2;

        when(personIdentifierRepository.existsByValue(identifier, personId)).thenReturn(true);

        // When
        boolean result = personService.isIdentifierInUse(identifier, personId);

        // Then
        assertTrue(result);
        verify(personIdentifierRepository).existsByValue(identifier, personId);
    }

    @Test
    void shouldReturnFalseWhenIdentifierDoesNotExistAnywhere() {
        // Given
        String identifier = "9999-0000";
        Integer personId = 3;

        when(personRepository.existsByOrcid(identifier, personId)).thenReturn(false);
        when(personRepository.existsByScopusAuthorId(identifier, personId)).thenReturn(false);
        when(personIdentifierRepository.existsByValue(identifier, personId)).thenReturn(false);

        // When
        boolean result = personService.isIdentifierInUse(identifier, personId);

        // Then
        assertFalse(result);
        verify(personRepository).existsByOrcid(identifier, personId);
        verify(personRepository).existsByScopusAuthorId(identifier, personId);
        verify(personIdentifierRepository).existsByValue(identifier, personId);
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void shouldReturnSearchFields(Boolean onlyExportFields) {
        // Given
        var expectedFields = List.of(
            new Triple<>("field1", List.of(new MultilingualContentDTO()), "Type1"),
            new Triple<>("field2", List.of(new MultilingualContentDTO()), "Type2")
        );

        when(searchFieldsLoader.getSearchFields(any(), anyBoolean())).thenReturn(expectedFields);

        // When
        var result = personService.getSearchFields(onlyExportFields);

        // Then
        assertNotNull(result);
        assertEquals(expectedFields.size(), result.size());
    }

    private MultipartFile createMockMultipartFile() {
        return new MockMultipartFile("file", "test.txt", "text/plain",
            "Test file content".getBytes());
    }

    private MultipartFile createMockMultipartFile(byte[] content) {
        return new MockMultipartFile("file", "test.txt", "text/plain", content);
    }

    @Test
    void shouldReturnPersonByAccountingId() {
        // Given
        var accountingId = "ACC123";
        var expectedPerson = new Person();
        expectedPerson.setAccountingIds(Set.of(accountingId));

        when(personRepository.findApprovedPersonByAccountingId(accountingId))
            .thenReturn(Optional.of(expectedPerson));

        // When
        var actualPerson = personService.findPersonByAccountingId(accountingId);

        // Then
        assertEquals(expectedPerson, actualPerson);
    }

    @Test
    void shouldNotThrowNotFoundExceptionWhenAccountingIdIsNotFound() {
        // Given
        var accountingId = "MISSING_ID";
        when(personRepository.findApprovedPersonByAccountingId(accountingId))
            .thenReturn(Optional.empty());

        // When / Then
        assertDoesNotThrow(() ->
            personService.findPersonByAccountingId(accountingId)
        );
    }

    @Test
    void shouldRemoveProfilePhotoWhenImageExists() {
        // given
        var personId = 1;
        var profilePhoto = new ProfilePhotoOrLogo();
        profilePhoto.setImageServerName("photo.jpg");
        profilePhoto.setTopOffset(10);
        profilePhoto.setLeftOffset(10);
        profilePhoto.setHeight(100);
        profilePhoto.setWidth(100);

        var person = new Person();
        person.setId(personId);
        person.setProfilePhoto(profilePhoto);

        when(personRepository.findById(personId)).thenReturn(Optional.of(person));

        // when
        personService.removePersonProfileImage(personId);

        // then
        verify(fileService).delete("photo.jpg");
        assertNull(profilePhoto.getImageServerName());
        assertNull(profilePhoto.getTopOffset());
        assertNull(profilePhoto.getLeftOffset());
        assertNull(profilePhoto.getHeight());
        assertNull(profilePhoto.getWidth());
        verify(personRepository).save(person);
    }

    @Test
    void shouldDoNothingWhenNoProfilePhotoExists() {
        // given
        var personId = 1;
        var person = new Person();
        person.setId(personId);
        person.setProfilePhoto(null); // no photo

        when(personRepository.findById(personId)).thenReturn(Optional.of(person));

        // when
        personService.removePersonProfileImage(personId);

        // then
        verifyNoInteractions(fileService);
        verify(personRepository).save(person);
    }

    @Test
    void shouldSetProfileImageAndSavePerson() throws IOException {
        // given
        var personId = 1;
        var mockFile = createMockMultipartFile();
        var profilePhotoDTO = new ProfilePhotoOrLogoDTO(10, 20, 100, 150, "", mockFile);
        var person = new Person();
        person.setId(personId);

        when(personRepository.findById(personId)).thenReturn(Optional.of(person));
        when(fileService.store(any(), anyString())).thenReturn("stored-file.jpg");

        try (MockedStatic<ImageUtil> imageUtil = mockStatic(ImageUtil.class)) {
            imageUtil.when(() -> ImageUtil.isMIMETypeInvalid(mockFile, false)).thenReturn(false);

            // when
            var result = personService.setPersonProfileImage(personId, profilePhotoDTO);

            // then
            assertEquals("stored-file.jpg", result);
            assertNotNull(person.getProfilePhoto());
            assertEquals(20, person.getProfilePhoto().getTopOffset());
            assertEquals(10, person.getProfilePhoto().getLeftOffset());
            assertEquals(150, person.getProfilePhoto().getHeight());
            assertEquals(100, person.getProfilePhoto().getWidth());
            assertEquals("stored-file.jpg", person.getProfilePhoto().getImageServerName());

            verify(fileService).store(eq(mockFile), anyString());
            verify(personRepository).save(person);
        }
    }

    @Test
    void shouldDeleteOldImageWhenNewOneIsUploaded() throws IOException {
        // given
        var personId = 1;
        var mockFile = createMockMultipartFile();
        var dto = new ProfilePhotoOrLogoDTO(1, 2, 3, 4, "", mockFile);
        var existingPhoto = new ProfilePhotoOrLogo();
        existingPhoto.setImageServerName("old-image.jpg");

        var person = new Person();
        person.setId(personId);
        person.setProfilePhoto(existingPhoto);

        when(personRepository.findById(personId)).thenReturn(Optional.of(person));
        when(fileService.store(any(), anyString())).thenReturn("new-image.jpg");

        try (MockedStatic<ImageUtil> imageUtil = mockStatic(ImageUtil.class)) {
            imageUtil.when(() -> ImageUtil.isMIMETypeInvalid(mockFile, false)).thenReturn(false);

            // when
            var result = personService.setPersonProfileImage(personId, dto);

            // then
            assertEquals("new-image.jpg", result);
            verify(fileService).delete("old-image.jpg");
            verify(fileService).store(eq(mockFile), anyString());
            verify(personRepository).save(person);
        }
    }

    @Test
    void shouldNotDeleteOrStoreFileWhenFileIsEmpty() throws IOException {
        // given
        var personId = 1;
        var mockFile = createMockMultipartFile(new byte[0]); // empty file
        var dto = new ProfilePhotoOrLogoDTO(5, 6, 7, 8, "", mockFile);
        var existingPhoto = new ProfilePhotoOrLogo();
        existingPhoto.setImageServerName("unchanged.jpg");

        var person = new Person();
        person.setId(personId);
        person.setProfilePhoto(existingPhoto);

        when(personRepository.findById(personId)).thenReturn(Optional.of(person));

        try (MockedStatic<ImageUtil> imageUtil = mockStatic(ImageUtil.class)) {
            imageUtil.when(() -> ImageUtil.isMIMETypeInvalid(mockFile, false)).thenReturn(false);

            // when
            var result = personService.setPersonProfileImage(personId, dto);

            // then
            assertEquals("unchanged.jpg", result);
            assertEquals(6, existingPhoto.getTopOffset());
            assertEquals(5, existingPhoto.getLeftOffset());
            assertEquals(8, existingPhoto.getHeight());
            assertEquals(7, existingPhoto.getWidth());

            verify(fileService, never()).delete(any());
            verify(fileService, never()).store(any(), anyString());
            verify(personRepository).save(person);
        }
    }

    @Test
    void testFindPersonsByLRUHarvest() {
        // Given
        var pageable = PageRequest.of(0, 10);
        var mockPeople = List.of(new Person(), new Person());
        var mockPage = new PageImpl<>(mockPeople, pageable, mockPeople.size());

        when(personRepository.findPersonsByLRUHarvest(pageable)).thenReturn(mockPage);

        // When
        Page<Person> result = personService.findPersonsByLRUHarvest(pageable);

        // Then
        assertNotNull(result);
        assertEquals(2, result.getContent().size());
        assertEquals(mockPage, result);
        verify(personRepository, times(1)).findPersonsByLRUHarvest(pageable);
    }

    @Test
    void shouldReturnRawPerson() {
        // Given
        var entityId = 123;
        var expected = new Person();
        expected.setId(entityId);
        when(personRepository.findRaw(entityId)).thenReturn(Optional.of(expected));

        // When
        var actual = personService.findRaw(entityId);

        // Then
        assertEquals(expected, actual);
        verify(personRepository).findRaw(entityId);
    }

    @Test
    void shouldThrowsNotFoundExceptionWhenPersonDoesNotExist() {
        // Given
        var entityId = 123;
        when(personRepository.findRaw(entityId)).thenReturn(Optional.empty());

        // When & Then
        var exception = assertThrows(NotFoundException.class,
            () -> personService.findRaw(entityId));

        assertEquals("Person with given ID does not exist.", exception.getMessage());
        verify(personRepository).findRaw(entityId);
    }

    @Test
    void shouldReturnEmptyWithNullIdentifier() {
        // When
        var result = personService.findPersonByIdentifier(null);

        // Then
        assertThat(result).isEmpty();
        verifyNoInteractions(personRepository);
    }

    @Test
    void shouldReturnEmptyWithBlankIdentifier() {
        // When
        var result = personService.findPersonByIdentifier("   ");

        // Then
        assertThat(result).isEmpty();
        verifyNoInteractions(personRepository);
    }

    @Test
    void shouldReturnPersonWithValidIdentifier() {
        // Given
        var identifier = "ORCID-1234";
        var person = new Person();
        when(personRepository.findPersonForIdentifier(identifier)).thenReturn(Optional.of(person));

        // When
        var result = personService.findPersonByIdentifier(identifier);

        // Then
        assertThat(result).contains(person);
        verify(personRepository).findPersonForIdentifier(identifier);
    }

    @Test
    void shouldReturnEmptyWithNonExistingIdentifier() {
        // Given
        var identifier = "SCOPUS-5678";
        when(personRepository.findPersonForIdentifier(identifier)).thenReturn(Optional.empty());

        // When
        var result = personService.findPersonByIdentifier(identifier);

        // Then
        assertThat(result).isEmpty();
        verify(personRepository).findPersonForIdentifier(identifier);
    }

    @Test
    void shouldAddPersonOtherNameWhenPersonExists() {
        // Given
        var personId = 123;
        var personNameDTO = new PersonNameDTO(null, "John", "Middle", "Doe",
            new FlexibleDateDTO(2020, 1, 1, null), new FlexibleDateDTO(2023, 12, 31, null),
            PersonNameType.PRESENTED_NAME);

        var existingPerson = new Person();
        existingPerson.setId(personId);
        existingPerson.setName(new PersonName());
        existingPerson.setPersonalInfo(new PersonalInfo());
        existingPerson.setOtherNames(new HashSet<>());
        existingPerson.setApproveStatus(ApproveStatus.APPROVED);

        when(personRepository.findApprovedByIdWithOtherNames(personId)).thenReturn(
            Optional.of(existingPerson));
        when(personRepository.save(any(Person.class))).thenAnswer(
            invocation -> invocation.getArgument(0));

        // When
        personService.addPersonOtherName(personNameDTO, personId);

        // Then
        verify(personRepository).findApprovedByIdWithOtherNames(personId);
        verify(personRepository, atLeastOnce()).save(existingPerson);

        assertEquals(1, existingPerson.getOtherNames().size());
        var addedName = existingPerson.getOtherNames().iterator().next();
        assertEquals("John", addedName.getFirstname());
        assertEquals("Middle", addedName.getOtherName());
        assertEquals("Doe", addedName.getLastname());
        assertEquals(LocalDate.of(2020, 1, 1), FlexibleDate.toLocalDate(addedName.getDateFrom()));
        assertEquals(LocalDate.of(2023, 12, 31), FlexibleDate.toLocalDate(addedName.getDateTo()));
    }

    @Test
    void shouldAddPersonOtherNameWhenPersonNotApproved() {
        // Given
        var personId = 123;
        var personNameDTO =
            new PersonNameDTO(null, "Jane", null, "Smith", null, null, PersonNameType.FULL_NAME);

        var existingPerson = new Person() {{
            setName(new PersonName());
            setPersonalInfo(new PersonalInfo());
        }};
        existingPerson.setId(personId);
        existingPerson.setOtherNames(new HashSet<>());
        existingPerson.setApproveStatus(ApproveStatus.REQUESTED); // Not approved

        when(personRepository.findApprovedByIdWithOtherNames(personId)).thenReturn(
            Optional.of(existingPerson));
        when(personRepository.save(any(Person.class))).thenAnswer(
            invocation -> invocation.getArgument(0));

        // When
        personService.addPersonOtherName(personNameDTO, personId);

        // Then
        verify(personRepository, atLeastOnce()).findApprovedByIdWithOtherNames(personId);
        verify(personRepository, atLeastOnce()).save(any());

        assertEquals(1, existingPerson.getOtherNames().size());
        var addedName = existingPerson.getOtherNames().iterator().next();
        assertEquals("Jane", addedName.getFirstname());
        assertNull(addedName.getOtherName());
        assertEquals("Smith", addedName.getLastname());
        assertNull(addedName.getDateFrom());
        assertNull(addedName.getDateTo());
    }

    @Test
    void shouldAddMultipleOtherNamesToExistingSet() {
        // Given
        var personId = 123;
        var personNameDTO =
            new PersonNameDTO(null, "New", "Name", "User", null, null, PersonNameType.DISPLAY_NAME);

        // Existing person with some other names already
        var existingPerson = new Person();
        existingPerson.setId(personId);
        existingPerson.setName(new PersonName());
        existingPerson.setPersonalInfo(new PersonalInfo());
        var existingOtherNames = new HashSet<PersonName>();
        existingOtherNames.add(
            new PersonName("Existing", "Old", "Name", null, null, PersonNameType.DISPLAY_NAME));
        existingPerson.setOtherNames(existingOtherNames);
        existingPerson.setApproveStatus(ApproveStatus.APPROVED);

        when(personRepository.findApprovedByIdWithOtherNames(personId)).thenReturn(
            Optional.of(existingPerson));
        when(personRepository.save(any(Person.class))).thenAnswer(
            invocation -> invocation.getArgument(0));

        // When
        personService.addPersonOtherName(personNameDTO, personId);

        // Then
        verify(personRepository).findApprovedByIdWithOtherNames(personId);
        verify(personRepository, atLeastOnce()).save(existingPerson);

        assertEquals(2, existingPerson.getOtherNames().size());
        assertTrue(existingPerson.getOtherNames().stream()
            .anyMatch(
                name -> "New".equals(name.getFirstname()) && "User".equals(name.getLastname())));
        assertTrue(existingPerson.getOtherNames().stream()
            .anyMatch(name -> "Existing".equals(name.getFirstname()) &&
                "Name".equals(name.getLastname())));
    }

    @Test
    void shouldHandleNullOtherNamesSet() {
        // Given
        var personId = 123;
        var personNameDTO = new PersonNameDTO(null, "Test", null, "User", null, null,
            PersonNameType.PRESENTED_NAME);

        var existingPerson = new Person();
        existingPerson.setId(personId);
        existingPerson.setName(new PersonName());
        existingPerson.setPersonalInfo(new PersonalInfo());
        existingPerson.setApproveStatus(ApproveStatus.APPROVED);

        when(personRepository.findApprovedByIdWithOtherNames(personId)).thenReturn(
            Optional.of(existingPerson));
        when(personRepository.save(any(Person.class))).thenAnswer(
            invocation -> invocation.getArgument(0));

        // When
        personService.addPersonOtherName(personNameDTO, personId);

        // Then
        verify(personRepository).findApprovedByIdWithOtherNames(personId);
        verify(personRepository, atLeastOnce()).save(existingPerson);

        assertNotNull(existingPerson.getOtherNames());
        assertEquals(1, existingPerson.getOtherNames().size());
        var addedName = existingPerson.getOtherNames().iterator().next();
        assertEquals("Test", addedName.getFirstname());
        assertEquals("User", addedName.getLastname());
    }

    @Test
    void shouldNotUpdateNamesWhenPersonNotFound() {
        // Given
        var personId = 999;
        var personNameDTO =
            new PersonNameDTO(null, "John", null, "Doe", null, null, PersonNameType.FULL_NAME);

        when(personRepository.findApprovedByIdWithOtherNames(personId)).thenReturn(
            Optional.empty());

        // When & Then
        personService.addPersonOtherName(personNameDTO, personId);

        verify(personRepository).findApprovedByIdWithOtherNames(personId);
        verify(personRepository, never()).save(any());
    }

    @Test
    void shouldHandleNullDatesInPersonNameDTO() {
        // Given
        var personId = 123;
        var personNameDTO =
            new PersonNameDTO(null, "First", null, "Last", null, null, PersonNameType.FULL_NAME);

        var existingPerson = new Person();
        existingPerson.setId(personId);
        existingPerson.setName(new PersonName());
        existingPerson.setPersonalInfo(new PersonalInfo());
        existingPerson.setOtherNames(new HashSet<>());
        existingPerson.setApproveStatus(ApproveStatus.APPROVED);

        when(personRepository.findApprovedByIdWithOtherNames(personId)).thenReturn(
            Optional.of(existingPerson));
        when(personRepository.save(any(Person.class))).thenAnswer(
            invocation -> invocation.getArgument(0));

        // When
        personService.addPersonOtherName(personNameDTO, personId);

        // Then
        verify(personRepository).findApprovedByIdWithOtherNames(personId);
        verify(personRepository, atLeastOnce()).save(existingPerson);

        assertEquals(1, existingPerson.getOtherNames().size());
        var addedName = existingPerson.getOtherNames().iterator().next();
        assertEquals("First", addedName.getFirstname());
        assertEquals("Last", addedName.getLastname());
        assertNull(addedName.getDateFrom());
        assertNull(addedName.getDateTo());
    }

    @Test
    public void shouldReturnTrueWhenPersonHasContributions() {
        // Given
        Integer personId = 1;
        when(documentPublicationIndexRepository.countDocumentsWithAuthorInAnyRole(personId))
            .thenReturn(5L); // More than 0 contributions

        // When
        boolean result = personService.personHasContributions(personId);

        // Then
        assertTrue(result);
        verify(documentPublicationIndexRepository).countDocumentsWithAuthorInAnyRole(personId);
    }

    @Test
    public void shouldReturnFalseWhenPersonHasNoContributions() {
        // Given
        Integer personId = 2;
        when(documentPublicationIndexRepository.countDocumentsWithAuthorInAnyRole(personId))
            .thenReturn(0L); // No contributions

        // When
        boolean result = personService.personHasContributions(personId);

        // Then
        assertFalse(result);
        verify(documentPublicationIndexRepository).countDocumentsWithAuthorInAnyRole(personId);
    }

    @Test
    public void shouldReturnFalseWhenPersonDoesNotExist() {
        // Given
        Integer nonExistentPersonId = 999;
        when(documentPublicationIndexRepository.countDocumentsWithAuthorInAnyRole(
            nonExistentPersonId))
            .thenReturn(0L);

        // When
        boolean result = personService.personHasContributions(nonExistentPersonId);

        // Then
        assertFalse(result);
        verify(documentPublicationIndexRepository).countDocumentsWithAuthorInAnyRole(
            nonExistentPersonId);
    }

    @Test
    public void shouldReturnTrueForSingleContribution() {
        // Given
        Integer personId = 3;
        when(documentPublicationIndexRepository.countDocumentsWithAuthorInAnyRole(personId))
            .thenReturn(1L);

        // When
        boolean result = personService.personHasContributions(personId);

        // Then
        assertTrue(result);
        verify(documentPublicationIndexRepository).countDocumentsWithAuthorInAnyRole(personId);
    }

    @Test
    public void shouldCallRepositoryWithCorrectPersonId() {
        // Given
        Integer personId = 123;
        when(documentPublicationIndexRepository.countDocumentsWithAuthorInAnyRole(personId))
            .thenReturn(2L);

        // When
        personService.personHasContributions(personId);

        // Then
        verify(documentPublicationIndexRepository).countDocumentsWithAuthorInAnyRole(eq(personId));
    }

    @ParameterizedTest
    @CsvSource({
        "true, 'University of Belgrade, Université de Belgrade'",
        "false, Université de Belgrade"
    })
    public void shouldReindexPersonEmploymentDetailsWhenPersonIndexExists(
        boolean includeEnglish, String expectedOtherName) {
        // Given
        Person savedPerson = new Person();
        savedPerson.setId(1);

        var employment = new Employment();
        employment.setInvolvementType(InvolvementType.EMPLOYED_AT);
        employment.setDateTo(null);

        OrganisationUnit orgUnit = new OrganisationUnit();
        orgUnit.setId(100);
        Set<MultiLingualContent> orgName = new HashSet<>();
        orgName.add(new MultiLingualContent(
            new LanguageTag() {{
                setLanguageTag(LanguageAbbreviations.SERBIAN);
            }},
            "Univerzitet u Beogradu", 1));
        orgName.add(new MultiLingualContent(
            new LanguageTag() {{
                setLanguageTag("FR");
            }},
            "Université de Belgrade", 2));
        if (includeEnglish) {
            orgName.add(new MultiLingualContent(
                new LanguageTag() {{
                    setLanguageTag(LanguageAbbreviations.ENGLISH);
                }},
                "University of Belgrade", 3));
        }
        orgUnit.setName(orgName);
        orgUnit.setNameAbbreviation(Set.of(
            new MultiLingualContent(
                new LanguageTag() {{
                    setLanguageTag(LanguageAbbreviations.SERBIAN);
                }},
                "UB", 2)
        ));
        employment.setOrganisationUnit(orgUnit);

        savedPerson.setInvolvements(Set.of(employment));

        PersonIndex personIndex = new PersonIndex();
        personIndex.setDatabaseId(1);
        personIndex.setEmploymentInstitutionsId(new ArrayList<>());
        personIndex.setEmploymentInstitutionsIdHierarchy(new ArrayList<>());

        when(personIndexRepository.findByDatabaseId(1)).thenReturn(Optional.of(personIndex));
        when(organisationUnitService.getSuperOUsHierarchyRecursive(100))
            .thenReturn(Arrays.asList(50, 25));

        // When
        personService.reindexPersonEmploymentDetails(savedPerson);

        // Then
        verify(personIndexRepository, times(1)).findByDatabaseId(1);
        verify(organisationUnitService, times(1)).getSuperOUsHierarchyRecursive(100);
        verify(personIndexRepository, times(1)).save(personIndex);

        assertThat(personIndex.getEmploymentInstitutionsId()).containsExactly(100);
        assertThat(personIndex.getEmploymentInstitutionsIdHierarchy())
            .containsExactly(100, 50, 25);
        assertThat(personIndex.getEmploymentsSr()).contains("Univerzitet u Beogradu | UB");
        assertThat(personIndex.getEmploymentsOther()).isEqualTo(expectedOtherName);
    }

    @Test
    public void shouldNotReindexWhenPersonIndexDoesNotExist() {
        // Given
        Person savedPerson = new Person();
        savedPerson.setId(1);

        when(personIndexRepository.findByDatabaseId(1)).thenReturn(Optional.empty());

        // When
        personService.reindexPersonEmploymentDetails(savedPerson);

        // Then
        verify(personIndexRepository, times(1)).findByDatabaseId(1);
        verify(personIndexRepository, never()).save(any(PersonIndex.class));
    }

    @Test
    public void shouldHandlePastEmploymentsAndClearFieldsProperly() {
        // Given
        Person savedPerson = new Person();
        savedPerson.setId(2);

        var currentEmp = new Employment();
        currentEmp.setInvolvementType(InvolvementType.EMPLOYED_AT);
        currentEmp.setDateTo(null);
        OrganisationUnit currentOrg = new OrganisationUnit();
        currentOrg.setId(200);
        var currentName = new HashSet<MultiLingualContent>();
        currentName.add(new MultiLingualContent(
            new LanguageTag() {{
                setLanguageTag(LanguageAbbreviations.SERBIAN);
            }},
            "Univerzitet u Novom Sadu", 1));
        currentName.add(new MultiLingualContent(
            new LanguageTag() {{
                setLanguageTag(LanguageAbbreviations.ENGLISH);
            }},
            "University of Novi Sad", 2));
        currentOrg.setName(currentName);
        currentEmp.setOrganisationUnit(currentOrg);

        var pastEmp = new Employment();
        pastEmp.setInvolvementType(InvolvementType.HIRED_BY);
        pastEmp.setDateTo(FlexibleDate.of(LocalDate.now().minusYears(1)));
        OrganisationUnit pastOrg = new OrganisationUnit();
        pastOrg.setId(300);
        pastEmp.setOrganisationUnit(pastOrg);

        var candidate = new Employment();
        candidate.setInvolvementType(InvolvementType.CANDIDATE);
        candidate.setDateTo(null);
        OrganisationUnit candidateOrg = new OrganisationUnit();
        candidateOrg.setId(400);
        candidate.setOrganisationUnit(candidateOrg);

        savedPerson.setInvolvements(Set.of(currentEmp, pastEmp, candidate));

        PersonIndex personIndex = new PersonIndex();
        personIndex.setDatabaseId(2);
        personIndex.setEmploymentInstitutionsId(new ArrayList<>(List.of(999)));
        personIndex.setEmploymentInstitutionsIdHierarchy(new ArrayList<>(List.of(999)));
        personIndex.setEmploymentsSr("Old employment");
        personIndex.setEmploymentsOther("Old other");

        when(personIndexRepository.findByDatabaseId(2)).thenReturn(Optional.of(personIndex));
        when(organisationUnitService.getSuperOUsHierarchyRecursive(200))
            .thenReturn(List.of(100));
        when(organisationUnitService.getSuperOUsHierarchyRecursive(400))
            .thenReturn(List.of(150));

        // When
        personService.reindexPersonEmploymentDetails(savedPerson);

        // Then
        verify(personIndexRepository, times(1)).save(personIndex);

        assertThat(personIndex.getEmploymentInstitutionsId()).doesNotContain(999);
        assertThat(personIndex.getEmploymentInstitutionsIdHierarchy()).doesNotContain(999);
        assertThat(personIndex.getEmploymentsSr()).doesNotContain("Old employment");

        assertThat(personIndex.getEmploymentInstitutionsId()).containsExactly(200);

        assertThat(personIndex.getEmploymentInstitutionsIdHierarchy())
            .contains(200, 400, 100, 150);
        assertThat(personIndex.getPastEmploymentInstitutionIds()).containsExactly(300);
        assertThat(personIndex.getEmploymentsSr()).contains("Univerzitet u Novom Sadu");
        assertThat(personIndex.getEmploymentsSrSortable()).isEqualTo(
            personIndex.getEmploymentsSr());
    }
}
