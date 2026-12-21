package rs.teslaris.exporter.model.converter;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;
import rs.teslaris.core.indexmodel.DocumentPublicationIndex;
import rs.teslaris.core.indexrepository.DocumentPublicationIndexRepository;
import rs.teslaris.core.indexrepository.PersonIndexRepository;
import rs.teslaris.core.model.commontypes.FlexibleDate;
import rs.teslaris.core.model.oaipmh.dublincore.DC;
import rs.teslaris.core.model.oaipmh.dublincore.DCMultilingualContent;
import rs.teslaris.core.model.oaipmh.dublincore.DCType;
import rs.teslaris.core.model.oaipmh.person.Affiliation;
import rs.teslaris.core.model.oaipmh.person.PersonName;
import rs.teslaris.core.model.person.Employment;
import rs.teslaris.core.model.person.Person;
import rs.teslaris.core.repository.person.InvolvementRepository;
import rs.teslaris.core.service.interfaces.person.PersonFieldVisibilityService;
import rs.teslaris.core.util.identifier.PublicPersonIdentifiers;
import rs.teslaris.core.util.language.LanguageAbbreviations;
import rs.teslaris.core.util.persistence.IdentifierUtil;
import rs.teslaris.core.util.search.CollectionOperations;
import rs.teslaris.core.util.search.StringUtil;
import rs.teslaris.exporter.model.common.ExportEducation;
import rs.teslaris.exporter.model.common.ExportEmployment;
import rs.teslaris.exporter.model.common.ExportEntityIdentifier;
import rs.teslaris.exporter.model.common.ExportPerson;
import rs.teslaris.exporter.model.common.ExportPersonName;

@Component
public class ExportPersonConverter extends ExportConverterBase {

    private static DocumentPublicationIndexRepository documentPublicationIndexRepository;

    private static PersonIndexRepository personIndexRepository;

    private static InvolvementRepository involvementRepository;

    private static PersonFieldVisibilityService personFieldVisibilityService;


    @Autowired
    public ExportPersonConverter(
        DocumentPublicationIndexRepository documentPublicationIndexRepository,
        PersonIndexRepository personIndexRepository,
        InvolvementRepository involvementRepository,
        PersonFieldVisibilityService personFieldVisibilityService) {
        ExportPersonConverter.documentPublicationIndexRepository =
            documentPublicationIndexRepository;
        ExportPersonConverter.personIndexRepository = personIndexRepository;
        ExportPersonConverter.involvementRepository = involvementRepository;
        ExportPersonConverter.personFieldVisibilityService = personFieldVisibilityService;
    }

    public static ExportPerson toCommonExportModel(Person person, boolean computeRelations) {
        var commonExportPerson = new ExportPerson();

        setBaseFields(commonExportPerson, person);
        if (commonExportPerson.getDeleted()) {
            return commonExportPerson;
        }

        commonExportPerson.setName(
            new ExportPersonName(person.getName().getFirstname(), person.getName().getOtherName(),
                person.getName().getLastname()));
        PublicPersonIdentifiers.openIdentifiers(person.getId()).forEach(personIdentifier ->
            commonExportPerson.getIdentifiers().add(new ExportEntityIdentifier(
                personIdentifier.getIdentifier().getCode(), personIdentifier.getValue(),
                personIdentifier.getIdentifier().getUrlTemplate())));
        commonExportPerson.setOrcid(person.getOrcid());
        commonExportPerson.setScopusAuthorId(person.getScopusAuthorId());

        // The snapshot is public, so it holds only the fields that a visitor without an account
        // can see.
        var visibility = personFieldVisibilityService.readPublicFieldConfiguration(person.getId());

        if (visibility.sexVisible()) {
            commonExportPerson.setSex(person.getPersonalInfo().getSex());
        }
        if (visibility.contactEmailVisible() &&
            Objects.nonNull(person.getPersonalInfo().getProfessionalContact())) {
            commonExportPerson.getElectronicAddresses()
                .add(person.getPersonalInfo().getProfessionalContact().getContactEmail());
        }
        commonExportPerson.getOldIds().addAll(person.getOldIds());
        if (visibility.biographyVisible()) {
            commonExportPerson.setBiography(
                ExportMultilingualContentConverter.toCommonExportModel(person.getBiography()));
        }
        commonExportPerson.setKeywords(
            ExportMultilingualContentConverter.toCommonExportModel(person.getKeyword()));
        commonExportPerson.setResearchAreaIds(
            ExportResearchAreaConverter.researchAreaIds(person.getResearchAreas()));

        var involvements = involvementRepository.findActiveEmployments(person.getId());
        involvements.forEach(involvement -> commonExportPerson.getEmployments()
            .add(toCommonExportModel(involvement)));
        involvementRepository.findPastEmployments(person.getId())
            .forEach(involvement -> commonExportPerson.getPastEmployments()
                .add(toCommonExportModel(involvement)));
        involvementRepository.findEducations(person.getId()).forEach(education -> {
            var hasInstitution = Objects.nonNull(education.getOrganisationUnit());
            commonExportPerson.getEducations().add(new ExportEducation(
                education.getId(),
                hasInstitution ? ExportOrganisationUnitConverter.toCommonExportModel(
                    education.getOrganisationUnit(), false) : null,
                hasInstitution ? new ArrayList<>() :
                    ExportMultilingualContentConverter.toCommonExportModel(
                        education.getDisplayOrganisationUnit()),
                ExportMultilingualContentConverter.toCommonExportModel(education.getTitle()),
                ExportMultilingualContentConverter.toCommonExportModel(
                    education.getDegreeClassification()),
                education.getDegreeType(), FlexibleDate.toLocalDate(education.getDateFrom()),
                FlexibleDate.toLocalDateEnd(education.getDateTo())));
        });

        if (computeRelations) {
            commonExportPerson.getRelatedInstitutionIds()
                .addAll(getRelatedInstitutions(person, false));
            commonExportPerson.getActivelyRelatedInstitutionIds()
                .addAll(getRelatedInstitutions(person, true));
        }
        return commonExportPerson;
    }

    private static ExportEmployment toCommonExportModel(Employment employment) {
        var hasInstitution = Objects.nonNull(employment.getOrganisationUnit());
        return new ExportEmployment(
            hasInstitution ? ExportOrganisationUnitConverter.toCommonExportModel(
                employment.getOrganisationUnit(), false) : null,
            FlexibleDate.toLocalDate(employment.getDateFrom()),
            FlexibleDate.toLocalDateEnd(employment.getDateTo()),
            StringUtil.getStringContent(employment.getRole(), LanguageAbbreviations.ENGLISH),
            employment.getId(), employment.getInvolvementType(),
            hasInstitution ? new ArrayList<>() :
                ExportMultilingualContentConverter.toCommonExportModel(
                    employment.getDisplayOrganisationUnit()));
    }

    private static Set<Integer> getRelatedInstitutions(Person person, boolean onlyActive) {
        var relations = new HashSet<Integer>();

        personIndexRepository.findByDatabaseId(person.getId()).ifPresent(personIndex -> {
            relations.addAll(
                personIndex.getEmploymentInstitutionsId().stream().filter(id -> id > 0).toList());

            if (!onlyActive) {
                relations.addAll(personIndex.getPastEmploymentInstitutionIds());
            }
        });

        var page = PageRequest.of(0, 500);
        Page<DocumentPublicationIndex> result;

        do {
            result = documentPublicationIndexRepository.findByAuthorIds(person.getId(), page);
            result.forEach(document -> relations.addAll(document.getOrganisationUnitIds()));
            page = page.next();
        } while (!result.isLast());

        return relations;
    }

    public static rs.teslaris.core.model.oaipmh.person.Person toOpenaireModel(
        ExportPerson exportPerson, boolean supportLegacyIdentifiers,
        List<String> supportedLanguages) {
        var openairePerson = new rs.teslaris.core.model.oaipmh.person.Person();

        if (supportLegacyIdentifiers && Objects.nonNull(exportPerson.getOldIds()) &&
            !exportPerson.getOldIds().isEmpty()) {
            openairePerson.setOldId("Persons/" + legacyIdentifierPrefix +
                exportPerson.getOldIds().stream().findFirst().get());
        } else {
            openairePerson.setOldId(
                "Persons/" + IdentifierUtil.identifierPrefix + exportPerson.getDatabaseId());
        }

        openairePerson.setScopusAuthorId(exportPerson.getScopusAuthorId());

        if (Objects.nonNull(exportPerson.getOrcid())) {
            openairePerson.setOrcid(
                "https://orcid.org/" + exportPerson.getOrcid().replace("https://orcid.org/", ""));
        }

        if (Objects.nonNull(exportPerson.getName())) {
            openairePerson.setPersonName(new PersonName(exportPerson.getName().getLastName(),
                exportPerson.getName().getFirstName(), null));
        }

        openairePerson.setElectronicAddresses(new ArrayList<>());
        exportPerson.getElectronicAddresses().forEach(elAddress -> {
            openairePerson.getElectronicAddresses().add(elAddress);
        });

        // OpenAIRE affiliations need an OrgUnit, so external institutions are not sent.
        var institutions = exportPerson.getEmployments().stream()
            .map(ExportEmployment::getEmploymentInstitution)
            .filter(Objects::nonNull)
            .toList();
        if (!institutions.isEmpty()) {
            openairePerson.setAffiliation(new Affiliation(new ArrayList<>(), null));
            institutions.forEach(institution ->
                openairePerson.getAffiliation().getOrgUnits().add(
                    ExportOrganisationUnitConverter.toOpenaireModel(institution,
                        supportLegacyIdentifiers, supportedLanguages)));
        }

        return openairePerson;
    }

    public static DC toDCModel(ExportPerson exportPerson, boolean supportLegacyIdentifiers,
                               List<String> supportedLanguages) {
        var dcPerson = new DC();
        dcPerson.getType().add(new DCType("PERSON", null, null));
        dcPerson.getSource().add(repositoryName);

        if (supportLegacyIdentifiers && Objects.nonNull(exportPerson.getOldIds()) &&
            !exportPerson.getOldIds().isEmpty()) {
            dcPerson.getIdentifier().add(
                legacyIdentifierPrefix + exportPerson.getOldIds().stream().findFirst().get());
        }

        dcPerson.getIdentifier().add(identifierPrefix + exportPerson.getDatabaseId());

        if (StringUtil.valueExists(exportPerson.getOrcid())) {
            dcPerson.getIdentifier().add(exportPerson.getOrcid());
        }

        if (StringUtil.valueExists(exportPerson.getScopusAuthorId())) {
            dcPerson.getIdentifier().add("scopus:" + exportPerson.getScopusAuthorId());
        }

        exportPerson.getIdentifiers().stream()
            .filter(identifier -> StringUtil.valueExists(identifier.getCode()) &&
                StringUtil.valueExists(identifier.getValue()))
            .forEach(identifier -> dcPerson.getIdentifier()
                .add(identifier.getCode() + ":" + identifier.getValue()));

        CollectionOperations.getIntersection(clientLanguages, supportedLanguages).forEach(lang -> {
            dcPerson.getIdentifier()
                .add(baseFrontendUrl + lang + "/persons/" +
                    exportPerson.getDatabaseId());
        });

        if (Objects.nonNull(exportPerson.getName().getMiddleName())) {
            dcPerson.getTitle()
                .add(new DCMultilingualContent(exportPerson.getName().getFirstName() + " " +
                    exportPerson.getName().getMiddleName() + " " +
                    exportPerson.getName().getLastName(), null));
        } else {
            dcPerson.getTitle().add(
                new DCMultilingualContent(exportPerson.getName().getFirstName() + " " +
                    exportPerson.getName().getLastName(), null));
        }

        addContentToList(
            exportPerson.getEmployments().stream()
                .filter(employment -> Objects.nonNull(employment.getEmploymentInstitution()))
                .toList(),
            employment -> "oai:CRIS.UNS:Orgunits/"
                + IdentifierUtil.identifierPrefix +
                employment.getEmploymentInstitution().getDatabaseId(),
            content -> dcPerson.getRelation().add(content)
        );

        return dcPerson;
    }
}
