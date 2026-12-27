package rs.teslaris.dbinitialization;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import rs.teslaris.assessment.model.AssessmentMeasure;
import rs.teslaris.assessment.model.AssessmentResearchArea;
import rs.teslaris.assessment.model.AssessmentRulebook;
import rs.teslaris.assessment.model.classification.AssessmentClassification;
import rs.teslaris.assessment.model.classification.EventAssessmentClassification;
import rs.teslaris.assessment.model.classification.PrizeAssessmentClassification;
import rs.teslaris.assessment.model.classification.PublicationSeriesAssessmentClassification;
import rs.teslaris.assessment.model.indicator.DocumentIndicator;
import rs.teslaris.assessment.model.indicator.EntityIndicatorSource;
import rs.teslaris.assessment.model.indicator.EventIndicator;
import rs.teslaris.assessment.model.indicator.Indicator;
import rs.teslaris.assessment.model.indicator.IndicatorContentType;
import rs.teslaris.assessment.model.indicator.PersonIndicator;
import rs.teslaris.assessment.model.indicator.PublicationSeriesIndicator;
import rs.teslaris.assessment.repository.AssessmentMeasureRepository;
import rs.teslaris.assessment.repository.AssessmentResearchAreaRepository;
import rs.teslaris.assessment.repository.AssessmentRulebookRepository;
import rs.teslaris.assessment.repository.classification.AssessmentClassificationRepository;
import rs.teslaris.assessment.repository.classification.EventAssessmentClassificationRepository;
import rs.teslaris.assessment.repository.classification.PrizeAssessmentClassificationRepository;
import rs.teslaris.assessment.repository.classification.PublicationSeriesAssessmentClassificationRepository;
import rs.teslaris.assessment.repository.indicator.DocumentIndicatorRepository;
import rs.teslaris.assessment.repository.indicator.EventIndicatorRepository;
import rs.teslaris.assessment.repository.indicator.IndicatorRepository;
import rs.teslaris.assessment.repository.indicator.PersonIndicatorRepository;
import rs.teslaris.assessment.repository.indicator.PublicationSeriesIndicatorRepository;
import rs.teslaris.core.dto.commontypes.ExportFileType;
import rs.teslaris.core.indexmodel.EventType;
import rs.teslaris.core.model.commontypes.AccessLevel;
import rs.teslaris.core.model.commontypes.ApplicableEntityType;
import rs.teslaris.core.model.commontypes.ApproveStatus;
import rs.teslaris.core.model.commontypes.Country;
import rs.teslaris.core.model.commontypes.FlexibleDate;
import rs.teslaris.core.model.commontypes.GeoLocation;
import rs.teslaris.core.model.commontypes.Language;
import rs.teslaris.core.model.commontypes.LanguageTag;
import rs.teslaris.core.model.commontypes.MultiLingualContent;
import rs.teslaris.core.model.commontypes.RecurrenceType;
import rs.teslaris.core.model.commontypes.ResearchArea;
import rs.teslaris.core.model.commontypes.SDGoal;
import rs.teslaris.core.model.commontypes.ScheduledTaskMetadata;
import rs.teslaris.core.model.commontypes.ScheduledTaskType;
import rs.teslaris.core.model.commontypes.SdgGoalScore;
import rs.teslaris.core.model.document.AccessRights;
import rs.teslaris.core.model.document.AffiliationStatement;
import rs.teslaris.core.model.document.BookSeries;
import rs.teslaris.core.model.document.Conference;
import rs.teslaris.core.model.document.Course;
import rs.teslaris.core.model.document.DocumentContributionType;
import rs.teslaris.core.model.document.DocumentFile;
import rs.teslaris.core.model.document.DocumentFileSection;
import rs.teslaris.core.model.document.EventContributionType;
import rs.teslaris.core.model.document.EventsRelation;
import rs.teslaris.core.model.document.EventsRelationType;
import rs.teslaris.core.model.document.Exhibition;
import rs.teslaris.core.model.document.GeneticMaterial;
import rs.teslaris.core.model.document.GeneticMaterialType;
import rs.teslaris.core.model.document.IntangibleProduct;
import rs.teslaris.core.model.document.IntangibleProductType;
import rs.teslaris.core.model.document.IntellectualProperty;
import rs.teslaris.core.model.document.Journal;
import rs.teslaris.core.model.document.License;
import rs.teslaris.core.model.document.MaterialProduct;
import rs.teslaris.core.model.document.MaterialProductType;
import rs.teslaris.core.model.document.Monograph;
import rs.teslaris.core.model.document.MonographPublication;
import rs.teslaris.core.model.document.MonographPublicationType;
import rs.teslaris.core.model.document.MonographType;
import rs.teslaris.core.model.document.OtherEvent;
import rs.teslaris.core.model.document.OtherEventType;
import rs.teslaris.core.model.document.PerformanceRelatedOutput;
import rs.teslaris.core.model.document.PerformanceRelatedOutputType;
import rs.teslaris.core.model.document.PersonContribution;
import rs.teslaris.core.model.document.PersonDocumentContribution;
import rs.teslaris.core.model.document.PersonEventContribution;
import rs.teslaris.core.model.document.PersonPublicationSeriesContribution;
import rs.teslaris.core.model.document.Proceedings;
import rs.teslaris.core.model.document.PublicationSeriesContributionType;
import rs.teslaris.core.model.document.Publisher;
import rs.teslaris.core.model.document.ResourceType;
import rs.teslaris.core.model.document.Thesis;
import rs.teslaris.core.model.document.ThesisType;
import rs.teslaris.core.model.identifier.DocumentIdentifier;
import rs.teslaris.core.model.identifier.EventIdentifier;
import rs.teslaris.core.model.identifier.Identifier;
import rs.teslaris.core.model.identifier.OrganisationUnitIdentifier;
import rs.teslaris.core.model.identifier.PersonIdentifier;
import rs.teslaris.core.model.identifier.PublicationSeriesIdentifier;
import rs.teslaris.core.model.institution.Commission;
import rs.teslaris.core.model.institution.OrganisationUnit;
import rs.teslaris.core.model.person.Contact;
import rs.teslaris.core.model.person.DegreeType;
import rs.teslaris.core.model.person.Education;
import rs.teslaris.core.model.person.EducationStatus;
import rs.teslaris.core.model.person.Employment;
import rs.teslaris.core.model.person.EmploymentPosition;
import rs.teslaris.core.model.person.EmploymentPositionHierarchy;
import rs.teslaris.core.model.person.ExpertiseOrSkill;
import rs.teslaris.core.model.person.InvolvementType;
import rs.teslaris.core.model.person.LanguageKnowledge;
import rs.teslaris.core.model.person.LanguageLevel;
import rs.teslaris.core.model.person.Membership;
import rs.teslaris.core.model.person.MembershipType;
import rs.teslaris.core.model.person.Person;
import rs.teslaris.core.model.person.PersonName;
import rs.teslaris.core.model.person.PersonNameType;
import rs.teslaris.core.model.person.PersonalInfo;
import rs.teslaris.core.model.person.PostalAddress;
import rs.teslaris.core.model.person.Prize;
import rs.teslaris.core.model.person.PrizeType;
import rs.teslaris.core.model.person.Sex;
import rs.teslaris.core.model.user.Authority;
import rs.teslaris.core.model.user.PasswordResetToken;
import rs.teslaris.core.model.user.User;
import rs.teslaris.core.model.user.UserNotificationPeriod;
import rs.teslaris.core.repository.commontypes.CountryRepository;
import rs.teslaris.core.repository.commontypes.ScheduledTaskMetadataRepository;
import rs.teslaris.core.repository.document.BookSeriesRepository;
import rs.teslaris.core.repository.document.ConferenceRepository;
import rs.teslaris.core.repository.document.CourseRepository;
import rs.teslaris.core.repository.document.EventsRelationRepository;
import rs.teslaris.core.repository.document.ExhibitionRepository;
import rs.teslaris.core.repository.document.GeneticMaterialRepository;
import rs.teslaris.core.repository.document.IntangibleProductRepository;
import rs.teslaris.core.repository.document.IntellectualPropertyRepository;
import rs.teslaris.core.repository.document.JournalRepository;
import rs.teslaris.core.repository.document.MaterialProductRepository;
import rs.teslaris.core.repository.document.MonographPublicationRepository;
import rs.teslaris.core.repository.document.MonographRepository;
import rs.teslaris.core.repository.document.OtherEventRepository;
import rs.teslaris.core.repository.document.PerformanceRelatedOutputRepository;
import rs.teslaris.core.repository.document.PersonContributionRepository;
import rs.teslaris.core.repository.document.ProceedingsRepository;
import rs.teslaris.core.repository.document.PublisherRepository;
import rs.teslaris.core.repository.document.ThesisRepository;
import rs.teslaris.core.repository.identifier.DocumentIdentifierRepository;
import rs.teslaris.core.repository.identifier.EventIdentifierRepository;
import rs.teslaris.core.repository.identifier.IdentifierRepository;
import rs.teslaris.core.repository.identifier.OrganisationUnitIdentifierRepository;
import rs.teslaris.core.repository.identifier.PersonIdentifierRepository;
import rs.teslaris.core.repository.identifier.PublicationSeriesIdentifierRepository;
import rs.teslaris.core.repository.institution.OrganisationUnitRepository;
import rs.teslaris.core.repository.person.EmploymentPositionRepository;
import rs.teslaris.core.repository.person.PersonRepository;
import rs.teslaris.core.repository.user.PasswordResetTokenRepository;
import rs.teslaris.core.repository.user.UserRepository;
import rs.teslaris.thesislibrary.model.PageContentType;
import rs.teslaris.thesislibrary.model.PageType;
import rs.teslaris.thesislibrary.model.Promotion;
import rs.teslaris.thesislibrary.model.PublicReviewPageContent;
import rs.teslaris.thesislibrary.model.ThesisFileSection;
import rs.teslaris.thesislibrary.repository.PromotionRepository;
import rs.teslaris.thesislibrary.repository.PublicReviewPageContentRepository;

@Component
@RequiredArgsConstructor
@Transactional
public class TestingDataInitializer {

    private final UserRepository userRepository;

    private final PasswordEncoder passwordEncoder;

    private final CountryRepository countryRepository;

    private final PersonRepository personRepository;

    private final OrganisationUnitRepository organisationUnitRepository;

    private final JournalRepository journalRepository;

    private final BookSeriesRepository bookSeriesRepository;

    private final ProceedingsRepository proceedingsRepository;

    private final ConferenceRepository conferenceRepository;

    private final PublisherRepository publisherRepository;

    private final PasswordResetTokenRepository passwordResetTokenRepository;

    private final IntellectualPropertyRepository intellectualPropertyRepository;

    private final IntangibleProductRepository intangibleProductRepository;

    private final PersonContributionRepository personContributionRepository;

    private final MonographRepository monographRepository;

    private final EventsRelationRepository eventsRelationRepository;

    private final MonographPublicationRepository monographPublicationRepository;

    private final ThesisRepository thesisRepository;

    private final AssessmentMeasureRepository assessmentMeasureRepository;

    private final AssessmentRulebookRepository assessmentRulebookRepository;

    private final DocumentIndicatorRepository documentIndicatorRepository;

    private final EventAssessmentClassificationRepository eventAssessmentClassificationRepository;

    private final PublicationSeriesAssessmentClassificationRepository
        publicationSeriesAssessmentClassificationRepository;

    private final EventIndicatorRepository eventIndicatorRepository;

    private final PublicationSeriesIndicatorRepository publicationSeriesIndicatorRepository;

    private final PersonIndicatorRepository personIndicatorRepository;

    private final AssessmentClassificationRepository assessmentClassificationRepository;

    private final IndicatorRepository indicatorRepository;

    private final AssessmentResearchAreaRepository assessmentResearchAreaRepository;

    private final PromotionRepository promotionRepository;

    private final PublicReviewPageContentRepository publicReviewPageContentRepository;

    private final ScheduledTaskMetadataRepository scheduledTaskMetadataRepository;

    private final MaterialProductRepository materialProductRepository;

    private final GeneticMaterialRepository geneticMaterialRepository;

    private final PerformanceRelatedOutputRepository performanceRelatedOutputRepository;

    private final PrizeAssessmentClassificationRepository prizeAssessmentClassificationRepository;

    private final ExhibitionRepository exhibitionRepository;

    private final ProjectDataInitializer projectDataInitializer;

    private final EmploymentPositionRepository employmentPositionRepository;

    private final CourseRepository courseRepository;

    private final OtherEventRepository otherEventRepository;

    private final IdentifierRepository identifierRepository;

    private final EventIdentifierRepository eventIdentifierRepository;

    private final PersonIdentifierRepository personIdentifierRepository;

    private final DocumentIdentifierRepository documentIdentifierRepository;

    private final OrganisationUnitIdentifierRepository organisationUnitIdentifierRepository;

    private final PublicationSeriesIdentifierRepository publicationSeriesIdentifierRepository;

    private static Set<SdgGoalScore> sdgs(SdgGoalScore... goals) {
        return new HashSet<>(Set.of(goals));
    }

    public void initializeIntegrationTestingData(LanguageTag serbianTag, Language serbianLanguage,
                                                 Language englishLanguage, LanguageTag englishTag,
                                                 LanguageTag germanTag,
                                                 ResearchArea researchArea3,
                                                 Authority researcherAuthority,
                                                 Authority commissionAuthority,
                                                 Authority viceDeanForScienceAuthority,
                                                 Authority institutionalEditorAuthority,
                                                 Authority institutionalLibrarianAuthority,
                                                 Authority headOfLibraryAuthority,
                                                 Authority promotionRegistryAdminAuthority,
                                                 Commission commission5, Commission commission6,
                                                 boolean addOldIdData) {
        var country = new Country("SRB", new HashSet<>(), "");
        countryRepository.save(country);

        var postalAddress = new PostalAddress(country, new HashSet<>(),
            new HashSet<>(), new HashSet<>(), null);
        var personalInfo =
            new PersonalInfo(new FlexibleDate(
                2000, 1, 25), "Serbia", Sex.MALE,
                postalAddress, new PostalAddress(),
                new Contact("john@ftn.uns.ac.com", "021555666", null, null),
                new Contact(), new HashSet<>(), new HashSet<>());
        var person1 = new Person();

        if (addOldIdData) {
            person1.getOldIds().add(3);
        }

        person1.setName(
            new PersonName("Ivan", "Radomir", "Mrsulja", new FlexibleDate(2000, 1, 25), null,
                PersonNameType.FULL_NAME));
        person1.setApproveStatus(ApproveStatus.APPROVED);
        person1.setPersonalInfo(personalInfo);
        person1.setOrcid("0009-0008-0599-0599");
        person1.setOpenAlexId("A5070362523");
        person1.setScopusAuthorId("35795419600");
        person1.setWebOfScienceResearcherId("J-4074-2012");
        person1.setDateOfLastIndicatorHarvest(LocalDate.of(2025, 1, 1));
        personRepository.save(person1);

        var researcherUser =
            new User("author@author.com", passwordEncoder.encode("author"), "note note note",
                "Dragan", "Ivanovic", false, false, serbianTag, serbianTag,
                researcherAuthority, person1,
                null, null, UserNotificationPeriod.DAILY, true, null);
        userRepository.save(researcherUser);

        var dummyOU = new OrganisationUnit();
        dummyOU.setNameAbbreviation(
            new HashSet<>(List.of(
                new MultiLingualContent[] {new MultiLingualContent(englishTag, "FTN", 1)})));

        if (addOldIdData) {
            dummyOU.getOldIds().add(2);
        }

        dummyOU.setName(new HashSet<>(List.of(new MultiLingualContent[] {
            new MultiLingualContent(englishTag, "Faculty of Technical Sciences", 1),
            new MultiLingualContent(serbianTag, "Fakultet Tehničkih Nauka", 2)})));
        dummyOU.setApproveStatus(ApproveStatus.APPROVED);
        // A description is a blocking PTCRIS rule; without it the OU is hidden from anonymous reads.
        dummyOU.setDescription(new HashSet<>(List.of(
            new MultiLingualContent(englishTag, "Faculty of Technical Sciences in Novi Sad.", 1),
            new MultiLingualContent(serbianTag, "Fakultet tehničkih nauka u Novom Sadu.", 2))));
        dummyOU.setScopusAfid("60068801");
        dummyOU.setRor("00xa57a59");
        dummyOU.setOpenAlexId("I4401727005");
        dummyOU.setTaxNumber("RS100724720");
        dummyOU.setLocation(new GeoLocation(19.850885, 45.245688, "NOWHERE"));
        dummyOU.setContact(new Contact("office@ftn.uns.ac.com", "021555666", null, null));
        dummyOU.getAllowedThesisTypes().addAll(
            List.of(ThesisType.PHD.name(), ThesisType.PHD_ART_PROJECT.name(),
                ThesisType.MASTER.name(), ThesisType.BACHELOR.name(),
                ThesisType.BACHELOR_WITH_HONORS.name()));
        dummyOU.setIsClientInstitutionCris(true);
        dummyOU.setIsClientInstitutionDl(true);
        dummyOU.setLegalEntity(true);
        organisationUnitRepository.save(dummyOU);
        researcherUser.setOrganisationUnit(dummyOU);
        userRepository.save(researcherUser);

        var dummyJournal = new Journal();
        dummyJournal.setTitle(Set.of(new MultiLingualContent(englishTag, "Title1", 1)));
        dummyJournal.setNameAbbreviation(Set.of(new MultiLingualContent(englishTag, "ABR1", 1)));
        journalRepository.save(dummyJournal);

        var dummyOU2 = new OrganisationUnit();
        dummyOU2.setNameAbbreviation(
            new HashSet<>(List.of(
                new MultiLingualContent[] {new MultiLingualContent(englishTag, "PMF", 1)})));
        dummyOU2.setName(new HashSet<>(List.of(new MultiLingualContent[] {
            new MultiLingualContent(englishTag, "Faculty of Sciences", 1),
            new MultiLingualContent(serbianTag, "Prirodno matematicki fakultet", 2)})));
        dummyOU2.setApproveStatus(ApproveStatus.APPROVED);
        dummyOU2.setDescription(new HashSet<>(List.of(
            new MultiLingualContent(englishTag, "Faculty of Sciences in Novi Sad.", 1),
            new MultiLingualContent(serbianTag, "Prirodno-matematički fakultet u Novom Sadu.",
                2))));
        dummyOU2.setLocation(new GeoLocation(19.8502021, 45.2454147, "NOWHERE"));
        dummyOU2.setContact(new Contact("office@pmf.uns.ac.com", "021555667", null, null));
        dummyOU2.setScopusAfid("60068802");
        dummyOU2.setIsClientInstitutionDl(true);
        dummyOU2.setLegalEntity(true);
        organisationUnitRepository.save(dummyOU2);

        var conferenceEvent1 = new Conference();
        conferenceEvent1.setName(Set.of(new MultiLingualContent(serbianTag, "Konferencija", 1)));
        conferenceEvent1.setDateFrom(new FlexibleDate(2021, 3, 6));
        conferenceEvent1.setDateTo(new FlexibleDate(2021, 3, 10));
        conferenceEvent1.setSerialEvent(false);
        conferenceRepository.save(conferenceEvent1);

        var proceedings1 = new Proceedings();
        proceedings1.getTitle().add(new MultiLingualContent(englishTag, "Proceedings 1", 1));
        proceedings1.setApproveStatus(ApproveStatus.APPROVED);
        proceedings1.setEISBN("978-3-16-148410-0");
        proceedings1.setDocumentDate(new FlexibleDate(2021));
        proceedings1.setEvent(conferenceEvent1);
        proceedingsRepository.save(proceedings1);

        var proceedings2 = new Proceedings();
        proceedings2.getTitle().add(new MultiLingualContent(englishTag, "Proceedings 2", 1));
        proceedings2.setApproveStatus(ApproveStatus.REQUESTED);
        proceedings1.setDocumentDate(new FlexibleDate(2020));
        proceedings2.setEISBN("978-3-16-145410-0");
        proceedings2.setEvent(conferenceEvent1);
        proceedingsRepository.save(proceedings2);

        var publisher1 = new Publisher();
        publisher1.setName(Set.of(new MultiLingualContent(englishTag, "Name1", 1)));
        publisher1.setPlace(Set.of(new MultiLingualContent(englishTag, "Place1", 1)));
        publisher1.setCountry(country);
        publisherRepository.save(publisher1);

        var conferenceEvent2 = new Conference();
        conferenceEvent2.setName(Set.of(new MultiLingualContent(serbianTag, "Konferencija2", 1)));
        conferenceEvent2.setDateFrom(new FlexibleDate(2020, 6, 13));
        conferenceEvent2.setDateTo(new FlexibleDate(2020, 6, 19));
        conferenceEvent2.setSerialEvent(false);
        conferenceRepository.save(conferenceEvent2);

        var journal2 = new Journal();
        journal2.setTitle(Set.of(new MultiLingualContent(englishTag, "Title2", 1)));
        journal2.setNameAbbreviation(Set.of(new MultiLingualContent(englishTag, "ABR2", 1)));
        journalRepository.save(journal2);

        var bookSeries1 = new BookSeries();
        bookSeries1.setTitle(Set.of(new MultiLingualContent(englishTag, "BookSeries1", 1)));
        bookSeries1.setNameAbbreviation(Set.of(new MultiLingualContent(englishTag, "ABR1", 1)));
        bookSeriesRepository.save(bookSeries1);

        var bookSeries2 = new BookSeries();
        bookSeries2.setTitle(Set.of(new MultiLingualContent(englishTag, "BookSeries2", 1)));
        bookSeries2.setNameAbbreviation(Set.of(new MultiLingualContent(englishTag, "ABR2", 1)));
        bookSeriesRepository.save(bookSeries2);

        var passwordResetRequest = new PasswordResetToken("TOKEN", researcherUser);
        passwordResetTokenRepository.save(passwordResetRequest);

        var person2 = new Person();
        var postalAddress2 = new PostalAddress(country, new HashSet<>(),
            new HashSet<>(), new HashSet<>(), null);
        var personalInfo2 =
            new PersonalInfo(new FlexibleDate(2000, 1, 31), "Germany", Sex.MALE,
                postalAddress2, new PostalAddress(),
                new Contact("joakim@email.com", "021555769", null, null), new Contact(),
                new HashSet<>(), new HashSet<>());
        person2.setApproveStatus(ApproveStatus.APPROVED);
        person2.setPersonalInfo(personalInfo2);
        person2.setName(
            new PersonName("Schöpfel", "", "Joachim", new FlexibleDate(2000, 1, 31), null,
                PersonNameType.FULL_NAME));
        person2.setScopusAuthorId("14619562900");
        person2.setOrcid("0000-0002-8096-5149");
        person2.setDateOfLastIndicatorHarvest(LocalDate.of(2025, 2, 1));
        personRepository.save(person2);

        var intangibleProduct = new IntangibleProduct();
        intangibleProduct.setTitle(Set.of(new MultiLingualContent(englishTag,
            "TeslaRIS - Reengineering of CRIS at the University of Novi Sad", 1)));
        intangibleProduct.setInternalNumber("123456");
        intangibleProduct.setDoi("10.1109/tsmc.2014.2347265");
        intangibleProduct.setIntangibleProductType(IntangibleProductType.SOFTWARE);
        intangibleProduct.setApproveStatus(ApproveStatus.APPROVED);

        var patent = new IntellectualProperty();
        patent.setTitle(Set.of(new MultiLingualContent(englishTag, "Dummy Patent", 1)));
        patent.setApproveStatus(ApproveStatus.APPROVED);

        if (addOldIdData) {
            patent.getOldIds().add(992);
        }

        patent.setSdgs(sdgs(
            new SdgGoalScore(SDGoal.INDUSTRY_INNOVATION_AND_INFRASTRUCTURE, 0.82),
            new SdgGoalScore(SDGoal.AFFORDABLE_AND_CLEAN_ENERGY, 0.47)));
        intellectualPropertyRepository.save(patent);

        var dataset = new IntangibleProduct();
        dataset.setTitle(Set.of(new MultiLingualContent(englishTag, "Dummy Dataset", 1)));
        dataset.setApproveStatus(ApproveStatus.APPROVED);
        dataset.setDoi("10.1007/s11192-024-05076-2");
        dataset.setDocumentDate(new FlexibleDate(2020, 1));

        var datasetContribution = new PersonDocumentContribution();
        datasetContribution.setPerson(person1);
        datasetContribution.setContributionType(DocumentContributionType.AUTHOR);
        dataset.setIntangibleProductType(IntangibleProductType.DATASET);
        datasetContribution.setIsMainContributor(true);
        datasetContribution.setIsCorrespondingContributor(false);
        datasetContribution.setOrderNumber(1);
        datasetContribution.setDocument(dataset);
        datasetContribution.setApproveStatus(ApproveStatus.APPROVED);
        datasetContribution.setAffiliationStatement(
            new AffiliationStatement(new HashSet<>(), new PersonName(),
                new PostalAddress(country, new HashSet<>(), new HashSet<>(), new HashSet<>(), null),
                new Contact("", "", "", "")));

        dataset.setContributors(Set.of(datasetContribution));
        dataset.setSdgs(sdgs(
            new SdgGoalScore(SDGoal.INDUSTRY_INNOVATION_AND_INFRASTRUCTURE, 0.64)));
        intangibleProductRepository.save(dataset);

        var sci2zero = new OrganisationUnit();
        sci2zero.setNameAbbreviation(
            new HashSet<>(List.of(
                new MultiLingualContent[] {new MultiLingualContent(englishTag, "Sci2zero", 1)})));
        sci2zero.setName(new HashSet<>(List.of(new MultiLingualContent[] {
            new MultiLingualContent(serbianTag, "Science 2.0 Alliance", 1)})));
        sci2zero.setApproveStatus(ApproveStatus.APPROVED);
        sci2zero.setDescription(new HashSet<>(List.of(
            new MultiLingualContent(serbianTag, "Savez za nauku 2.0.", 1))));
        sci2zero.setContact(new Contact("info@sci2zero.com", "021555666", "12345", null));
        organisationUnitRepository.save(sci2zero);

        person1.getBiography()
            .add(new MultiLingualContent(englishTag, "Lorem ipsum dolor sit amet.", 1));
        person1.getBiography().add(new MultiLingualContent(serbianTag, "Srpska biografija.", 2));
        person1.getKeyword().add(new MultiLingualContent(englishTag,
            "Machine Learning\nCybersecurity\nReverse Engineering\nWeb Security", 1));
        person1.addInvolvement(
            new Employment(new FlexibleDate(2021, 10, 3), null, ApproveStatus.APPROVED,
                new HashSet<>(), InvolvementType.EMPLOYED_AT, new HashSet<>(), null,
                dummyOU, false, new HashSet<>(), new HashSet<>(),
                new HashSet<>(), new HashSet<>(), new HashSet<>(), null,
                EmploymentPosition.TEACHING_ASSISTANT,
                Set.of(new MultiLingualContent(englishTag,
                    "Courses: Digital Documents Management, Secure IntangibleProduct Development",
                    1)), null));
        person1.addInvolvement(
            new Employment(new FlexibleDate(2021, 10), null, ApproveStatus.APPROVED,
                new HashSet<>(), InvolvementType.HIRED_BY, new HashSet<>(), null,
                sci2zero, true, new HashSet<>(), new HashSet<>(),
                new HashSet<>(), new HashSet<>(), new HashSet<>(), null,
                EmploymentPosition.COLLABORATOR,
                Set.of(new MultiLingualContent(englishTag,
                    "TeslaRIS - reingeneering of CRIS at the university of Novi Sad.", 1)), null));
        person1.addInvolvement(
            new Employment(new FlexibleDate(2015, 2), new FlexibleDate(2019),
                ApproveStatus.APPROVED,
                new HashSet<>(), InvolvementType.EMPLOYED_AT, new HashSet<>(), null,
                dummyOU2, false, new HashSet<>(), new HashSet<>(),
                new HashSet<>(), new HashSet<>(), new HashSet<>(), null,
                EmploymentPosition.RESEARCHER,
                Set.of(new MultiLingualContent(englishTag, "Research Assistant", 1)), null));
        person1.addInvolvement(
            new Membership(new FlexibleDate(2021), null,
                ApproveStatus.APPROVED, new HashSet<>(), InvolvementType.MEMBER_OF, new HashSet<>(),
                null, sci2zero, false, new HashSet<>(),
                new HashSet<>(), new HashSet<>(), new HashSet<>(), new HashSet<>(), null,
                Set.of(new MultiLingualContent(englishTag,
                    "I just wanted to be around cool kids...", 1)),
                Set.of(new MultiLingualContent(englishTag,
                    "Gold member", 1)), MembershipType.ASSOCIATE_MEMBER));
        person1.addInvolvement(
            new Education(new FlexibleDate(2018, 10, 1), new FlexibleDate(2023, 9),
                ApproveStatus.APPROVED,
                new HashSet<>(), InvolvementType.STUDIED_AT, new HashSet<>(), null,
                dummyOU, false, new HashSet<>(), new HashSet<>(),
                new HashSet<>(), new HashSet<>(), new HashSet<>(), null,
                Set.of(new MultiLingualContent(englishTag, "Master in Software", 1),
                    new MultiLingualContent(englishTag, "Master inženjer softvera", 1)),
                Set.of(new MultiLingualContent(englishTag, "Msc", 1)),
                DegreeType.MASTER, EducationStatus.CONCLUDED,
                new HashSet<>(),
                Set.of(new MultiLingualContent(englishTag, "Summa cum laude", 1)),
                new HashSet<>(), null, new HashSet<>(),
                new HashSet<>()));
        person1.getExpertisesAndSkills().add(new ExpertiseOrSkill(
            Set.of(new MultiLingualContent(englishTag, "Cybersecurity", 1)),
            Set.of(new MultiLingualContent(englishTag,
                "Proficiency in web exploitation and reverse engineering.", 1)),
            Set.of(
                new DocumentFile("ISACA Cybersecurity Fundamentals - Certificate.pdf", "1111.pdf",
                    new HashSet<>(), "application/pdf", 200L, ResourceType.SUPPLEMENT,
                    AccessRights.RESTRICTED_ACCESS, License.BY_NC, ApproveStatus.APPROVED, true,
                    LocalDateTime.now(),
                    false, false, null, null, person1, false)),
            Set.of(new MultiLingualContent(englishTag,
                "Web exploitation\nReverse engineering", 1)),
            new HashSet<>(), false, person1));
        person1.getExpertisesAndSkills().add(new ExpertiseOrSkill(
            Set.of(new MultiLingualContent(englishTag, "CERIF-based systems", 1)),
            Set.of(new MultiLingualContent(englishTag,
                "Contributing to VIVO, Vitro and TeslaRIS current research information systems.",
                1)),
            new HashSet<>(),
            Set.of(new MultiLingualContent(englishTag,
                "VIVO\nVitro\nTeslaRIS", 1)),
            new HashSet<>(), false, person1));
        var serbianKnowledge = new LanguageKnowledge();
        serbianKnowledge.setPerson(person1);
        serbianKnowledge.setName(
            new HashSet<>(List.of(new MultiLingualContent(englishTag, "Serbian", 1))));
        serbianKnowledge.setLanguage(serbianLanguage);
        serbianKnowledge.setMotherTongue(true);
        serbianKnowledge.setReading(LanguageLevel.C2);
        serbianKnowledge.setWriting(LanguageLevel.C2);
        serbianKnowledge.setSpeaking(LanguageLevel.C2);
        serbianKnowledge.setListening(LanguageLevel.C2);
        serbianKnowledge.setAcademicReview(LanguageLevel.C2);
        serbianKnowledge.setAcademicWriting(LanguageLevel.C2);
        serbianKnowledge.setOverall(LanguageLevel.C2);
        person1.getExpertisesAndSkills().add(serbianKnowledge);

        var englishKnowledge = new LanguageKnowledge();
        englishKnowledge.setPerson(person1);
        englishKnowledge.setName(
            new HashSet<>(List.of(new MultiLingualContent(englishTag, "English", 1))));
        englishKnowledge.setLanguage(englishLanguage);
        englishKnowledge.setMotherTongue(false);
        englishKnowledge.setReading(LanguageLevel.C1);
        englishKnowledge.setWriting(LanguageLevel.B2);
        englishKnowledge.setSpeaking(LanguageLevel.B2);
        englishKnowledge.setListening(LanguageLevel.C1);
        englishKnowledge.setAcademicWriting(LanguageLevel.B1);
        englishKnowledge.setOverall(LanguageLevel.B2);
        person1.getExpertisesAndSkills().add(englishKnowledge);

        person1.getPrizes().add(new Prize(
            Set.of(
                new MultiLingualContent(englishTag, "Serbian Cybersecurity Challenge - 1st place",
                    1)),
            Set.of(new MultiLingualContent(englishTag,
                "1st place on a national cybersecurity competition finals. The competition is conducted in 5-man teams.",
                1)),
            Set.of(new MultiLingualContent(englishTag,
                "cybersecurity\nnational competition\nfirst place\nteams",
                1)),
            Set.of(new DocumentFile("1st place certificate.pdf", "2222.pdf",
                new HashSet<>(), "application/pdf", 127L, ResourceType.SUPPLEMENT,
                AccessRights.OPEN_ACCESS, License.BY_NC, ApproveStatus.APPROVED, true,
                LocalDateTime.now(), false, false, null, null, person1, false)),
            new FlexibleDate(2023, 4, 17), null, person1, PrizeType.AWARD, new HashSet<>(), true));
        person1.setSdgs(sdgs(
            new SdgGoalScore(SDGoal.INDUSTRY_INNOVATION_AND_INFRASTRUCTURE, 0.71),
            new SdgGoalScore(SDGoal.QUALITY_EDUCATION, 0.55),
            new SdgGoalScore(SDGoal.PEACE_JUSTICE_AND_STRONG_INSTITUTIONS, null)));
        personRepository.save(person1);

        country.getName().add(new MultiLingualContent(serbianTag, "Srbija", 1));
        var country2 = new Country("MNE",
            new HashSet<>(List.of(new MultiLingualContent(serbianTag, "Crna Gora", 1))),
            "crna gora");
        countryRepository.saveAll(List.of(country, country2));

        datasetContribution.getAffiliationStatement().setDisplayPersonName(
            new PersonName("Ivan", "R.", "M.", new FlexibleDate(2000, 1, 31), null,
                PersonNameType.DISPLAY_NAME));
        personContributionRepository.save(datasetContribution);

        var intangibleProductContribution = new PersonDocumentContribution();
        intangibleProductContribution.setPerson(person1);
        intangibleProductContribution.setContributionType(DocumentContributionType.AUTHOR);
        intangibleProductContribution.setIsMainContributor(true);
        intangibleProductContribution.setIsCorrespondingContributor(false);
        intangibleProductContribution.setOrderNumber(1);
        intangibleProductContribution.setDocument(dataset);
        intangibleProductContribution.setApproveStatus(ApproveStatus.APPROVED);
        intangibleProductContribution.getInstitutions().add(dummyOU);
        intangibleProductContribution.setAffiliationStatement(
            new AffiliationStatement(new HashSet<>(), new PersonName(),
                new PostalAddress(country, new HashSet<>(), new HashSet<>(), new HashSet<>(), null),
                new Contact("", "", "", "")));
        intangibleProductContribution.getAffiliationStatement().setDisplayPersonName(
            new PersonName("Ivan", "", "M.", new FlexibleDate(2000, 1, 31), null,
                PersonNameType.DISPLAY_NAME));
        personContributionRepository.save(intangibleProductContribution);

        dummyOU.getResearchAreas().add(researchArea3);
        organisationUnitRepository.save(dummyOU);

        var monograph1 = new Monograph();
        monograph1.setApproveStatus(ApproveStatus.APPROVED);
        monograph1.setTitle(
            Set.of(new MultiLingualContent(serbianTag, "Monografija 1", 1)));
        monograph1.setMonographType(MonographType.EDITED_BOOK);
        var monographContribution = new PersonDocumentContribution();
        monographContribution.setPerson(person2);
        monographContribution.setContributionType(DocumentContributionType.AUTHOR);
        monographContribution.setIsMainContributor(true);
        monographContribution.setIsCorrespondingContributor(false);
        monographContribution.setOrderNumber(1);
        monographContribution.setDocument(monograph1);
        monographContribution.setApproveStatus(ApproveStatus.APPROVED);
        monographContribution.setAffiliationStatement(
            new AffiliationStatement(new HashSet<>(), new PersonName(),
                new PostalAddress(country, new HashSet<>(), new HashSet<>(), new HashSet<>(), null),
                new Contact("", "", "", "")));
        monographContribution.getAffiliationStatement().setDisplayPersonName(
            new PersonName("Joachim", "N.", "S.", null, null, PersonNameType.DISPLAY_NAME));

        monograph1.getContributors().add(monographContribution);
        monograph1.setSdgs(sdgs(
            new SdgGoalScore(SDGoal.QUALITY_EDUCATION, 0.77),
            new SdgGoalScore(SDGoal.REDUCED_INEQUALITIES, 0.52)));
        monographRepository.save(monograph1);

        var monograph2 = new Monograph();
        monograph2.setApproveStatus(ApproveStatus.APPROVED);

        if (addOldIdData) {
            monograph2.getOldIds().add(990);
        }

        monograph2.setTitle(
            Set.of(new MultiLingualContent(serbianTag, "Monografija 2", 1)));
        monograph2.setMonographType(MonographType.EDITED_BOOK);
        monograph2.setDocumentDate(new FlexibleDate(2024));
        monograph2.setSdgs(new HashSet<>());
        monographRepository.save(monograph2);

        var researcherUser2 =
            new User("author2@author.com", passwordEncoder.encode("author2"), "note note note",
                "Schöpfel", "Joachim", false, false, englishTag, germanTag,
                researcherAuthority, person2,
                null, null, UserNotificationPeriod.WEEKLY, false, null);
        userRepository.save(researcherUser2);

        var person3 = new Person();
        var postalAddress3 = new PostalAddress(country, new HashSet<>(),
            new HashSet<>(), new HashSet<>(), null);
        var personalInfo3 =
            new PersonalInfo(new FlexibleDate(2000, 1, 31), "Serbia", Sex.MALE, postalAddress3,
                new PostalAddress(),
                new Contact("test@email.com", "021555769", "", ""),
                new Contact("private@email.com", "021111222", "", "067211332"),
                new HashSet<>(), new HashSet<>());
        person3.setApproveStatus(ApproveStatus.APPROVED);
        person3.setPersonalInfo(personalInfo3);
        person3.setName(
            new PersonName("Dusan", "", "Nikolic", new FlexibleDate(1976, 7, 16), null,
                PersonNameType.DISPLAY_NAME));
        person3.setScopusAuthorId("14419566900");
        personRepository.save(person3);

        var intangibleProductContribution2 = new PersonDocumentContribution();
        intangibleProductContribution2.setContributionType(DocumentContributionType.AUTHOR);
        intangibleProductContribution2.setIsMainContributor(false);
        intangibleProductContribution2.setIsCorrespondingContributor(false);
        intangibleProductContribution2.setOrderNumber(2);
        intangibleProductContribution2.setDocument(dataset);
        intangibleProductContribution2.setApproveStatus(ApproveStatus.APPROVED);
        intangibleProductContribution2.setAffiliationStatement(
            new AffiliationStatement(new HashSet<>(), new PersonName(),
                new PostalAddress(country, new HashSet<>(), new HashSet<>(), new HashSet<>(), null),
                new Contact("", "", "", "")));
        intangibleProductContribution2.getAffiliationStatement().setDisplayPersonName(
            new PersonName("Dušan", "", "N.", null, null, PersonNameType.DISPLAY_NAME));
        personContributionRepository.save(intangibleProductContribution2);

        intangibleProduct.addDocumentContribution(intangibleProductContribution);
        intangibleProduct.addDocumentContribution(intangibleProductContribution2);
        intangibleProductRepository.save(intangibleProduct);

        var person4 = new Person();
        var postalAddress4 = new PostalAddress(country, new HashSet<>(),
            new HashSet<>(), new HashSet<>(), null);
        var personalInfo4 =
            new PersonalInfo(new FlexibleDate(1976, 6, 24), "Serbia", Sex.FEMALE, postalAddress4,
                new PostalAddress(),
                new Contact("test1@email.com", "021555769", "", "065342221"),
                null, new HashSet<>(), new HashSet<>());
        person4.setApproveStatus(ApproveStatus.APPROVED);
        person4.setPersonalInfo(personalInfo4);
        person4.setName(
            new PersonName("Jovana", "", "Stankovic", new FlexibleDate(1976, 7, 16), null,
                PersonNameType.DISPLAY_NAME));
        person4.setScopusAuthorId("14419566900");
        personRepository.save(person4);

        // Nothing is ever attached to this one so that the delete endpoint has a person
        // it can actually delete. Every other seeded person is referenced by something
        // and is rejected with a reference constraint violation.
        var person5 = new Person();
        var postalAddress5 = new PostalAddress(country, new HashSet<>(),
            new HashSet<>(), new HashSet<>(), null);
        var personalInfo5 =
            new PersonalInfo(new FlexibleDate(1983, 3, 11), "Serbia", Sex.MALE, postalAddress5,
                new PostalAddress(),
                new Contact("deletable@email.com", "021555770", "", ""),
                null, new HashSet<>(), new HashSet<>());
        person5.setApproveStatus(ApproveStatus.APPROVED);
        person5.setPersonalInfo(personalInfo5);
        person5.setName(
            new PersonName("Nenad", "", "Deletic", new FlexibleDate(1983, 3, 11), null,
                PersonNameType.DISPLAY_NAME));
        personRepository.save(person5);

        var conferenceEvent3 = new Conference();
        conferenceEvent3.setName(Set.of(new MultiLingualContent(serbianTag, "Konferencija3", 1)));
        conferenceEvent3.setDateFrom(new FlexibleDate(2024, 6, 29));
        conferenceEvent3.setDateTo(new FlexibleDate(2024, 7, 3));
        conferenceEvent3.setSerialEvent(true);
        conferenceRepository.save(conferenceEvent3);

        var eventsRelation1 = new EventsRelation();
        eventsRelation1.setSource(conferenceEvent1);
        eventsRelation1.setTarget(conferenceEvent2);
        eventsRelation1.setEventsRelationType(EventsRelationType.PART_OF);
        eventsRelationRepository.save(eventsRelation1);

        var eventsRelation2 = new EventsRelation();
        eventsRelation2.setSource(conferenceEvent1);
        eventsRelation2.setTarget(conferenceEvent3);
        eventsRelation2.setEventsRelationType(EventsRelationType.BELONGS_TO_SERIES);
        eventsRelationRepository.save(eventsRelation2);

        var monographPublication1 = new MonographPublication();
        monographPublication1.setApproveStatus(ApproveStatus.APPROVED);
        monographPublication1.setDocumentDate(new FlexibleDate(2024, 3));
        monographPublication1.setMonograph(monograph1);
        monographPublication1.setMonographPublicationType(MonographPublicationType.PREFACE);
        monographPublication1.setTitle(
            Set.of(new MultiLingualContent(englishTag, "Monograph Publication 1", 1)));
        monographPublication1.setSdgs(sdgs(
            new SdgGoalScore(SDGoal.GOOD_HEALTH_AND_WELL_BEING, 0.68)));
        monographPublicationRepository.save(monographPublication1);

        var monographPublication2 = new MonographPublication();
        monographPublication2.setApproveStatus(ApproveStatus.APPROVED);
        monographPublication2.setDocumentDate(new FlexibleDate(2024, 7));
        monographPublication2.setMonograph(monograph1);
        monographPublication2.setMonographPublicationType(MonographPublicationType.CHAPTER);
        monographPublication2.setTitle(
            Set.of(new MultiLingualContent(serbianTag, "Rad u monografiji 2", 1)));

        if (addOldIdData) {
            monographPublication2.getOldIds().add(991);
        }

        monographPublicationRepository.save(monographPublication2);

        var thesis1 = new Thesis();
        thesis1.setApproveStatus(ApproveStatus.APPROVED);
        thesis1.setThesisType(ThesisType.PHD);
        thesis1.setDocumentDate(new FlexibleDate(2021, 4, 17));
        thesis1.setOrganisationUnit(dummyOU);
        thesis1.setTitle(
            Set.of(new MultiLingualContent(serbianTag, "Doktorska disertacija", 1)));
        thesis1.setLanguage(serbianLanguage);
        thesis1.setThesisDefenceDate(new FlexibleDate(2024, 1, 31));

        var thesisContribution = new PersonDocumentContribution();
        thesisContribution.setPerson(person1);
        thesisContribution.setContributionType(DocumentContributionType.AUTHOR);
        thesisContribution.setIsMainContributor(true);
        thesisContribution.setIsCorrespondingContributor(true);
        thesisContribution.setOrderNumber(1);
        thesisContribution.setDocument(thesis1);
        thesisContribution.setApproveStatus(ApproveStatus.APPROVED);
        thesisContribution.setInstitutions(Set.of(dummyOU));
        thesisContribution.setAffiliationStatement(
            new AffiliationStatement(new HashSet<>(), person1.getName(),
                new PostalAddress(country, new HashSet<>(), new HashSet<>(), new HashSet<>(),
                    "21000"), new Contact("", "", "", "")));

        thesis1.setContributors(Set.of(thesisContribution));
        thesis1.setSdgs(sdgs(
            new SdgGoalScore(SDGoal.CLIMATE_ACTION, 0.91),
            new SdgGoalScore(SDGoal.AFFORDABLE_AND_CLEAN_ENERGY, 0.63),
            new SdgGoalScore(SDGoal.SUSTAINABLE_CITIES_AND_COMMUNITIES, 0.44)));
        thesisRepository.save(thesis1);

        var thesis2 = new Thesis();
        thesis2.setApproveStatus(ApproveStatus.APPROVED);
        thesis2.setThesisType(ThesisType.MASTER);
        thesis2.setDocumentDate(new FlexibleDate(2023));
        thesis2.setOrganisationUnit(dummyOU2);
        thesis2.setTitle(
            Set.of(new MultiLingualContent(serbianTag, "Master rad", 1)));
        thesis2.setTopicAcceptanceDate(new FlexibleDate(2023, 9));
        thesis2.setSdgs(sdgs(
            new SdgGoalScore(SDGoal.CLEAN_WATER_AND_SANITATION, 0.58)));
        thesisRepository.save(thesis2);

        var conferenceEvent4 = new Conference();
        conferenceEvent4.setName(Set.of(new MultiLingualContent(englishTag, "EURO CRIS", 1)));
        conferenceEvent4.setDateFrom(new FlexibleDate(2023, 5, 12));
        conferenceEvent4.setDateTo(new FlexibleDate(2023, 5, 17));
        conferenceEvent4.setSerialEvent(false);
        conferenceRepository.save(conferenceEvent4);

        var monograph3 = new Monograph();
        monograph3.setApproveStatus(ApproveStatus.APPROVED);
        monograph3.setTitle(
            Set.of(new MultiLingualContent(englishTag, "Dummy Translation", 1)));
        monograph3.setMonographType(MonographType.TRANSLATION);
        monographRepository.save(monograph3);

        var indicator1 = new Indicator();
        indicator1.setCode("Code 1");
        indicator1.setTitle(Set.of(new MultiLingualContent(englishTag, "Indicator 1", 1)));
        indicator1.setDescription(
            Set.of(new MultiLingualContent(englishTag, "Indicator 1 description", 1)));
        indicator1.setAccessLevel(AccessLevel.OPEN);
        indicator1.setApplicableTypes(Set.of(ApplicableEntityType.ALL));
        indicator1.setContentType(IndicatorContentType.BOOL);

        var indicator2 = new Indicator();
        indicator2.setCode("Code 2");
        indicator2.setTitle(Set.of(new MultiLingualContent(englishTag, "Indicator 2", 1)));
        indicator2.setDescription(
            Set.of(new MultiLingualContent(englishTag, "Indicator 2 description", 1)));
        indicator2.setAccessLevel(AccessLevel.OPEN);

        var indicator3 = new Indicator();
        indicator3.setCode("Code 3");
        indicator3.setTitle(Set.of(new MultiLingualContent(englishTag, "Indicator 3", 1)));
        indicator3.setDescription(
            Set.of(new MultiLingualContent(englishTag, "Indicator 3 description", 1)));
        indicator3.setAccessLevel(AccessLevel.CLOSED);

        var indicator4 = new Indicator();
        indicator4.setCode("Code 4");
        indicator4.setTitle(Set.of(new MultiLingualContent(englishTag, "Indicator 4", 1)));
        indicator4.setDescription(
            Set.of(new MultiLingualContent(englishTag, "Indicator 4 description", 1)));
        indicator4.setAccessLevel(AccessLevel.ADMIN_ONLY);

        indicatorRepository.saveAll(List.of(indicator1, indicator2, indicator3, indicator4));

        var assessmentClassification1 = new AssessmentClassification();
        assessmentClassification1.setFormalDescriptionOfRule("Rule 1");
        assessmentClassification1.setCode("Code 1");
        assessmentClassification1.setTitle(
            Set.of(new MultiLingualContent(englishTag, "Assessment Classification 1", 1)));

        var assessmentClassification2 = new AssessmentClassification();
        assessmentClassification2.setFormalDescriptionOfRule("Rule 2");
        assessmentClassification2.setCode("Code 2");
        assessmentClassification2.setTitle(
            Set.of(new MultiLingualContent(englishTag, "Assessment Classification 2", 1)));

        assessmentClassificationRepository.saveAll(
            List.of(assessmentClassification1, assessmentClassification2));

        var assessmentMeasure1 = new AssessmentMeasure();
        assessmentMeasure1.setCode("Code 1");
        assessmentMeasure1.setPointRule("serbianPointsRulebook2025");
        assessmentMeasure1.setScalingRule("serbianScalingRulebook2025");
        assessmentMeasure1.setTitle(
            Set.of(new MultiLingualContent(englishTag, "Assessment Measure 1", 1)));

        var assessmentMeasure2 = new AssessmentMeasure();
        assessmentMeasure2.setCode("Code 2");
        assessmentMeasure2.setPointRule("serbianPointsRulebook2025");
        assessmentMeasure2.setScalingRule("serbianScalingRulebook2025");
        assessmentMeasure2.setTitle(
            Set.of(new MultiLingualContent(englishTag, "Assessment Measure 2", 1)));

        var assessmentMeasure3 = new AssessmentMeasure();
        assessmentMeasure3.setCode("Code 3");
        assessmentMeasure3.setPointRule("serbianPointsRulebook2025");
        assessmentMeasure3.setScalingRule("serbianScalingRulebook2025");
        assessmentMeasure3.setTitle(
            Set.of(new MultiLingualContent(englishTag, "Assessment Measure 3", 1)));

        assessmentMeasureRepository.saveAll(
            List.of(assessmentMeasure1, assessmentMeasure2, assessmentMeasure3));

        var assessmentRulebook1 = new AssessmentRulebook();
        assessmentRulebook1.setName(
            Set.of(new MultiLingualContent(englishTag, "Assessment Rulebook 1", 1),
                new MultiLingualContent(serbianTag, "Pravilnik 1", 2)));
        assessmentRulebook1.setDescription(
            Set.of(new MultiLingualContent(englishTag, "Description 1", 1),
                new MultiLingualContent(serbianTag, "Opis 1", 2)));
        assessmentRulebook1.setIssueDate(new FlexibleDate(2023, 10, 1));

        var assessmentRulebook2 = new AssessmentRulebook();
        assessmentRulebook2.setName(
            Set.of(new MultiLingualContent(englishTag, "Assessment Rulebook 2", 1),
                new MultiLingualContent(serbianTag, "Pravilnik 2", 2)));
        assessmentRulebook2.setDescription(
            Set.of(new MultiLingualContent(englishTag, "Description 2", 1),
                new MultiLingualContent(serbianTag, "Opis 2", 2)));
        assessmentRulebook2.setIssueDate(new FlexibleDate(2023, 10, 1));
        assessmentRulebook2.setAssessmentMeasures(List.of(assessmentMeasure3));
        assessmentMeasure3.setRulebook(assessmentRulebook2);

        assessmentRulebookRepository.saveAll(List.of(assessmentRulebook1, assessmentRulebook2));

        var documentIndicator1 = new DocumentIndicator();
        documentIndicator1.setTextualValue("ADMIN ACCESS INDICATOR");
        documentIndicator1.setDateFrom(new FlexibleDate(2021, 3));
        documentIndicator1.setDateTo(new FlexibleDate(2022));
        documentIndicator1.setIndicator(indicator4);
        documentIndicator1.setDocument(dataset);

        var documentIndicator2 = new DocumentIndicator();
        documentIndicator2.setTextualValue("CLOSED ACCESS INDICATOR");
        documentIndicator2.setIndicator(indicator3);
        documentIndicator2.setDocument(dataset);

        var documentIndicator3 = new DocumentIndicator();
        documentIndicator3.setTextualValue("OPEN ACCESS INDICATOR");
        documentIndicator3.setIndicator(indicator1);
        documentIndicator3.setDocument(dataset);

        var documentIndicatorToDelete = new DocumentIndicator();
        documentIndicatorToDelete.setTextualValue("OPEN ACCESS INDICATOR");
        documentIndicatorToDelete.setIndicator(indicator1);
        documentIndicatorToDelete.setDocument(dataset);

        documentIndicatorRepository.saveAll(
            List.of(documentIndicator1, documentIndicator2, documentIndicator3,
                documentIndicatorToDelete));

        documentIndicator1.getProofs().add(new DocumentFile("Proof 1", "3333.pdf",
            new HashSet<>(), "application/pdf", 127L, ResourceType.SUPPLEMENT,
            AccessRights.OPEN_ACCESS, License.BY_SA, ApproveStatus.APPROVED, true,
            LocalDateTime.now(),
            false, false, "123.pdf", null, null, false));
        documentIndicatorRepository.save(documentIndicator1);

        var eventIndicator1 = new EventIndicator();
        eventIndicator1.setTextualValue("OPEN ACCESS INDICATOR");
        eventIndicator1.setIndicator(indicator1);
        eventIndicator1.setEvent(conferenceEvent2);
        eventIndicatorRepository.save(eventIndicator1);

        var yearOnlyDocumentIndicator = new DocumentIndicator();
        yearOnlyDocumentIndicator.setTextualValue("YEAR ONLY INDICATOR");
        yearOnlyDocumentIndicator.setIndicator(indicator1);
        yearOnlyDocumentIndicator.setDocument(dataset);
        yearOnlyDocumentIndicator.setSource(EntityIndicatorSource.MANUAL);
        yearOnlyDocumentIndicator.setDateFrom(new FlexibleDate(2020));
        documentIndicatorRepository.save(yearOnlyDocumentIndicator);

        var mergeSourceEventIndicator = new EventIndicator();
        mergeSourceEventIndicator.setNumericValue(1d);
        mergeSourceEventIndicator.setIndicator(indicator2);
        mergeSourceEventIndicator.setEvent(conferenceEvent2);
        mergeSourceEventIndicator.setSource(EntityIndicatorSource.MANUAL);
        mergeSourceEventIndicator.setDateFrom(new FlexibleDate(2020, 3));

        var mergeTargetEventIndicator1 = new EventIndicator();
        mergeTargetEventIndicator1.setNumericValue(2d);
        mergeTargetEventIndicator1.setIndicator(indicator2);
        mergeTargetEventIndicator1.setEvent(conferenceEvent1);
        mergeTargetEventIndicator1.setSource(EntityIndicatorSource.MANUAL);
        mergeTargetEventIndicator1.setDateFrom(new FlexibleDate(2020, 9));

        var mergeTargetEventIndicator2 = new EventIndicator();
        mergeTargetEventIndicator2.setNumericValue(3d);
        mergeTargetEventIndicator2.setIndicator(indicator2);
        mergeTargetEventIndicator2.setEvent(conferenceEvent1);
        mergeTargetEventIndicator2.setSource(EntityIndicatorSource.MANUAL);
        mergeTargetEventIndicator2.setDateFrom(new FlexibleDate(2020, 3));

        eventIndicatorRepository.saveAll(
            List.of(mergeSourceEventIndicator, mergeTargetEventIndicator1,
                mergeTargetEventIndicator2));

        var wosIndicator = new PublicationSeriesIndicator();
        wosIndicator.setNumericValue(2.5);
        wosIndicator.setIndicator(indicatorRepository.findByCode("currentJIF"));
        wosIndicator.setPublicationSeries(journal2);
        wosIndicator.setSource(EntityIndicatorSource.WEB_OF_SCIENCE);
        wosIndicator.setCategoryIdentifier("COMPUTER SCIENCE, INFORMATION SYSTEMS");
        wosIndicator.setEdition("SCIE");
        wosIndicator.setDateFrom(new FlexibleDate(2020));
        wosIndicator.setDateTo(new FlexibleDate(2020));

        var mksIndicator = new PublicationSeriesIndicator();
        mksIndicator.setTextualValue("I kategorija");
        mksIndicator.setIndicator(indicatorRepository.findByCode("slavistiCategory"));
        mksIndicator.setPublicationSeries(journal2);
        mksIndicator.setSource(EntityIndicatorSource.MKS_SLAVISTS);
        mksIndicator.setCategoryIdentifier("I kategorija");
        mksIndicator.setDateFrom(new FlexibleDate(1966));

        var erihPlusIndicator = new PublicationSeriesIndicator();
        erihPlusIndicator.setBooleanValue(true);
        erihPlusIndicator.setIndicator(indicatorRepository.findByCode("erihPlus"));
        erihPlusIndicator.setPublicationSeries(journal2);
        erihPlusIndicator.setSource(EntityIndicatorSource.ERIH_PLUS);
        erihPlusIndicator.setDateFrom(new FlexibleDate(2023, 8, 17));

        var legacyScimagoIndicator = new PublicationSeriesIndicator();
        legacyScimagoIndicator.setNumericValue(0.5);
        legacyScimagoIndicator.setIndicator(indicatorRepository.findByCode("sjr"));
        legacyScimagoIndicator.setPublicationSeries(journal2);
        legacyScimagoIndicator.setSource(EntityIndicatorSource.SCIMAGO);
        legacyScimagoIndicator.setCategoryIdentifier("Computer Science Applications");
        legacyScimagoIndicator.setDateFrom(new FlexibleDate(2019, 1, 1));
        legacyScimagoIndicator.setDateTo(new FlexibleDate(2019, 12, 31));

        publicationSeriesIndicatorRepository.saveAll(
            List.of(wosIndicator, mksIndicator, erihPlusIndicator, legacyScimagoIndicator));

        var pastYearCitations = new PersonIndicator();
        pastYearCitations.setNumericValue(10d);
        pastYearCitations.setIndicator(indicatorRepository.findByCode("yearlyCitations"));
        pastYearCitations.setPerson(person1);
        pastYearCitations.setSource(EntityIndicatorSource.OPEN_ALEX);
        pastYearCitations.setDateFrom(new FlexibleDate(2024));
        pastYearCitations.setDateTo(new FlexibleDate(2024));

        var currentYearCitations = new PersonIndicator();
        currentYearCitations.setNumericValue(4d);
        currentYearCitations.setIndicator(indicatorRepository.findByCode("yearlyCitations"));
        currentYearCitations.setPerson(person1);
        currentYearCitations.setSource(EntityIndicatorSource.OPEN_ALEX);
        currentYearCitations.setDateFrom(new FlexibleDate(LocalDate.now().getYear()));
        currentYearCitations.setDateTo(FlexibleDate.now());

        personIndicatorRepository.saveAll(List.of(pastYearCitations, currentYearCitations));

        var eventAssessmentClassification1 = new EventAssessmentClassification();
        eventAssessmentClassification1.setEvent(conferenceEvent1);
        eventAssessmentClassification1.setEventType(EventType.CONFERENCE);
        eventAssessmentClassification1.setAssessmentClassification(assessmentClassification1);
        eventAssessmentClassification1.setClassificationYear(2023);
        eventAssessmentClassification1.setCommission(commission5);

        var eventAssessmentClassification2 = new EventAssessmentClassification();
        eventAssessmentClassification2.setEvent(conferenceEvent1);
        eventAssessmentClassification2.setEventType(EventType.CONFERENCE);
        eventAssessmentClassification2.setAssessmentClassification(assessmentClassification1);
        eventAssessmentClassification2.setCommission(commission5);
        eventAssessmentClassification2.setClassificationYear(2020);

        eventAssessmentClassificationRepository.saveAll(
            List.of(eventAssessmentClassification1, eventAssessmentClassification2));

        var publicationSeriesAssessmentClassification =
            new PublicationSeriesAssessmentClassification();
        publicationSeriesAssessmentClassification.setPublicationSeries(dummyJournal);
        publicationSeriesAssessmentClassification.setAssessmentClassification(
            assessmentClassification1);
        publicationSeriesAssessmentClassification.setClassificationYear(2020);
        publicationSeriesAssessmentClassification.setCommission(commission5);

        publicationSeriesAssessmentClassificationRepository.saveAll(
            List.of(publicationSeriesAssessmentClassification));

        var commissionUser =
            new User("commission@commission.com", passwordEncoder.encode("commission"),
                "note note note",
                "FTN", "", false, false, serbianTag, serbianTag, commissionAuthority,
                null,
                dummyOU, commission5, UserNotificationPeriod.WEEKLY, true, null);
        userRepository.save(commissionUser);

        var commissionUser2 =
            new User("commission2@commission.com", passwordEncoder.encode("commission2"),
                "note note note",
                "PMF", "", false, false, serbianTag, serbianTag, commissionAuthority,
                null,
                dummyOU2, commission6, UserNotificationPeriod.WEEKLY, true, null);
        userRepository.save(commissionUser2);

        var assessmentResearchArea = new AssessmentResearchArea();
        assessmentResearchArea.setPerson(person1);
        assessmentResearchArea.setResearchAreaCode("TECHNICAL");
        assessmentResearchAreaRepository.save(assessmentResearchArea);

        var viceDeanUser =
            new User("vicedean@vicedean.com", passwordEncoder.encode("vicedean"),
                "note note note",
                "Nikola", "Nikolic", false, false, serbianTag, serbianTag,
                viceDeanForScienceAuthority,
                null,
                dummyOU, null, UserNotificationPeriod.WEEKLY, false, null);

        var institutionalEditorUser =
            new User("editor@editor.com", passwordEncoder.encode("editor"), "note note note",
                "Nikola", "Markovic", false, false, serbianTag, serbianTag,
                institutionalEditorAuthority,
                null,
                dummyOU, null, UserNotificationPeriod.WEEKLY, true, null);

        var institutionalLibrarianUser =
            new User("librarian@librarian.com", passwordEncoder.encode("librarian"),
                "note note note",
                "Mirka", "Maric", false, false, serbianTag, serbianTag,
                institutionalLibrarianAuthority,
                null,
                dummyOU, null, UserNotificationPeriod.WEEKLY, true, null);

        var headOfLibraryUser =
            new User("head_of_library@library.com", passwordEncoder.encode("head_of_library"),
                "note note note",
                "Djordje", "Perovic", false, false, serbianTag, serbianTag,
                headOfLibraryAuthority,
                null,
                dummyOU, null, UserNotificationPeriod.MONTHLY, true, null);

        var promotionRegistryAdminUser =
            new User("promotion@registry.com", passwordEncoder.encode("promotion_registry"),
                "note note note",
                "Davor", "Kontić", false, false, serbianTag, serbianTag,
                promotionRegistryAdminAuthority,
                null,
                dummyOU, null, UserNotificationPeriod.DAILY, true, null);

        var institutionalEditorUser2 =
            new User("editor2@editor.com", passwordEncoder.encode("editor2"), "note note note",
                "Marko", "Nikolic", false, false, serbianTag, serbianTag,
                institutionalEditorAuthority,
                null,
                dummyOU2, null, UserNotificationPeriod.WEEKLY, true, null);

        userRepository.saveAll(
            List.of(viceDeanUser, institutionalEditorUser, institutionalLibrarianUser,
                headOfLibraryUser, promotionRegistryAdminUser, institutionalEditorUser2));

        var intangibleProduct2 = new IntangibleProduct();
        intangibleProduct2.setTitle(Set.of(new MultiLingualContent(englishTag,
            "CRIS UNS", 1)));
        intangibleProduct2.setInternalNumber("654321");
        intangibleProduct2.setIntangibleProductType(IntangibleProductType.SOFTWARE);
        intangibleProduct2.setApproveStatus(ApproveStatus.APPROVED);
        intangibleProduct2.setDoi("10.1038/nature.2012.9872");
        intangibleProduct2.setDocumentDate(new FlexibleDate(2012, 3, 14));

        var intangibleProductContribution3 = new PersonDocumentContribution();
        intangibleProductContribution3.setPerson(person1);
        intangibleProductContribution3.setContributionType(DocumentContributionType.AUTHOR);
        intangibleProductContribution3.setIsMainContributor(true);
        intangibleProductContribution3.setIsCorrespondingContributor(false);
        intangibleProductContribution3.setOrderNumber(1);
        intangibleProductContribution3.setDocument(dataset);
        intangibleProductContribution3.setApproveStatus(ApproveStatus.APPROVED);
        intangibleProductContribution3.getInstitutions().add(dummyOU);
        intangibleProductContribution3.setAffiliationStatement(
            new AffiliationStatement(new HashSet<>(), new PersonName(),
                new PostalAddress(country, new HashSet<>(), new HashSet<>(), new HashSet<>(), null),
                new Contact("", "", "", "")));
        intangibleProductContribution3.getAffiliationStatement().setDisplayPersonName(
            new PersonName("Ivan", "", "R. M.", new FlexibleDate(2000, 1, 31), null,
                PersonNameType.DISPLAY_NAME));
        personContributionRepository.save(intangibleProductContribution3);

        intangibleProduct2.addDocumentContribution(intangibleProductContribution3);
        intangibleProduct2.setSdgs(sdgs(
            new SdgGoalScore(SDGoal.QUALITY_EDUCATION, 0.73),
            new SdgGoalScore(SDGoal.INDUSTRY_INNOVATION_AND_INFRASTRUCTURE, 0.58),
            new SdgGoalScore(SDGoal.PARTNERSHIPS_FOR_THE_GOALS, null)));
        intangibleProductRepository.save(intangibleProduct2);

        var promotion1 = new Promotion();
        promotion1.setPromotionDate(LocalDate.of(2023, 5, 1));
        promotion1.setPromotionTime(LocalTime.NOON);
        promotion1.setPlaceOrVenue("Some place");
        promotion1.setInstitution(dummyOU);
        promotionRepository.save(promotion1);

        var thesis3 = new Thesis();
        thesis3.setApproveStatus(ApproveStatus.APPROVED);
        thesis3.setThesisType(ThesisType.PHD);
        thesis3.setDocumentDate(new FlexibleDate(2022, 5, 30));
        thesis3.setOrganisationUnit(dummyOU);
        thesis3.setTitle(
            Set.of(new MultiLingualContent(serbianTag, "Doktorska disertacija 2", 1)));
        thesis3.setLanguage(serbianLanguage);
        thesis3.setThesisDefenceDate(new FlexibleDate(2024, 3, 31));

        var thesisContribution2 = new PersonDocumentContribution();
        thesisContribution2.setPerson(person1);
        thesisContribution2.setContributionType(DocumentContributionType.AUTHOR);
        thesisContribution2.setIsMainContributor(true);
        thesisContribution2.setIsCorrespondingContributor(true);
        thesisContribution2.setOrderNumber(1);
        thesisContribution2.setDocument(thesis3);
        thesisContribution2.setApproveStatus(ApproveStatus.APPROVED);
        thesisContribution2.setInstitutions(Set.of(dummyOU));
        thesisContribution2.setAffiliationStatement(
            new AffiliationStatement(new HashSet<>(), person1.getName(),
                new PostalAddress(country, new HashSet<>(), new HashSet<>(), new HashSet<>(), null),
                new Contact("", "", "", "")));

        thesis3.setContributors(Set.of(thesisContribution2));
        thesisRepository.save(thesis3);

        var thesis4 = new Thesis();
        thesis4.setApproveStatus(ApproveStatus.APPROVED);
        thesis4.setThesisType(ThesisType.PHD);
        thesis4.setDocumentDate(new FlexibleDate(2024, 6, 19));
        thesis4.setOrganisationUnit(dummyOU);
        thesis4.setTitle(
            Set.of(
                new MultiLingualContent(serbianTag, "Jos neka test disertacija", 1)));
        thesis4.setLanguage(serbianLanguage);
        thesis4.setThesisDefenceDate(new FlexibleDate(2025));
        thesis4.setTopicAcceptanceDate(new FlexibleDate(2024));
        thesisRepository.save(thesis4);

        var yetAnotherJournal = new Journal();
        yetAnotherJournal.setTitle(
            Set.of(new MultiLingualContent(englishTag, "Yet another journal", 1)));
        yetAnotherJournal.setNameAbbreviation(
            Set.of(new MultiLingualContent(englishTag, "ABBBR1", 1)));

        var publicationSeriesContribution = new PersonPublicationSeriesContribution();
        publicationSeriesContribution.setPerson(person1);
        publicationSeriesContribution.setContributionType(
            PublicationSeriesContributionType.SCIENTIFIC_BOARD_MEMBER);
        publicationSeriesContribution.setDateFrom(new FlexibleDate(2020, 1, 12));
        publicationSeriesContribution.setOrderNumber(1);
        publicationSeriesContribution.setPublicationSeries(yetAnotherJournal);
        publicationSeriesContribution.setApproveStatus(ApproveStatus.APPROVED);
        publicationSeriesContribution.setInstitutions(Set.of(dummyOU));
        publicationSeriesContribution.setAffiliationStatement(
            new AffiliationStatement(new HashSet<>(), person1.getName(),
                new PostalAddress(country, new HashSet<>(), new HashSet<>(), new HashSet<>(), null),
                new Contact("", "", "", "")));

        yetAnotherJournal.addContribution(publicationSeriesContribution);

        var publicationSeriesContribution2 = new PersonPublicationSeriesContribution();
        publicationSeriesContribution2.setPerson(person2);
        publicationSeriesContribution2.setContributionType(
            PublicationSeriesContributionType.SCIENTIFIC_BOARD_MEMBER);
        publicationSeriesContribution2.setDateFrom(new FlexibleDate(2020, 3, 23));
        publicationSeriesContribution2.setOrderNumber(2);
        publicationSeriesContribution2.setPublicationSeries(yetAnotherJournal);
        publicationSeriesContribution2.setApproveStatus(ApproveStatus.APPROVED);
        publicationSeriesContribution2.setInstitutions(Set.of(dummyOU));
        publicationSeriesContribution2.setAffiliationStatement(
            new AffiliationStatement(new HashSet<>(), person1.getName(),
                new PostalAddress(country, new HashSet<>(), new HashSet<>(), new HashSet<>(), null),
                new Contact("", "", "", "")));

        yetAnotherJournal.addContribution(publicationSeriesContribution2);
        journalRepository.save(yetAnotherJournal);

        var thesis5 = new Thesis();
        thesis5.setApproveStatus(ApproveStatus.APPROVED);
        thesis5.setThesisType(ThesisType.PHD);
        thesis5.setDocumentDate(new FlexibleDate(2024, 7, 24));
        thesis5.setOrganisationUnit(dummyOU);
        thesis5.setTitle(
            Set.of(new MultiLingualContent(serbianTag,
                "Doktorska disertacija, zavrsen uvid, neodbranjena", 1)));
        thesis5.setLanguage(serbianLanguage);
        thesis5.getPublicReviewStartDates().add(LocalDate.of(2024, 3, 16));
        thesis5.setPublicReviewCompleted(true);

        var thesisContribution3 = new PersonDocumentContribution();
        thesisContribution3.setPerson(person2);
        thesisContribution3.setContributionType(DocumentContributionType.AUTHOR);
        thesisContribution3.setIsMainContributor(true);
        thesisContribution3.setIsCorrespondingContributor(true);
        thesisContribution3.setOrderNumber(1);
        thesisContribution3.setDocument(thesis5);
        thesisContribution3.setApproveStatus(ApproveStatus.APPROVED);
        thesisContribution3.setInstitutions(Set.of(dummyOU));
        thesisContribution3.setAffiliationStatement(
            new AffiliationStatement(new HashSet<>(),
                new PersonName(person2.getName().getFirstname(), "",
                    person2.getName().getLastname(), null, null, PersonNameType.DISPLAY_NAME),
                new PostalAddress(country, new HashSet<>(), new HashSet<>(), new HashSet<>(), null),
                new Contact("", "", "", "")));

        thesis5.getContributors().add(thesisContribution3);
        thesisRepository.save(thesis5);

        var thesis6 = new Thesis();
        thesis6.setApproveStatus(ApproveStatus.APPROVED);
        thesis6.setThesisType(ThesisType.PHD);
        thesis6.setDocumentDate(new FlexibleDate(2024, 11, 6));
        thesis6.setOrganisationUnit(dummyOU);
        thesis6.setTitle(
            Set.of(new MultiLingualContent(serbianTag,
                "Doktorska disertacija, zavrsen uvid, odbranjena", 1)));
        thesis6.setLanguage(serbianLanguage);
        thesis6.getPublicReviewStartDates().add(LocalDate.of(2024, 12, 20));
        thesis6.getPublicReviewEndDates().add(LocalDate.of(2025, 1, 20));
        thesis6.setThesisDefenceDate(new FlexibleDate(2025, 2, 20));
        thesis6.setPublicReviewCompleted(true);

        if (addOldIdData) {
            thesis6.getOldIds().add(998);
        }

        var thesisContribution4 = new PersonDocumentContribution();
        thesisContribution4.setPerson(person3);
        thesisContribution4.setContributionType(DocumentContributionType.AUTHOR);
        thesisContribution4.setIsMainContributor(true);
        thesisContribution4.setIsCorrespondingContributor(true);
        thesisContribution4.setOrderNumber(1);
        thesisContribution4.setDocument(thesis6);
        thesisContribution4.setApproveStatus(ApproveStatus.APPROVED);
        thesisContribution4.setInstitutions(Set.of(dummyOU));
        thesisContribution4.setAffiliationStatement(
            new AffiliationStatement(new HashSet<>(),
                new PersonName(person3.getName().getFirstname(), "",
                    person3.getName().getLastname(), null, null, PersonNameType.DISPLAY_NAME),
                new PostalAddress(country, new HashSet<>(), new HashSet<>(), new HashSet<>(), null),
                new Contact("", "", "", "")));

        thesis6.getContributors().add(thesisContribution4);
        thesisRepository.save(thesis6);

        var pageContent1 = new PublicReviewPageContent();
        pageContent1.setContentType(PageContentType.IMPORTANT_NOTE);
        pageContent1.setPageType(PageType.CURRENT);
        pageContent1.setThesisTypes(Set.of(ThesisType.PHD, ThesisType.PHD_ART_PROJECT));
        pageContent1.setInstitution(dummyOU);
        pageContent1.setContent(new HashSet<>(List.of(new MultiLingualContent(serbianTag,
            "Primedbe na doktorsku disertaciju dostaviti u štampanom obliku na adresu Univerzitet u Novom Sadu, Dr Zorana Đinđića 1. Anonimne primedbe se neće uzimati u razmatranje.",
            1))));

        var pageContent2 = new PublicReviewPageContent();
        pageContent2.setContentType(PageContentType.NOTE);
        pageContent2.setPageType(PageType.ARCHIVE);
        pageContent2.setThesisTypes(Set.of(ThesisType.PHD, ThesisType.PHD_ART_PROJECT));
        pageContent2.setInstitution(dummyOU);
        pageContent2.setContent(new HashSet<>(List.of(new MultiLingualContent(serbianTag,
            "Za elektronske verzije doktorskih disertacija obratiti se dr Mirjani Brković, Centralna biblioteka UNS-a, telefon 485-2040.",
            1))));

        var pageContent3 = new PublicReviewPageContent();
        pageContent3.setContentType(PageContentType.TEXT);
        pageContent3.setPageType(PageType.ALL);
        pageContent3.setThesisTypes(Set.of(ThesisType.PHD, ThesisType.PHD_ART_PROJECT));
        pageContent3.setInstitution(dummyOU);
        pageContent3.setContent(new HashSet<>(List.of(new MultiLingualContent(serbianTag,
            "Štampana verzija doktorske disertacije dostupna je u našoj biblioteci.",
            1))));

        publicReviewPageContentRepository.saveAll(
            List.of(pageContent1, pageContent2, pageContent3));

        scheduledTaskMetadataRepository.save(
            new ScheduledTaskMetadata("ID", java.time.Instant.now(),
                ScheduledTaskType.THESIS_LIBRARY_BACKUP, Map.of(
                "institutionId", 1,
                "from", LocalDate.of(2000, 1, 1).toString(),
                "to", LocalDate.now().toString(),
                "types", new ArrayList<>(List.of(ThesisType.PHD)),
                "thesisFileSections", new ArrayList<>(List.of(ThesisFileSection.PRELIMINARY_FILES,
                    DocumentFileSection.FILE_ITEMS)),
                "defended", true,
                "putOnReview", false,
                "userId", 1,
                "language", "SR",
                "metadataFormat", ExportFileType.CSV
            ), RecurrenceType.ONCE));

        var thesis7 = new Thesis();
        thesis7.setApproveStatus(ApproveStatus.APPROVED);
        thesis7.setThesisType(ThesisType.PHD);
        thesis7.setOrganisationUnit(dummyOU);
        thesis7.setTitle(
            Set.of(new MultiLingualContent(englishTag,
                "Doktorska disertacija, na uvidu, neodbranjena", 1)));
        thesis7.setLanguage(serbianLanguage);
        thesis7.getPublicReviewStartDates().add(LocalDate.now().minusDays(31));
        thesis7.setIsOnPublicReview(true);
        thesis7.setScientificArea(Set.of(new MultiLingualContent(englishTag,
            "Scientific Area For Testing", 1)));

        var thesisContribution5 = new PersonDocumentContribution();
        thesisContribution5.setPerson(person3);
        thesisContribution5.setContributionType(DocumentContributionType.AUTHOR);
        thesisContribution5.setIsMainContributor(true);
        thesisContribution5.setIsCorrespondingContributor(true);
        thesisContribution5.setOrderNumber(1);
        thesisContribution5.setDocument(thesis7);
        thesisContribution5.setApproveStatus(ApproveStatus.APPROVED);
        thesisContribution5.setInstitutions(Set.of(dummyOU));
        thesisContribution5.setAffiliationStatement(
            new AffiliationStatement(new HashSet<>(),
                new PersonName(person3.getName().getFirstname(), "",
                    person3.getName().getLastname(), null, null, PersonNameType.DISPLAY_NAME),
                new PostalAddress(country, new HashSet<>(), new HashSet<>(), new HashSet<>(), null),
                new Contact("", "", "", "")));

        thesis7.getContributors().add(thesisContribution5);
        thesisRepository.save(thesis7);

        var materialProduct = new MaterialProduct();
        materialProduct.setTitle(Set.of(new MultiLingualContent(serbianTag,
            "Most na adi", 1)));
        materialProduct.setInternalNumber("12398745");
        materialProduct.setApproveStatus(ApproveStatus.APPROVED);
        materialProduct.setDocumentDate(new FlexibleDate(2011, 7, 2));
        materialProduct.setNumberProduced(1L);
        materialProduct.setMaterialProductType(MaterialProductType.INFRASTRUCTURE_OBJECT);
        materialProductRepository.save(materialProduct);

        var geneticMaterial = new GeneticMaterial();
        geneticMaterial.setTitle(Set.of(new MultiLingualContent(serbianTag,
            "New Wheat Seed", 1)));
        geneticMaterial.setInternalNumber("WH-12345-1");
        geneticMaterial.setApproveStatus(ApproveStatus.APPROVED);
        geneticMaterial.setDocumentDate(new FlexibleDate(2025, 8));
        geneticMaterial.setGeneticMaterialType(GeneticMaterialType.STRAIN);
        geneticMaterialRepository.save(geneticMaterial);

        var prizeAssessment = new PrizeAssessmentClassification();
        prizeAssessment.setPrize(person1.getPrizes().stream().findFirst().get());
        prizeAssessment.setAssessmentClassification(
            assessmentClassification1);
        prizeAssessment.setClassificationYear(2021);
        prizeAssessment.setCommission(commission5);
        prizeAssessment.setManual(true);
        prizeAssessmentClassificationRepository.save(prizeAssessment);

        var exhibition1 = new Exhibition();
        exhibition1.setName(Set.of(new MultiLingualContent(serbianTag, "Izlozba 1", 1)));
        exhibition1.setDateFrom(new FlexibleDate(2025, 7, 1));
        exhibition1.setDateTo(new FlexibleDate(2025, 7, 7));
        exhibition1.setSerialEvent(false);
        exhibitionRepository.save(exhibition1);

        var exhibition2 = new Exhibition();
        exhibition2.setName(Set.of(new MultiLingualContent(serbianTag, "Izlozba 2", 1)));
        exhibition2.setDateFrom(new FlexibleDate(2024, 11, 15));
        exhibition2.setDateTo(new FlexibleDate(2024, 11, 17));
        exhibition2.setSerialEvent(false);
        exhibitionRepository.save(exhibition2);

        var position1 = new EmploymentPositionHierarchy();
        position1.setName(Set.of(new MultiLingualContent(serbianTag, "Position Root", 1)));
        position1.setProcessedName("ROOT");
        position1.setSchemeName("test");
        position1.setSchemeName("uns");

        var position2 = new EmploymentPositionHierarchy();
        position2.setName(Set.of(new MultiLingualContent(serbianTag, "Position Level 1", 1)));
        position2.setProcessedName("LEVEL_1");
        position2.setSchemeName("test");
        position2.setSuperEmploymentPosition(position1);
        position2.setSchemeName("uns");

        var position3 = new EmploymentPositionHierarchy();
        position3.setName(Set.of(new MultiLingualContent(serbianTag, "Position Leaf", 1)));
        position3.setProcessedName("LEAF");
        position3.setSchemeName("test");
        position3.setSuperEmploymentPosition(position2);
        position3.setSchemeName("uns");

        employmentPositionRepository.saveAll(List.of(position1, position2, position3));

        var course1 = new Course();
        course1.setName(Set.of(new MultiLingualContent(serbianTag, "Kurs 1", 1)));
        course1.setDateFrom(new FlexibleDate(2025, 2, 1));
        course1.setDateTo(new FlexibleDate(2025, 6, 17));
        course1.setSerialEvent(false);
        courseRepository.save(course1);

        var course2 = new Course();
        course2.setName(Set.of(new MultiLingualContent(serbianTag, "Kurs 2", 1)));
        course2.setDateFrom(new FlexibleDate(2024, 3, 15));
        course2.setDateTo(new FlexibleDate(2024, 3, 25));
        course2.setSerialEvent(false);
        courseRepository.save(course2);

        var otherEvent1 = new OtherEvent();
        otherEvent1.setName(Set.of(new MultiLingualContent(serbianTag, "Predavanje 1", 1)));
        otherEvent1.setDateFrom(new FlexibleDate(2021, 2, 17));
        otherEvent1.setDateTo(new FlexibleDate(2021, 2, 17));
        otherEvent1.setSerialEvent(false);
        otherEvent1.setType(OtherEventType.LECTURE);
        otherEventRepository.save(otherEvent1);

        var otherEvent2 = new OtherEvent();
        otherEvent2.setName(Set.of(new MultiLingualContent(serbianTag, "Ceremonija 1", 1)));
        otherEvent2.setDateFrom(new FlexibleDate(2023, 3, 25));
        otherEvent2.setDateTo(new FlexibleDate(2023, 4, 25));
        otherEvent2.setSerialEvent(false);
        otherEvent2.setType(OtherEventType.CEREMONY);
        otherEventRepository.save(otherEvent2);

        var boardChair = eventContribution(person1, dummyOU, country,
            EventContributionType.ORGANIZATION_BOARD_CHAIR, LocalDate.of(2021, 3, 6),
            LocalDate.of(2021, 3, 10), Set.of(), 1);
        conferenceEvent1.addContribution(boardChair);

        var reviewer = eventContribution(person2, dummyOU, country,
            EventContributionType.REVIEWER, null, null, Set.of(researchArea3), 2);
        reviewer.setNumberOfReviewsOrAssessment(12);
        conferenceEvent1.addContribution(reviewer);

        var speaker = eventContribution(person3, dummyOU, country,
            EventContributionType.SPEAKER, null, null, Set.of(), 1);
        conferenceEvent2.addContribution(speaker);

        var keynoteSpeaker = eventContribution(person1, dummyOU, country,
            EventContributionType.KEYNOTE_SPEAKER, LocalDate.of(2020, 6, 13),
            LocalDate.of(2020, 6, 19), Set.of(), 2);
        conferenceEvent2.addContribution(keynoteSpeaker);

        var teacher = eventContribution(person1, dummyOU, country,
            EventContributionType.TEACHER, LocalDate.of(2024, 10, 1), LocalDate.of(2025, 1, 31),
            Set.of(), 1);
        teacher.setLectureHoursPerWeek("2");
        teacher.setTutorialHoursPerWeek("1");
        course1.addContribution(teacher);

        var lecturer = eventContribution(person2, dummyOU, country,
            EventContributionType.INSTRUCTOR, LocalDate.of(2025, 5, 12), null, Set.of(), 1);
        lecturer.setLectureHoursPerWeek("3");
        otherEvent1.addContribution(lecturer);

        var journalEditor = publicationSeriesContribution(person3, dummyOU, country,
            PublicationSeriesContributionType.EDITOR, LocalDate.of(2019, 9, 1), null, Set.of(),
            1);
        journal2.addContribution(journalEditor);

        var bookSeriesEditor = publicationSeriesContribution(person4, dummyOU, country,
            PublicationSeriesContributionType.EDITOR, LocalDate.now().plusYears(3), null, Set.of(),
            1);
        bookSeries1.addContribution(bookSeriesEditor);

        var boardMember = publicationSeriesContribution(person2, dummyOU, country,
            PublicationSeriesContributionType.SCIENTIFIC_BOARD_MEMBER, null, null,
            Set.of(researchArea3), 1);
        bookSeries2.addContribution(boardMember);

        personContributionRepository.saveAll(
            List.of(boardChair, reviewer, speaker, keynoteSpeaker, teacher, lecturer,
                journalEditor, bookSeriesEditor, boardMember));

        var identifier1 = new Identifier();
        identifier1.setCode("Code 1");
        identifier1.setTitle(Set.of(new MultiLingualContent(englishTag, "Identifier 1", 1)));
        identifier1.setDescription(
            Set.of(new MultiLingualContent(englishTag, "Identifier 1 description", 1)));
        identifier1.setAccessLevel(AccessLevel.OPEN);
        identifier1.setApplicableTypes(Set.of(ApplicableEntityType.ALL));
        identifier1.setRegularExpression("[0-9]{5}$");

        var identifier2 = new Identifier();
        identifier2.setCode("Code 2");
        identifier2.setTitle(Set.of(new MultiLingualContent(englishTag, "Identifier 2", 1)));
        identifier2.setDescription(
            Set.of(new MultiLingualContent(englishTag, "Identifier 2 description", 1)));
        identifier2.setApplicableTypes(Set.of(ApplicableEntityType.CONFERENCE));
        identifier2.setUrlTemplate("https://test.com/{ID}");
        identifier2.setAccessLevel(AccessLevel.CLOSED);

        identifierRepository.saveAll(List.of(identifier1, identifier2));

        var eventIdentifier1 = new EventIdentifier();
        eventIdentifier1.setValue("Identifier 1 value 1");
        eventIdentifier1.setIdentifier(identifier1);
        eventIdentifier1.setEvent(conferenceEvent2);
        eventIdentifierRepository.save(eventIdentifier1);

        var eventIdentifier2 = new EventIdentifier();
        eventIdentifier2.setValue("Identifier 1 value 2");
        eventIdentifier2.setIdentifier(identifier1);
        eventIdentifier2.setEvent(conferenceEvent2);
        eventIdentifierRepository.save(eventIdentifier2);

        var personIdentifier1 = new PersonIdentifier();
        personIdentifier1.setValue("Identifier 1 value 3");
        personIdentifier1.setIdentifier(identifier1);
        personIdentifier1.setPerson(person1);
        personIdentifierRepository.save(personIdentifier1);

        var documentIdentifier1 = new DocumentIdentifier();
        documentIdentifier1.setValue("Identifier 1 value 4");
        documentIdentifier1.setIdentifier(identifier1);
        documentIdentifier1.setDocument(thesis1);
        documentIdentifierRepository.save(documentIdentifier1);

        var organisationUnitIdentifier1 = new OrganisationUnitIdentifier();
        organisationUnitIdentifier1.setValue("Identifier 1 value 5");
        organisationUnitIdentifier1.setIdentifier(identifier1);
        organisationUnitIdentifier1.setOrganisationUnit(dummyOU);
        organisationUnitIdentifierRepository.save(organisationUnitIdentifier1);

        var publicationSeriesIdentifier1 = new PublicationSeriesIdentifier();
        publicationSeriesIdentifier1.setValue("Identifier 1 value 6");
        publicationSeriesIdentifier1.setIdentifier(identifier1);
        publicationSeriesIdentifier1.setPublicationSeries(dummyJournal);
        publicationSeriesIdentifierRepository.save(publicationSeriesIdentifier1);

        var play1 = new PerformanceRelatedOutput();
        play1.setTitle(Set.of(new MultiLingualContent(serbianTag,
            "Predstava 1", 1)));
        play1.setLanguages(new HashSet<>(List.of(serbianTag)));
        play1.setApproveStatus(ApproveStatus.APPROVED);
        play1.setDocumentDate(new FlexibleDate(2003));
        play1.setType(PerformanceRelatedOutputType.ART_PERFORMANCE);
        performanceRelatedOutputRepository.save(play1);

        var dummyDocument = new Thesis();
        dummyDocument.setApproveStatus(ApproveStatus.APPROVED);
        dummyDocument.setThesisType(ThesisType.PHD);
        dummyDocument.setOrganisationUnit(dummyOU);
        dummyDocument.setTitle(
            Set.of(new MultiLingualContent(englishTag, "Dummy Document", 1)));

        thesisRepository.save(dummyDocument);

        projectDataInitializer.initializeProjectTestingData(englishTag, dummyOU, dummyOU2,
            person1, person2, dummyDocument);
    }

    private PersonEventContribution eventContribution(Person person, OrganisationUnit institution,
                                                      Country country,
                                                      EventContributionType type,
                                                      LocalDate dateFrom, LocalDate dateTo,
                                                      Set<ResearchArea> researchAreas,
                                                      int orderNumber) {
        var contribution = new PersonEventContribution();
        contribution.setContributionType(type);
        fillContribution(contribution, person, institution, country, dateFrom, dateTo,
            researchAreas, orderNumber);

        return contribution;
    }

    private PersonPublicationSeriesContribution publicationSeriesContribution(
        Person person, OrganisationUnit institution, Country country,
        PublicationSeriesContributionType type, LocalDate dateFrom, LocalDate dateTo,
        Set<ResearchArea> researchAreas, int orderNumber) {
        var contribution = new PersonPublicationSeriesContribution();
        contribution.setContributionType(type);
        fillContribution(contribution, person, institution, country, dateFrom, dateTo,
            researchAreas, orderNumber);

        return contribution;
    }

    private void fillContribution(PersonContribution contribution, Person person,
                                  OrganisationUnit institution, Country country,
                                  LocalDate dateFrom, LocalDate dateTo,
                                  Set<ResearchArea> researchAreas, int orderNumber) {
        contribution.setPerson(person);
        contribution.setDateFrom(FlexibleDate.of(dateFrom));
        contribution.setDateTo(FlexibleDate.of(dateTo));
        contribution.setResearchAreas(new HashSet<>(researchAreas));
        contribution.setOrderNumber(orderNumber);
        contribution.setApproveStatus(ApproveStatus.APPROVED);
        contribution.setInstitutions(Set.of(institution));
        contribution.setAffiliationStatement(
            new AffiliationStatement(new HashSet<>(),
                new PersonName(person.getName().getFirstname(), person.getName().getOtherName(),
                    person.getName().getLastname(), person.getName().getDateFrom(),
                    person.getName().getDateTo(), person.getName().getNameType()),
                new PostalAddress(country, new HashSet<>(), new HashSet<>(), new HashSet<>(), null),
                new Contact("", "", "", "")));
    }
}
