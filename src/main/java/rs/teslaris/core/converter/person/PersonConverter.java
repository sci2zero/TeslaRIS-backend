package rs.teslaris.core.converter.person;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;
import org.hibernate.Hibernate;
import org.jetbrains.annotations.NotNull;
import org.springframework.stereotype.Component;
import rs.teslaris.core.converter.commontypes.FlexibleDateConverter;
import rs.teslaris.core.converter.commontypes.MultilingualContentConverter;
import rs.teslaris.core.converter.commontypes.ResearchAreaConverter;
import rs.teslaris.core.converter.commontypes.SdgGoalScoreConverter;
import rs.teslaris.core.dto.commontypes.FlexibleDateDTO;
import rs.teslaris.core.dto.commontypes.MultilingualContentDTO;
import rs.teslaris.core.dto.commontypes.ResearchAreaHierarchyDTO;
import rs.teslaris.core.dto.person.ContactDTO;
import rs.teslaris.core.dto.person.ExpertiseOrSkillResponseDTO;
import rs.teslaris.core.dto.person.LanguageKnowledgeResponseDTO;
import rs.teslaris.core.dto.person.PersonNameDTO;
import rs.teslaris.core.dto.person.PersonResponseDTO;
import rs.teslaris.core.dto.person.PersonSnapshotDTO;
import rs.teslaris.core.dto.person.PersonUserResponseDTO;
import rs.teslaris.core.dto.person.PersonalInfoDTO;
import rs.teslaris.core.dto.person.PostalAddressDTO;
import rs.teslaris.core.dto.person.PrizeResponseDTO;
import rs.teslaris.core.dto.person.involvement.EducationDTO;
import rs.teslaris.core.dto.person.involvement.EmploymentDTO;
import rs.teslaris.core.dto.person.involvement.MembershipDTO;
import rs.teslaris.core.dto.user.UserResponseDTO;
import rs.teslaris.core.model.commontypes.ResearchArea;
import rs.teslaris.core.model.person.Contact;
import rs.teslaris.core.model.person.Education;
import rs.teslaris.core.model.person.Employment;
import rs.teslaris.core.model.person.ExpertiseOrSkill;
import rs.teslaris.core.model.person.InvolvementType;
import rs.teslaris.core.model.person.LanguageKnowledge;
import rs.teslaris.core.model.person.Membership;
import rs.teslaris.core.model.person.Person;
import rs.teslaris.core.model.person.PersonFieldVisibility;
import rs.teslaris.core.model.person.PersonName;
import rs.teslaris.core.model.person.PersonNameType;
import rs.teslaris.core.model.person.PostalAddress;
import rs.teslaris.core.model.person.Prize;
import rs.teslaris.core.repository.person.InvolvementRepository;
import rs.teslaris.core.repository.person.PersonFieldVisibilityRepository;
import rs.teslaris.core.util.functional.Pair;
import rs.teslaris.core.util.session.SessionUtil;

@Slf4j
@Component
public class PersonConverter {

    private static InvolvementRepository involvementRepository;

    private static PersonFieldVisibilityRepository personFieldVisibilityRepository;


    public PersonConverter(InvolvementRepository involvementRepository,
                           PersonFieldVisibilityRepository personFieldVisibilityRepository) {
        PersonConverter.involvementRepository = involvementRepository;
        PersonConverter.personFieldVisibilityRepository = personFieldVisibilityRepository;
    }

    public static PersonResponseDTO toDTO(Person person) {
        var personResponse = toUnfilteredDTO(person);

        filterSensitiveData(personResponse, person);

        return personResponse;
    }

    private static PersonResponseDTO toUnfilteredDTO(Person person) {
        var employmentIds = new ArrayList<Integer>();
        var educationIds = new ArrayList<Integer>();
        var membershipIds = new ArrayList<Integer>();
        setPersonInvolvementIds(person, employmentIds, educationIds, membershipIds);

        var expertisesOrSkills = new ArrayList<ExpertiseOrSkillResponseDTO>();
        var languageKnowledges = new ArrayList<LanguageKnowledgeResponseDTO>();
        setExpertisesAndSkills(person, expertisesOrSkills, languageKnowledges);

        var prizes = new ArrayList<PrizeResponseDTO>();
        person.getPrizes().stream()
            .sorted(Comparator.comparing(Prize::getId))
            .forEach(prize -> prizes.add(PrizeConverter.toDTO(prize)));

        return new PersonResponseDTO(
            person.getId(),
            new PersonNameDTO(person.getName().getId(), person.getName().getFirstname(),
                person.getName().getOtherName(),
                person.getName().getLastname(),
                FlexibleDateConverter.toDTO(person.getName().getDateFrom()),
                FlexibleDateConverter.toDTO(person.getName().getDateTo()),
                person.getName().getNameType()),
            getPersonOtherNamesDTO(person.getOtherNames()),
            toPersonalInfoDTO(person),
            MultilingualContentConverter.getMultilingualContentDTO(person.getBiography()),
            MultilingualContentConverter.getMultilingualContentDTO(person.getKeyword()),
            person.getApproveStatus(),
            employmentIds, educationIds, membershipIds,
            expertisesOrSkills, languageKnowledges, prizes,
            Objects.nonNull(person.getProfilePhoto()) ?
                person.getProfilePhoto().getImageServerName() : null,
            false,
            SdgGoalScoreConverter.toDTO(person.getSdgs())
        );
    }

    public static PersonSnapshotDTO toSnapshotDTO(Person person) {
        var snapshot = new PersonSnapshotDTO(toUnfilteredDTO(person));

        var employments = new ArrayList<EmploymentDTO>();
        var educations = new ArrayList<EducationDTO>();
        var memberships = new ArrayList<MembershipDTO>();

        involvementRepository.findByPersonInvolvedIdOrderById(person.getId())
            .forEach(involvement -> {
                switch (involvement) {
                    case Employment employment ->
                        employments.add(InvolvementConverter.toSnapshotDTO(employment));
                    case Membership membership ->
                        memberships.add(InvolvementConverter.toSnapshotDTO(membership));
                    case Education education ->
                        educations.add(InvolvementConverter.toSnapshotDTO(education));
                    default -> log.warn("Unsupported involvement type '{}' (ID={}), " +
                            "leaving it out of the snapshot of PERSON with ID {}.",
                        involvement.getClass().getSimpleName(), involvement.getId(),
                        person.getId());
                }
            });

        snapshot.setEmployments(employments);
        snapshot.setEducations(educations);
        snapshot.setMemberships(memberships);

        return snapshot;
    }

    public static PersonalInfoDTO toPersonalInfoDTO(Person person) {
        var professionalPostalAddress =
            getPostalAddressDTO(person.getPersonalInfo().getProfessionalPostalAddress());

        var privatePostalAddress =
            getPostalAddressDTO(person.getPersonalInfo().getPrivatePostalAddress());

        return new PersonalInfoDTO(
            FlexibleDateConverter.toDTO(person.getPersonalInfo().getBirthDate()),
            person.getPersonalInfo().getPlaceOfBrith(),
            person.getPersonalInfo().getSex(),
            professionalPostalAddress,
            privatePostalAddress,
            toContactDTO(person.getPersonalInfo().getProfessionalContact()),
            toContactDTO(person.getPersonalInfo().getPrivateContact()),
            person.getOrcid(),
            person.getScopusAuthorId(),
            person.getOpenAlexId(),
            person.getWebOfScienceResearcherId(),
            person.getNationalScienceId(),
            person.getScholarId(),
            person.getAuthenticusId(),
            person.getLattesId(),
            person.getPersonalInfo().getUris(),
            MultilingualContentConverter.getMultilingualContentDTO(
                person.getPersonalInfo().getDisplayTitle()
            ),
            researchAreaIds(person),
            person.getId(),
            researchAreaHierarchy(person)
        );
    }

    private static List<Integer> researchAreaIds(Person person) {
        if (Objects.isNull(person.getResearchAreas())) {
            return new ArrayList<>();
        }

        return person.getResearchAreas().stream().map(ResearchArea::getId).toList();
    }

    private static Set<ResearchAreaHierarchyDTO> researchAreaHierarchy(Person person) {
        if (Objects.isNull(person.getResearchAreas())) {
            return new HashSet<>();
        }

        return person.getResearchAreas().stream()
            .map(ResearchAreaConverter::toDTO)
            .collect(Collectors.toCollection(HashSet::new));
    }

    private static ContactDTO toContactDTO(Contact contact) {
        if (Objects.isNull(contact)) {
            return new ContactDTO(null, null, null, null);
        }

        return new ContactDTO(
            contact.getContactEmail(),
            contact.getPhoneNumber(),
            contact.getFaxNumber(),
            contact.getMobilePhoneNumber()
        );
    }

    private static PostalAddressDTO getPostalAddressDTO(PostalAddress postalAddress) {
        var postalAddressDto = new PostalAddressDTO();

        if (Objects.isNull(postalAddress)) {
            return postalAddressDto;
        }

        if (Objects.nonNull(postalAddress.getCountry())) {
            postalAddressDto.setCountryId(postalAddress.getCountry().getId());
        }

        postalAddressDto.setStreetAndNumber(MultilingualContentConverter.getMultilingualContentDTO(
            postalAddress.getStreetAndNumber()));
        postalAddressDto.setCity(
            MultilingualContentConverter.getMultilingualContentDTO(postalAddress.getCity()));
        postalAddressDto.setState(
            MultilingualContentConverter.getMultilingualContentDTO(postalAddress.getState()));
        postalAddressDto.setPostalNumber(postalAddress.getPostalNumber());

        return postalAddressDto;
    }

    private static ArrayList<PersonNameDTO> getPersonOtherNamesDTO(Set<PersonName> otherNames) {
        if (Objects.isNull(otherNames)) {
            return new ArrayList<>();
        }

        return otherNames.stream()
            .sorted(Comparator.comparing(
                PersonName::getId,
                Comparator.nullsFirst(Integer::compareTo)
            ))
            .map(otherName -> new PersonNameDTO(otherName.getId(), otherName.getFirstname(),
                otherName.getOtherName(), otherName.getLastname(),
                FlexibleDateConverter.toDTO(otherName.getDateFrom()),
                FlexibleDateConverter.toDTO(otherName.getDateTo()),
                Objects.requireNonNullElse(otherName.getNameType(), PersonNameType.DISPLAY_NAME)))
            .collect(Collectors.toCollection(ArrayList::new));
    }

    private static void setPersonInvolvementIds(Person person, ArrayList<Integer> employmentIds,
                                                ArrayList<Integer> educationIds,
                                                ArrayList<Integer> membershipIds) {
        for (var inv : involvementRepository.findIdsAndTypesByPersonId(person.getId())) {
            switch (inv.getInvolvementType()) {
                case HIRED_BY, EMPLOYED_AT, CANDIDATE -> employmentIds.add(inv.getId());
                case MEMBER_OF -> membershipIds.add(inv.getId());
                default -> educationIds.add(inv.getId());
            }
        }
    }

    /**
     * A language a person knows shares the table with an expertise, but it is no expertise, so it
     * goes into its own list.
     */
    private static void setExpertisesAndSkills(Person person,
                                               ArrayList<ExpertiseOrSkillResponseDTO> expertisesOrSkills,
                                               ArrayList<LanguageKnowledgeResponseDTO> languageKnowledges) {
        person.getExpertisesAndSkills().stream()
            .sorted(Comparator.comparing(ExpertiseOrSkill::getId))
            .forEach(expertiseOrSkill -> {
                if (expertiseOrSkill instanceof LanguageKnowledge languageKnowledge) {
                    languageKnowledges.add(LanguageKnowledgeConverter.toDTO(languageKnowledge));
                } else if (Hibernate.getClass(expertiseOrSkill) == ExpertiseOrSkill.class) {
                    expertisesOrSkills.add(ExpertiseOrSkillConverter.toDTO(expertiseOrSkill));
                }
            });
    }

    public static PersonUserResponseDTO toDTOWithUser(Person person) {
        var otherNames = getPersonOtherNamesDTO(person.getOtherNames());

        var professionalPostalAddress =
            getPostalAddressDTO(person.getPersonalInfo().getProfessionalPostalAddress());

        var privatePostalAddress =
            getPostalAddressDTO(person.getPersonalInfo().getPrivatePostalAddress());

        UserResponseDTO userDTO = null;
        if (Objects.nonNull(person.getUser())) {
            userDTO = UserConverter.toUserResponseDTO(person.getUser());
        }

        var professionalContact = getContactDTO(person.getPersonalInfo().getProfessionalContact());

        var privateContact = getContactDTO(person.getPersonalInfo().getPrivateContact());

        var instituion = new Pair<Integer, List<MultilingualContentDTO>>(null, null);
        person.getInvolvements().stream().filter(i ->
                Objects.nonNull(i.getOrganisationUnit()) &&
                    i.getOrganisationUnit().getIsClientInstitutionCris() &&
                    List.of(InvolvementType.EMPLOYED_AT, InvolvementType.HIRED_BY)
                        .contains(i.getInvolvementType()) && Objects.isNull(i.getDateTo())).findAny()
            .ifPresent(currentInvolvement -> {
                instituion.a = currentInvolvement.getOrganisationUnit().getId();
                instituion.b = MultilingualContentConverter.getMultilingualContentDTO(
                    currentInvolvement.getOrganisationUnit().getName());
            });

        return new PersonUserResponseDTO(
            person.getId(),
            new PersonNameDTO(person.getName().getId(), person.getName().getFirstname(),
                person.getName().getOtherName(),
                person.getName().getLastname(),
                FlexibleDateConverter.toDTO(person.getName().getDateFrom()),
                FlexibleDateConverter.toDTO(person.getName().getDateTo()),
                Objects.requireNonNullElse(person.getName().getNameType(),
                    PersonNameType.DISPLAY_NAME)), otherNames,
            new PersonalInfoDTO(
                FlexibleDateConverter.toDTO(person.getPersonalInfo().getBirthDate()),
                person.getPersonalInfo().getPlaceOfBrith(),
                person.getPersonalInfo().getSex(), professionalPostalAddress, privatePostalAddress,
                professionalContact, privateContact, person.getOrcid(),
                person.getScopusAuthorId(), person.getOpenAlexId(),
                person.getWebOfScienceResearcherId(), person.getNationalScienceId(),
                person.getScholarId(), person.getAuthenticusId(), person.getLattesId(),
                person.getPersonalInfo().getUris(),
                MultilingualContentConverter.getMultilingualContentDTO(
                    person.getPersonalInfo().getDisplayTitle()), researchAreaIds(person),
                person.getId(), researchAreaHierarchy(person)),
            MultilingualContentConverter.getMultilingualContentDTO(person.getBiography()),
            MultilingualContentConverter.getMultilingualContentDTO(person.getKeyword()),
            person.getApproveStatus(), userDTO, instituion.b, instituion.a
        );
    }

    private static @NotNull ContactDTO getContactDTO(Contact person) {
        var professionalContact = new ContactDTO();
        if (Objects.nonNull(person)) {
            professionalContact.setContactEmail(
                person.getContactEmail());
            professionalContact.setPhoneNumber(
                person.getPhoneNumber());
            professionalContact.setFaxNumber(
                person.getFaxNumber());
            professionalContact.setMobilePhoneNumber(
                person.getMobilePhoneNumber());
        }
        return professionalContact;
    }

    private static void filterSensitiveData(PersonResponseDTO personResponse, Person person) {
        // An admin sees every field, so the configuration is of no use here.
        if (SessionUtil.isUserLoggedInAndAdmin()) {
            return;
        }

        var fieldVisibilityConfiguration =
            personFieldVisibilityRepository.getFieldVisibilityConfiguration(person.getId())
                .orElse(new PersonFieldVisibility());

        if (!SessionUtil.isUserLoggedIn()) {
            if (!fieldVisibilityConfiguration.getContactEmailVisible()) {
                personResponse.getPersonalInfo().getContact().setContactEmail("");
                personResponse.getPersonalInfo().getPrivateContact().setContactEmail("");
            }

            if (!fieldVisibilityConfiguration.getPhoneNumberVisible()) {
                personResponse.getPersonalInfo().getContact().setPhoneNumber("");
                personResponse.getPersonalInfo().getPrivateContact().setPhoneNumber("");

                personResponse.getPersonalInfo().getContact().setMobilePhoneNumber("");
                personResponse.getPersonalInfo().getPrivateContact().setMobilePhoneNumber("");
            }

            if (!fieldVisibilityConfiguration.getBirthplaceVisible()) {
                personResponse.getPersonalInfo().setPlaceOfBirth(null);
            }

            if (!fieldVisibilityConfiguration.getDateOfBirthVisible()) {
                personResponse.getPersonalInfo().setBirthDate(null);
            }

            if (!fieldVisibilityConfiguration.getSexVisible()) {
                personResponse.getPersonalInfo().setSex(null);
            }

            if (!fieldVisibilityConfiguration.getBiographyVisible()) {
                personResponse.setBiography(new ArrayList<>());
            }

            personResponse.getPersonalInfo().getPostalAddress().setCountryId(null);
            personResponse.getPersonalInfo().getPostalAddress().setCity(new ArrayList<>());
            personResponse.getPersonalInfo().getPostalAddress()
                .setStreetAndNumber(new ArrayList<>());

            personResponse.getPersonalInfo().getPrivatePostalAddress().setCountryId(null);
            personResponse.getPersonalInfo().getPrivatePostalAddress().setCity(new ArrayList<>());
            personResponse.getPersonalInfo().getPrivatePostalAddress()
                .setStreetAndNumber(new ArrayList<>());
        } else {
            if (fieldVisibilityConfiguration.getDateOfBirthVisible()) {
                personResponse.setShowFullBirthdate(true);
                return;
            }

            var userId = SessionUtil.getLoggedInUser().getId();
            if (Objects.isNull(userId)) {
                userId = 0;
            }

            if ((Objects.isNull(person.getUser()) || !userId.equals(person.getUser().getId())) &&
                Objects.nonNull(personResponse.getPersonalInfo().getBirthDate())) {
                personResponse.getPersonalInfo().setBirthDate(new FlexibleDateDTO(
                    personResponse.getPersonalInfo().getBirthDate().year(), null, null, null));
            }
        }
    }
}
