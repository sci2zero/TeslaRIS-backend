package rs.teslaris.migrator.converter.hydrator;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import rs.teslaris.core.converter.commontypes.FlexibleDateConverter;
import rs.teslaris.core.dto.commontypes.FlexibleDateDTO;
import rs.teslaris.core.dto.person.ImportPersonDTO;
import rs.teslaris.core.dto.person.LanguageKnowledgeDTO;
import rs.teslaris.core.dto.person.PersonNameDTO;
import rs.teslaris.core.model.commontypes.FlexibleDate;
import rs.teslaris.core.model.person.LanguageLevel;
import rs.teslaris.core.model.person.PersonNameType;
import rs.teslaris.core.model.person.Sex;
import rs.teslaris.migrator.model.hydrator.HydratorCVModel;
import rs.teslaris.migrator.pipeline.RecordExtractor;
import rs.teslaris.migrator.util.MigrationEntityType;
import rs.teslaris.migrator.util.MigrationLog;

/**
 * One curriculum yields exactly one person, so this is a 1:1 converter wrapped with
 * {@link RecordExtractor#of}.
 * <p>
 * Applies the CIÊNCIA VITAE person crosswalk ({@code CW-001-MAP-000019…000037}). Loss policy:
 * <ul>
 *     <li>a source value with no target in the crosswalk is logged as dropped;</li>
 *     <li>several source values for one target slot are ranked by the PTCRIS scalar precedence
 *     (authoritative source, valid over invalid, more complete, most recently updated), the rest
 *     are logged as dropped;</li>
 *     <li>an identifier with no valid value of its type is passed on unchanged, so the import
 *     rejects it and the whole person fails, to be retried once the source is fixed.</li>
 * </ul>
 * Relations (degrees, employments, distinctions, fundings) are migrated separately.
 */
@Component
@RequiredArgsConstructor
public class HydratorPersonConverter
    implements RecordExtractor.RecordConverter<HydratorCVModel.Curriculum, ImportPersonDTO> {

    private static final String PUBLIC_PRIVACY_LEVEL = "publico";

    private static final String PERSONAL_CODE = "R";

    private static final String MOBILE_PHONE_CODE = "2";

    private static final String FAX_CODE = "3";

    private static final String PREFERRED = "true";

    private static final Map<String, Sex> SEX_BY_CODE = Map.of("F", Sex.FEMALE, "M", Sex.MALE);

    private static final String CIENCIA_ID_CODE = "CIENCIAID";

    private static final String ORCID_CODE = "ORCID";

    private static final String SCOPUS_CODE = "SCOPUS";

    private static final String GOOGLE_SCHOLAR_CODE = "GOOGLE";

    private static final String WEB_OF_SCIENCE_CODE = "WOS";

    private static final String LATTES_CODE = "LATTESID";

    private static final String AUTHENTICUS_CODE = "AUTHENTICUSID";

    private static final Set<String> MAPPED_IDENTIFIER_CODES = Set.of(CIENCIA_ID_CODE, ORCID_CODE,
        SCOPUS_CODE, GOOGLE_SCHOLAR_CODE, WEB_OF_SCIENCE_CODE, LATTES_CODE, AUTHENTICUS_CODE);

    // Same formats PersonServiceImpl enforces, used to prefer a valid value over an invalid one
    private static final Pattern ORCID_PATTERN =
        Pattern.compile("^\\d{4}-\\d{4}-\\d{4}-[\\dX]{4}$");

    private static final Pattern SCOPUS_PATTERN = Pattern.compile("^\\d+$");

    private static final Pattern SCHOLAR_PATTERN = Pattern.compile("^[a-zA-Z0-9_-]{12,}$");

    private static final Pattern WEB_OF_SCIENCE_PATTERN =
        Pattern.compile("^[A-Z]{1,3}-\\d{4}-\\d{4}$");

    private static final Pattern LATTES_PATTERN = Pattern.compile("^\\d{16}$");

    private static final Pattern LATTES_DIGITS = Pattern.compile("(?<!\\d)\\d{16}(?!\\d)");

    private static final Pattern AUTHENTICUS_PATTERN =
        Pattern.compile("^[A-Z]-[0-9A-Z]{3}-[0-9A-Z]{3}$");

    private static final Pattern AUTHENTICUS_PART = Pattern.compile(
        "(?<![a-zA-Z0-9])[a-zA-Z]-[0-9a-zA-Z]{3}-[0-9a-zA-Z]{3}(?![a-zA-Z0-9])");

    private static final Pattern SCHOLAR_USER_PARAMETER = Pattern.compile("[?&]user=([^&#]+)");

    private static final Pattern URL_SCHEME = Pattern.compile("^[a-zA-Z][a-zA-Z0-9+.-]*://.*");

    private static final Pattern DIGIT = Pattern.compile("\\d");

    // ISO-8601 timestamps sort lexicographically; a missing one ranks last
    private static final Comparator<String> MOST_RECENT_FIRST =
        Comparator.nullsLast(Comparator.reverseOrder());

    private static final Comparator<HydratorCVModel.Email> EMAIL_PRECEDENCE =
        Comparator.<HydratorCVModel.Email, Boolean>comparing(
                email -> !PREFERRED.equals(email.preferredEmail()))
            .thenComparing(email -> !email.emailAddress().contains("@"))
            .thenComparing(HydratorCVModel.Email::lastModifiedDate, MOST_RECENT_FIRST);

    private static final Comparator<HydratorCVModel.PhoneNumber> PHONE_NUMBER_PRECEDENCE =
        Comparator.<HydratorCVModel.PhoneNumber, Boolean>comparing(
                phoneNumber -> !PREFERRED.equals(phoneNumber.preferredPhoneNumber()))
            .thenComparing(phoneNumber -> !DIGIT.matcher(phoneNumber.localNumber()).find())
            .thenComparing(phoneNumber -> isBlankValue(phoneNumber.countryCode()))
            .thenComparing(HydratorCVModel.PhoneNumber::lastModifiedDate, MOST_RECENT_FIRST);

    private static final Comparator<HydratorCVModel.MailingAddress> MAILING_ADDRESS_PRECEDENCE =
        Comparator.<HydratorCVModel.MailingAddress, Boolean>comparing(
                address -> !PREFERRED.equals(address.preferredMailingAddress()))
            .thenComparing(HydratorPersonConverter::completeness, Comparator.reverseOrder())
            .thenComparing(HydratorCVModel.MailingAddress::lastModifiedDate, MOST_RECENT_FIRST);

    private final HydratorConversionUtil conversionUtil;

    private final MigrationLog migrationLog;

    private static int completeness(HydratorCVModel.MailingAddress address) {
        var parts = new ArrayList<String>();
        parts.add(address.streetAddress());
        parts.add(address.city());
        parts.add(address.postalCode());
        parts.add(Objects.isNull(address.country()) ? null : address.country().code());

        return (int) parts.stream().filter(part -> !isBlankValue(part)).count();
    }

    private static boolean isBlankValue(String value) {
        return Objects.isNull(value) || value.isBlank();
    }

    @Override
    public ImportPersonDTO toDTO(HydratorCVModel.Curriculum record) {
        var info = identifyingInfoOf(record);

        if (Objects.isNull(info) || Objects.isNull(info.personInfo())) {
            return null;
        }

        var personInfo = info.personInfo();
        var personName = personName(personInfo, record.fullName());

        if (Objects.isNull(personName)) {
            return null;
        }

        var language = record.curriculum().language();
        var dto = new ImportPersonDTO();
        dto.setImportSource(HydratorSource.IMPORT_SOURCE);

        // CW-001-MAP-000023…000028
        dto.setPersonName(personName);
        dto.setOtherNames(otherNames(personInfo, info.citationNames(), personName));

        // CW-001-MAP-000020…000022
        dto.setBirthDate(birthDate(personInfo.dateOfBirth()));
        dto.setSex(sex(record, personInfo.gender()));
        logPhotoDropped(record, personInfo.photography());

        // CW-001-MAP-000029, CW-001-MAP-000036
        dto.setBiography(conversionUtil.multilingualContent(
            Objects.isNull(info.resume()) ? null : info.resume().text(), language));
        dto.setKeywords(conversionUtil.multilingualContent(keywords(info), language));

        // CW-001-MAP-000030…000033
        setEmails(record, dto, info.emails());
        setPhoneNumbers(record, dto, info.phoneNumbers());
        setMailingAddresses(record, dto, info.mailingAddresses(), language);
        dto.setUris(uris(record, info.webAddresses()));

        // CW-001-MAP-000034, CW-001-MAP-000035
        dto.setLanguageKnowledges(languageKnowledges(record, info.languageCompetencies()));
        dto.setResearchAreasId(new ArrayList<>(researchAreas(record, info.domainActivities())));

        // CW-001-MAP-000037
        setIdentifiers(record, dto);

        return dto;
    }

    /**
     * CW-001-MAP-000024 + CW-001-MAP-000025 build one instance: {@code names} and {@code surnames}
     * are the default name. Falls back to splitting the full name when either half is missing.
     */
    private PersonNameDTO personName(HydratorCVModel.PersonInfo personInfo,
                                     String fullNameFallback) {
        if (!isBlank(personInfo.names()) && !isBlank(personInfo.surnames())) {
            return conversionUtil.personName(personInfo.names().trim(),
                personInfo.surnames().trim(), null);
        }

        var source = isBlank(personInfo.fullName()) ? fullNameFallback : personInfo.fullName();

        return conversionUtil.splitName(source, null);
    }

    private List<PersonNameDTO> otherNames(HydratorCVModel.PersonInfo personInfo,
                                           HydratorCVModel.CitationNames citationNames,
                                           PersonNameDTO personName) {
        var candidates = new ArrayList<PersonNameDTO>();
        candidates.add(
            conversionUtil.splitName(personInfo.fullName(), PersonNameType.FULL_NAME));
        candidates.add(
            conversionUtil.splitName(personInfo.displayName(), PersonNameType.DISPLAY_NAME));

        listOf(citationNames, HydratorCVModel.CitationNames::citationName).stream()
            .filter(citationName -> isPublic(citationName.privacyLevel()))
            .sorted(Comparator.comparing(
                citationName -> !PREFERRED.equals(citationName.preferredCitationName())))
            // One source entry can pack several variants separated by ';'
            .flatMap(citationName -> Arrays.stream(
                Objects.requireNonNullElse(citationName.value(), "").split(";")))
            .filter(variant -> !isBlank(variant))
            .map(variant -> conversionUtil.splitName(variant.trim(),
                PersonNameType.CITATION_NAME))
            .forEach(candidates::add);

        // A form identical to one already kept adds nothing, whatever its type
        var seen = new HashSet<String>();
        seen.add(nameKey(personName));

        return candidates.stream()
            .filter(Objects::nonNull)
            .filter(name -> seen.add(nameKey(name)))
            .toList();
    }

    private String nameKey(PersonNameDTO name) {
        return conversionUtil.normalise(name.getFirstname() + " " + name.getLastname());
    }

    // CW-001-MAP-000020: the source keeps the date only when it is public
    private FlexibleDateDTO birthDate(HydratorCVModel.DateOfBirth dateOfBirth) {
        if (Objects.isNull(dateOfBirth) || !isPublic(dateOfBirth.privacyLevel())) {
            return null;
        }

        var year = positiveOrNull(conversionUtil.parseInteger(dateOfBirth.year()));
        var month = positiveOrNull(conversionUtil.parseInteger(dateOfBirth.month()));
        var day = Objects.isNull(month) ? null :
            positiveOrNull(conversionUtil.parseInteger(dateOfBirth.day()));

        if (Objects.isNull(year)) {
            return null;
        }

        var date = new FlexibleDate(year, month, day);
        return FlexibleDate.isValidCalendarDate(date) ? FlexibleDateConverter.toDTO(date) : null;
    }

    private Integer positiveOrNull(Integer value) {
        return Objects.nonNull(value) && value > 0 ? value : null;
    }

    // CW-001-MAP-000021
    private Sex sex(HydratorCVModel.Curriculum record, HydratorCVModel.Gender gender) {
        if (Objects.isNull(gender) || isBlank(gender.code())) {
            return null;
        }

        var sex = SEX_BY_CODE.get(gender.code().trim().toUpperCase());

        if (Objects.isNull(sex)) {
            dropped(record, HydratorMappingRule.cv(21),
                "unmapped gender code '" + gender.code() + "'");
        }

        return sex;
    }

    // CW-001-MAP-000022: the source carries only a file name, never the image itself
    private void logPhotoDropped(HydratorCVModel.Curriculum record,
                                 HydratorCVModel.Photography photography) {
        if (Objects.nonNull(photography) && isPublic(photography.privacyLevel()) &&
            !isBlank(photography.fileName())) {
            dropped(record, HydratorMappingRule.cv(22),
                "photo '" + photography.fileName() + "' has no retrievable content");
        }
    }

    // CW-001-MAP-000036: every domain's keywords, one per line
    private String keywords(HydratorCVModel.IdentifyingInfo info) {
        var keywords = new LinkedHashSet<String>();

        listOf(info.domainActivities(), HydratorCVModel.DomainActivities::domainActivity).stream()
            .map(HydratorCVModel.DomainActivity::keywords)
            .filter(Objects::nonNull)
            .map(HydratorCVModel.Keywords::keyword)
            .filter(Objects::nonNull)
            .flatMap(List::stream)
            .filter(keyword -> !isBlank(keyword))
            .map(String::trim)
            .forEach(keywords::add);

        return String.join("\n", keywords);
    }

    // CW-001-MAP-000030: professional unless typed personal; EMAIL_PRECEDENCE picks the slot winner
    private void setEmails(HydratorCVModel.Curriculum record, ImportPersonDTO dto,
                           HydratorCVModel.Emails emails) {
        listOf(emails, HydratorCVModel.Emails::email).stream()
            .filter(email -> !isBlank(email.emailAddress()))
            .sorted(EMAIL_PRECEDENCE)
            .forEach(email -> {
                var address = email.emailAddress().trim();

                if (isPersonal(email.emailType())) {
                    fill(record, HydratorMappingRule.cv(30), address, dto::getPrivateContactEmail,
                        dto::setPrivateContactEmail);
                } else {
                    fill(record, HydratorMappingRule.cv(30), address, dto::getContactEmail,
                        dto::setContactEmail);
                }
            });
    }

    // CW-001-MAP-000031: phone type picks the field, usage type professional vs private contact
    private void setPhoneNumbers(HydratorCVModel.Curriculum record, ImportPersonDTO dto,
                                 HydratorCVModel.PhoneNumbers phoneNumbers) {
        listOf(phoneNumbers, HydratorCVModel.PhoneNumbers::phoneNumber).stream()
            .filter(phoneNumber -> !isBlank(phoneNumber.localNumber()))
            .sorted(PHONE_NUMBER_PRECEDENCE)
            .forEach(phoneNumber -> {
                var number = phoneNumber(phoneNumber);
                var personal = isPersonal(phoneNumber.usageType());
                var phoneType = Objects.isNull(phoneNumber.phoneType()) ? null :
                    phoneNumber.phoneType().code();

                if (MOBILE_PHONE_CODE.equals(phoneType)) {
                    fill(record, HydratorMappingRule.cv(31), number,
                        personal ? dto::getPrivateMobilePhoneNumber :
                            dto::getMobilePhoneNumber,
                        personal ? dto::setPrivateMobilePhoneNumber :
                            dto::setMobilePhoneNumber);
                } else if (FAX_CODE.equals(phoneType)) {
                    fill(record, HydratorMappingRule.cv(31), number,
                        personal ? dto::getPrivateFaxNumber : dto::getFaxNumber,
                        personal ? dto::setPrivateFaxNumber : dto::setFaxNumber);
                } else {
                    fill(record, HydratorMappingRule.cv(31), number,
                        personal ? dto::getPrivatePhoneNumber : dto::getPhoneNumber,
                        personal ? dto::setPrivatePhoneNumber : dto::setPhoneNumber);
                }
            });
    }

    private String phoneNumber(HydratorCVModel.PhoneNumber phoneNumber) {
        var number = phoneNumber.localNumber().trim();

        if (!isBlank(phoneNumber.countryCode())) {
            var countryCode = phoneNumber.countryCode().trim();
            number = (countryCode.startsWith("+") ? countryCode : "+" + countryCode) + " " + number;
        }

        if (!isBlank(phoneNumber.extension())) {
            number = number + " ext. " + phoneNumber.extension().trim();
        }

        return number;
    }

    // CW-001-MAP-000032: professional unless typed personal; MAILING_ADDRESS_PRECEDENCE picks one
    private void setMailingAddresses(HydratorCVModel.Curriculum record, ImportPersonDTO dto,
                                     HydratorCVModel.MailingAddresses mailingAddresses,
                                     String language) {
        listOf(mailingAddresses, HydratorCVModel.MailingAddresses::mailingAddress).stream()
            .sorted(MAILING_ADDRESS_PRECEDENCE)
            .forEach(address -> {
                var personal = isPersonal(address.addressType());
                var slotTaken = personal ?
                    !dto.getPrivateAddressLine().isEmpty() ||
                        !dto.getPrivateAddressCity().isEmpty() :
                    !dto.getAddressLine().isEmpty() || !dto.getAddressCity().isEmpty();

                if (slotTaken) {
                    dropped(record, HydratorMappingRule.cv(32), "additional " +
                        (personal ? "personal" : "professional") + " address " + address.id() +
                        " ranked below the kept one");
                    return;
                }

                var line = conversionUtil.multilingualContent(address.streetAddress(), language);
                var city = conversionUtil.multilingualContent(address.city(), language);
                var state = conversionUtil.multilingualContent(address.provinceState(), language);
                var postalCode =
                    isBlank(address.postalCode()) ? null : address.postalCode().trim();
                var countryCode = Objects.isNull(address.country()) ||
                    isBlank(address.country().code()) ? null : address.country().code().trim();

                if (personal) {
                    dto.setPrivateAddressLine(line);
                    dto.setPrivateAddressCity(city);
                    dto.setPrivateAddressState(state);
                    dto.setPrivatePostalNumber(postalCode);
                    dto.setPrivateCountryCode(countryCode);
                } else {
                    dto.setAddressLine(line);
                    dto.setAddressCity(city);
                    dto.setAddressState(state);
                    dto.setPostalNumber(postalCode);
                    dto.setCountryCode(countryCode);
                }
            });
    }

    // CW-001-MAP-000033: the target has no field for the site type, so that distinction is lost
    private Set<String> uris(HydratorCVModel.Curriculum record,
                             HydratorCVModel.WebAddresses webAddresses) {
        var uris = new LinkedHashSet<String>();

        listOf(webAddresses, HydratorCVModel.WebAddresses::webAddress).stream()
            .filter(webAddress -> !isBlank(webAddress.url()))
            .forEach(webAddress -> {
                var url = webAddress.url().trim();
                uris.add(URL_SCHEME.matcher(url).matches() ? url : "https://" + url);

                if (Objects.nonNull(webAddress.siteType())) {
                    dropped(record, HydratorMappingRule.cv(33),
                        "site type '" + webAddress.siteType().value() + "' of " + url);
                }
            });

        return uris;
    }

    /**
     * CW-001-MAP-000034: language knowledge, the language-specific kind of expertise. Stored with
     * the person, since it references nothing but the language registry. A language missing from
     * the registry is logged rather than failing the person.
     */
    private List<LanguageKnowledgeDTO> languageKnowledges(
        HydratorCVModel.Curriculum record,
        HydratorCVModel.LanguageCompetencies languageCompetencies) {
        var result = new ArrayList<LanguageKnowledgeDTO>();
        var seenLanguages = new HashSet<Integer>();

        listOf(languageCompetencies, HydratorCVModel.LanguageCompetencies::languageCompetency)
            .forEach(competency -> {
                var sourceCode = Objects.isNull(competency.language()) ? null :
                    competency.language().code();
                var languageId = conversionUtil.languageId(sourceCode);

                if (Objects.isNull(languageId)) {
                    dropped(record, HydratorMappingRule.cv(34),
                        "language '" + sourceCode + "' is not in the language registry");
                    return;
                }

                if (!seenLanguages.add(languageId)) {
                    dropped(record, HydratorMappingRule.cv(34),
                        "additional competency for language '" + sourceCode + "'");
                    return;
                }

                var dto = new LanguageKnowledgeDTO();
                dto.setLanguageId(languageId);
                dto.setMotherTongue(PREFERRED.equals(competency.motherTongue()));
                dto.setRead(languageLevel(record, competency.read()));
                dto.setWrite(languageLevel(record, competency.write()));
                dto.setSpeak(languageLevel(record, competency.speak()));
                dto.setUnderstandSpoken(languageLevel(record, competency.understandSpoken()));
                dto.setPeerReview(languageLevel(record, competency.peerReview()));
                result.add(dto);
            });

        return result;
    }

    // Levels are CEFR codes, which is exactly what LanguageLevel enumerates
    private LanguageLevel languageLevel(HydratorCVModel.Curriculum record,
                                        HydratorCVModel.CodeValue level) {
        if (Objects.isNull(level) || isBlank(level.code())) {
            return null;
        }

        try {
            return LanguageLevel.valueOf(level.code().trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            dropped(record, HydratorMappingRule.cv(34),
                "unmapped language level '" + level.code() + "'");
            return null;
        }
    }

    /**
     * CW-001-MAP-000035: curricula classify by FCT field codes, TeslaRIS by EuroSciVoc, and the two
     * share no codes - so fields are matched by name. A field missing from EuroSciVoc falls back to
     * its nearest named ancestor, which loses precision and is logged.
     */
    private Set<Integer> researchAreas(HydratorCVModel.Curriculum record,
                                       HydratorCVModel.DomainActivities domainActivities) {
        var classifications =
            listOf(domainActivities, HydratorCVModel.DomainActivities::domainActivity).stream()
                .map(HydratorCVModel.DomainActivity::researchClassification)
                .toList();

        return conversionUtil.researchAreaIds(classifications,
            reason -> dropped(record, HydratorMappingRule.cv(35), reason));
    }

    // CW-001-MAP-000037: the identifier type picks the target field
    private void setIdentifiers(HydratorCVModel.Curriculum record, ImportPersonDTO dto) {
        dto.setNationalScienceId(
            identifier(record, CIENCIA_ID_CODE, value -> value, null));
        dto.setOrcid(identifier(record, ORCID_CODE, conversionUtil::normaliseOrcid,
            ORCID_PATTERN));
        dto.setScopusAuthorId(identifier(record, SCOPUS_CODE, value -> value, SCOPUS_PATTERN));
        dto.setScholarId(
            identifier(record, GOOGLE_SCHOLAR_CODE, this::scholarId, SCHOLAR_PATTERN));
        dto.setWebOfScienceResearcherId(identifier(record, WEB_OF_SCIENCE_CODE,
            value -> value.toUpperCase(), WEB_OF_SCIENCE_PATTERN));
        dto.setLattesId(identifier(record, LATTES_CODE, this::lattesId, LATTES_PATTERN));
        dto.setAuthenticusId(
            identifier(record, AUTHENTICUS_CODE, this::authenticusId, AUTHENTICUS_PATTERN));

        identifiersOf(record).stream()
            .filter(identifier -> Objects.nonNull(identifier.identifierType()) &&
                Objects.nonNull(identifier.identifierType().code()) &&
                !MAPPED_IDENTIFIER_CODES.contains(identifier.identifierType().code().toUpperCase()))
            .forEach(identifier -> dropped(record, HydratorMappingRule.cv(37),
                identifier.identifierType().code() + " '" + identifier.identifier() +
                    "' has no target"));
    }

    /**
     * First valid value of the given type (valid over invalid); other values of that type are
     * logged. With no valid value at all, the first invalid one is returned on purpose: the import
     * rejects its format, so the person fails and is retried instead of losing the identifier.
     */
    private String identifier(HydratorCVModel.Curriculum record, String code,
                              Function<String, String> canonicalise, Pattern format) {
        var values = identifiersOf(record).stream()
            .filter(identifier -> Objects.nonNull(identifier.identifierType()) &&
                code.equalsIgnoreCase(identifier.identifierType().code()) &&
                !isBlank(identifier.identifier()))
            .map(identifier -> canonicalise.apply(identifier.identifier().trim()))
            .distinct()
            .toList();

        if (values.isEmpty()) {
            return null;
        }

        var accepted = values.stream()
            .filter(value -> Objects.isNull(format) || format.matcher(value).matches())
            .findFirst()
            .orElse(values.getFirst());

        values.stream()
            .filter(value -> !value.equals(accepted))
            .forEach(value -> dropped(record, HydratorMappingRule.cv(37),
                "additional " + code + " '" + value + "', kept '" + accepted + "'"));

        return accepted;
    }

    // Scholar ids are often entered as the profile URL or with trailing query parameters
    private String scholarId(String value) {
        var matcher = SCHOLAR_USER_PARAMETER.matcher(value);

        if (matcher.find()) {
            return matcher.group(1);
        }

        var parameters = value.indexOf('&');

        return parameters < 0 ? value : value.substring(0, parameters);
    }

    // Lattes ids are often entered as the CV URL or with a label, around the 16 digits
    private String lattesId(String value) {
        var matches = LATTES_DIGITS.matcher(value).results().toList();

        return matches.size() == 1 ? matches.getFirst().group() : value;
    }

    // Authenticus ids are often entered as the profile URL or with a label
    private String authenticusId(String value) {
        var matches = AUTHENTICUS_PART.matcher(value).results().toList();

        return matches.size() == 1 ? matches.getFirst().group().toUpperCase() : value;
    }

    private void fill(HydratorCVModel.Curriculum record, String rule, String value,
                      Supplier<String> current, Consumer<String> setter) {
        if (Objects.isNull(current.get())) {
            setter.accept(value);
        } else {
            dropped(record, rule,
                "additional value '" + value + "' ranked below kept '" + current.get() + "'");
        }
    }

    private List<HydratorCVModel.AuthorIdentifier> identifiersOf(
        HydratorCVModel.Curriculum record) {
        return listOf(identifyingInfoOf(record).authorIdentifiers(),
            HydratorCVModel.AuthorIdentifiers::authorIdentifier);
    }

    private HydratorCVModel.IdentifyingInfo identifyingInfoOf(HydratorCVModel.Curriculum record) {
        if (Objects.isNull(record.curriculum())) {
            return null;
        }

        return record.curriculum().identifyingInfo();
    }

    private <C, T> List<T> listOf(C container, Function<C, List<T>> items) {
        if (Objects.isNull(container) || Objects.isNull(items.apply(container))) {
            return List.of();
        }

        return items.apply(container).stream().filter(Objects::nonNull).toList();
    }

    private void dropped(HydratorCVModel.Curriculum record, String rule, String reason) {
        migrationLog.valueDropped(HydratorSource.NAME, MigrationEntityType.PERSON.name(),
            record.id(), rule, reason);
    }

    private boolean isPersonal(HydratorCVModel.CodeValue type) {
        return Objects.nonNull(type) && PERSONAL_CODE.equals(type.code());
    }

    private boolean isPublic(String privacyLevel) {
        return Objects.isNull(privacyLevel) || PUBLIC_PRIVACY_LEVEL.equals(privacyLevel);
    }

    private boolean isBlank(String value) {
        return isBlankValue(value);
    }
}
