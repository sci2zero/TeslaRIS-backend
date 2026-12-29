package rs.teslaris.exporter.model.converter;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Component;
import rs.teslaris.core.export.ProjectExportSource;
import rs.teslaris.core.model.commontypes.FlexibleDate;
import rs.teslaris.core.model.commontypes.MonetaryAmount;
import rs.teslaris.core.model.oaipmh.common.Identifier;
import rs.teslaris.core.model.oaipmh.common.MultilingualContent;
import rs.teslaris.core.model.oaipmh.dspaceinternal.Dim;
import rs.teslaris.core.model.oaipmh.dspaceinternal.DimField;
import rs.teslaris.core.model.oaipmh.dublincore.Contributor;
import rs.teslaris.core.model.oaipmh.dublincore.DC;
import rs.teslaris.core.model.oaipmh.dublincore.DCMultilingualContent;
import rs.teslaris.core.model.oaipmh.dublincore.DCType;
import rs.teslaris.core.model.oaipmh.funding.Funding;
import rs.teslaris.core.model.oaipmh.organisationunit.OrgUnit;
import rs.teslaris.core.model.oaipmh.project.Consortium;
import rs.teslaris.core.model.oaipmh.project.Funded;
import rs.teslaris.core.model.oaipmh.project.FundedAs;
import rs.teslaris.core.model.oaipmh.project.ParticipantReference;
import rs.teslaris.core.model.oaipmh.project.Project;
import rs.teslaris.core.model.oaipmh.project.Team;
import rs.teslaris.core.model.person.Person;
import rs.teslaris.core.util.persistence.IdentifierUtil;
import rs.teslaris.core.util.search.CollectionOperations;
import rs.teslaris.core.util.search.StringUtil;
import rs.teslaris.exporter.model.common.ExportEntityIdentifier;
import rs.teslaris.exporter.model.common.ExportFunding;
import rs.teslaris.exporter.model.common.ExportMonetaryAmount;
import rs.teslaris.exporter.model.common.ExportMultilingualContent;
import rs.teslaris.exporter.model.common.ExportOrganisationUnit;
import rs.teslaris.exporter.model.common.ExportPerson;
import rs.teslaris.exporter.model.common.ExportPersonName;
import rs.teslaris.exporter.model.common.ExportProject;
import rs.teslaris.exporter.model.common.ExportProjectDocument;
import rs.teslaris.exporter.model.common.ExportProjectOrganisationContribution;
import rs.teslaris.exporter.model.common.ExportProjectPersonContribution;

@Component
public class ExportProjectConverter extends ExportConverterBase {

    static final String IDENTIFIER_TYPE_BASE = "https://w3id.org/cerif/vocab/IdentifierTypes#";

    static final String PROJECT_REFERENCE_TYPE = IDENTIFIER_TYPE_BASE + "ProjectReference";

    static final String DOI_TYPE = IDENTIFIER_TYPE_BASE + "DOI";

    static final String GRANT_AGREEMENT_TYPE = IDENTIFIER_TYPE_BASE + "GrantAgreementNumber";

    private static MongoTemplate mongoTemplate;


    @Autowired
    public ExportProjectConverter(MongoTemplate mongoTemplate) {
        ExportProjectConverter.mongoTemplate = mongoTemplate;
    }

    public static ExportProject toCommonExportModel(ProjectExportSource.ProjectRecord project,
                                                    boolean computeRelations) {
        var commonExportProject = new ExportProject();

        commonExportProject.setDatabaseId(project.id());
        commonExportProject.setLastUpdated(project.lastModification());
        commonExportProject.setDeleted(project.deleted());
        if (commonExportProject.getDeleted()) {
            return commonExportProject;
        }

        commonExportProject.getOldIds().addAll(numericOldIds(project.oldIds()));
        commonExportProject.setName(
            ExportMultilingualContentConverter.toCommonExportModel(project.name()));
        commonExportProject.setNameAbbreviation(
            ExportMultilingualContentConverter.toCommonExportModel(project.nameAbbreviation()));
        commonExportProject.setDescription(
            ExportMultilingualContentConverter.toCommonExportModel(project.description()));
        commonExportProject.setKeywords(
            ExportMultilingualContentConverter.toCommonExportModel(project.keywords()));
        commonExportProject.setDoi(project.doi());
        commonExportProject.setRaid(project.raid());
        commonExportProject.setNationalId(project.nationalId());
        commonExportProject.setIdentifiers(toIdentifiers(project.identifiers()));
        commonExportProject.setUris(toList(project.uris()));
        commonExportProject.setDateFrom(FlexibleDate.validCopyOf(project.dateFrom()));
        commonExportProject.setDateTo(FlexibleDate.validCopyOf(project.dateTo()));
        commonExportProject.setStatus(project.status());
        commonExportProject.setCollaborationType(project.collaborationType());
        commonExportProject.setResearchType(project.researchType());
        commonExportProject.setNotFunded(project.notFunded());
        commonExportProject.setCosts(toMonetaryAmount(project.costs()));

        project.persons().forEach(contribution -> commonExportProject.getPersons()
            .add(toPersonContribution(contribution)));
        project.organisations().forEach(contribution -> commonExportProject.getOrganisations()
            .add(toOrganisationContribution(contribution)));
        if (Objects.nonNull(project.documents())) {
            project.documents().forEach(link -> commonExportProject.getDocuments()
                .add(new ExportProjectDocument(link.documentId(), link.relationType(),
                    Objects.nonNull(link.fundingIds()) ? new ArrayList<>(link.fundingIds()) :
                        new ArrayList<>())));
        }
        commonExportProject.setFundingCount(project.fundingCount());
        if (Objects.nonNull(project.researchAreaIds())) {
            commonExportProject.setResearchAreaIds(new ArrayList<>(project.researchAreaIds()));
        }

        if (computeRelations) {
            commonExportProject.getRelatedInstitutionIds().addAll(project.institutionIds());
            commonExportProject.getActivelyRelatedInstitutionIds()
                .addAll(project.institutionIds());
        }

        return commonExportProject;
    }

    static Set<Integer> numericOldIds(Set<String> oldIds) {
        if (Objects.isNull(oldIds)) {
            return Set.of();
        }

        return oldIds.stream()
            .filter(oldId -> Objects.nonNull(oldId) && oldId.matches("\\d{1,9}"))
            .map(Integer::valueOf)
            .collect(Collectors.toSet());
    }

    static List<ExportEntityIdentifier> toIdentifiers(
        List<ProjectExportSource.IdentifierRecord> identifiers) {
        return new ArrayList<>(identifiers.stream()
            .map(identifier -> new ExportEntityIdentifier(identifier.code(), identifier.value(),
                identifier.urlTemplate()))
            .toList());
    }

    static ExportMonetaryAmount toMonetaryAmount(MonetaryAmount monetaryAmount) {
        if (Objects.isNull(monetaryAmount)) {
            return null;
        }

        return new ExportMonetaryAmount(monetaryAmount.getAmount(),
            Objects.nonNull(monetaryAmount.getCurrency()) ?
                monetaryAmount.getCurrency().getCode() : null);
    }

    static List<String> toList(Set<String> values) {
        return Objects.nonNull(values) ? new ArrayList<>(values) : new ArrayList<>();
    }

    private static ExportProjectPersonContribution toPersonContribution(
        ProjectExportSource.PersonContributionRecord contribution) {
        var exportContribution = new ExportProjectPersonContribution();

        exportContribution.setDisplayName(contribution.displayName());
        exportContribution.setPerson(toPerson(contribution.person()));
        if (Objects.nonNull(contribution.orderNumber())) {
            exportContribution.setOrderNumber(contribution.orderNumber());
        }
        exportContribution.setDeclaredContributions(contribution.institutionIds());
        exportContribution.setContributionType(contribution.contributionType());
        exportContribution.setInvestigationRole(contribution.investigationRole());
        exportContribution.setDateFrom(FlexibleDate.validCopyOf(contribution.dateFrom()));
        exportContribution.setDateTo(FlexibleDate.validCopyOf(contribution.dateTo()));

        return exportContribution;
    }

    private static ExportPerson toPerson(Person person) {
        if (Objects.isNull(person)) {
            return null;
        }

        var exportPerson = new ExportPerson();
        exportPerson.setDatabaseId(person.getId());
        exportPerson.setOldIds(person.getOldIds());
        exportPerson.setName(new ExportPersonName(person.getName().getFirstname(),
            person.getName().getOtherName(), person.getName().getLastname()));
        exportPerson.setOrcid(person.getOrcid());
        exportPerson.setScopusAuthorId(person.getScopusAuthorId());
        exportPerson.setOpenAlexId(person.getOpenAlexId());
        exportPerson.setDeleted(isTombstone(person));

        return exportPerson;
    }

    private static ExportProjectOrganisationContribution toOrganisationContribution(
        ProjectExportSource.OrganisationContributionRecord contribution) {
        var exportContribution = new ExportProjectOrganisationContribution();

        if (Objects.nonNull(contribution.organisationUnit())) {
            exportContribution.setOrganisationUnit(
                ExportOrganisationUnitConverter.toCommonExportModel(
                    contribution.organisationUnit(), false));
        }

        exportContribution.setDisplayName(
            ExportMultilingualContentConverter.toCommonExportModel(contribution.displayName()));
        exportContribution.setOrderNumber(contribution.orderNumber());
        exportContribution.setContributionType(contribution.contributionType());
        exportContribution.setDateFrom(FlexibleDate.validCopyOf(contribution.dateFrom()));
        exportContribution.setDateTo(FlexibleDate.validCopyOf(contribution.dateTo()));

        return exportContribution;
    }

    public static Project toOpenaireModel(ExportProject exportProject,
                                          boolean supportLegacyIdentifiers,
                                          List<String> supportedLanguages) {
        var project = new Project();

        project.setOldId(oaiReference("Projects", exportProject.getOldIds(),
            exportProject.getDatabaseId(), supportLegacyIdentifiers));

        ExportMultilingualContentConverter.setFieldFromPriorityContent(
            exportProject.getNameAbbreviation().stream(),
            Function.identity(),
            project::setAcronym
        );

        project.setTitle(
            ExportMultilingualContentConverter.toOpenaireModel(exportProject.getName()));

        var identifiers = new ArrayList<Identifier>();
        addIdentifier(identifiers, exportProject.getNationalId(), PROJECT_REFERENCE_TYPE);
        addIdentifier(identifiers, exportProject.getDoi(), DOI_TYPE);
        project.setIdentifiers(nullIfEmpty(identifiers));

        project.setStartDate(isoStartDate(exportProject.getDateFrom()));
        project.setEndDate(isoEndDate(exportProject.getDateTo()));
        project.setConsortium(toConsortium(exportProject, supportLegacyIdentifiers));
        project.setTeam(toTeam(exportProject, supportLegacyIdentifiers));
        project.setFunded(toFunded(exportProject, supportLegacyIdentifiers));
        project.setKeywords(toKeywords(exportProject.getKeywords()));
        project.setDescription(
            ExportMultilingualContentConverter.toOpenaireModel(exportProject.getDescription()));

        return project;
    }

    public static DC toDCModel(ExportProject exportProject, boolean supportLegacyIdentifiers,
                               List<String> supportedLanguages) {
        var dcProject = new DC();
        dcProject.getSource().add(repositoryName);
        dcProject.getType().add(new DCType("PROJECT", null, null));

        if (supportLegacyIdentifiers && Objects.nonNull(exportProject.getOldIds()) &&
            !exportProject.getOldIds().isEmpty()) {
            dcProject.getIdentifier().add(
                legacyIdentifierPrefix + exportProject.getOldIds().stream().findFirst().get());
        }

        dcProject.getIdentifier().add(identifierPrefix + exportProject.getDatabaseId());

        if (StringUtil.valueExists(exportProject.getNationalId())) {
            dcProject.getIdentifier().add(exportProject.getNationalId());
        }

        if (StringUtil.valueExists(exportProject.getDoi())) {
            dcProject.getIdentifier().add("https://doi.org/" + exportProject.getDoi());
        }

        CollectionOperations.getIntersection(clientLanguages, supportedLanguages).forEach(lang -> {
            dcProject.getIdentifier()
                .add(baseFrontendUrl + lang + "/project/" + exportProject.getDatabaseId());
        });

        addContentToList(
            exportProject.getName(),
            ExportMultilingualContent::getContent,
            ExportMultilingualContent::getLanguageTag,
            (content, languageTag) -> dcProject.getTitle()
                .add(new DCMultilingualContent(content, languageTag))
        );

        addContentToList(
            exportProject.getNameAbbreviation(),
            ExportMultilingualContent::getContent,
            ExportMultilingualContent::getLanguageTag,
            (content, languageTag) -> dcProject.getTitle()
                .add(new DCMultilingualContent(content, languageTag))
        );

        addContentToList(
            exportProject.getDescription(),
            ExportMultilingualContent::getContent,
            ExportMultilingualContent::getLanguageTag,
            (content, languageTag) -> dcProject.getDescription()
                .add(new DCMultilingualContent(content, languageTag))
        );

        addContentToList(
            exportProject.getKeywords(),
            keywordSet -> keywordSet.getContent().replace("\n", "; "),
            ExportMultilingualContent::getLanguageTag,
            (content, languageTag) -> dcProject.getSubject()
                .add(new DCMultilingualContent(content, languageTag))
        );

        exportProject.getPersons().forEach(contribution -> {
            var name = contributionName(contribution);

            if (Objects.nonNull(name)) {
                dcProject.getContributor().add(new Contributor(name, null, null));
            }
        });

        exportProject.getOrganisations().forEach(contribution -> {
            var name = priorityContent(contribution.getDisplayName());

            if (Objects.isNull(name) && Objects.nonNull(contribution.getOrganisationUnit())) {
                name = priorityContent(contribution.getOrganisationUnit().getName());
            }

            if (Objects.nonNull(name)) {
                dcProject.getPublisher().add(new DCMultilingualContent(name, null));
            }
        });

        addDate(dcProject.getDate(), exportProject.getDateFrom());
        addDate(dcProject.getDate(), exportProject.getDateTo());

        return dcProject;
    }

    public static Dim toDIMModel(ExportProject exportProject, boolean supportLegacyIdentifiers,
                                 List<String> supportedLanguages) {
        var dimProject = new Dim();

        if (supportLegacyIdentifiers && Objects.nonNull(exportProject.getOldIds()) &&
            !exportProject.getOldIds().isEmpty()) {
            dimProject.getFields().add(
                new DimField("dc", "identifier", "internal", null, null, null,
                    legacyIdentifierPrefix +
                        exportProject.getOldIds().stream().findFirst().get()));
        } else {
            dimProject.getFields().add(
                new DimField("dc", "identifier", "internal", null, null, null,
                    identifierPrefix + exportProject.getDatabaseId()));
        }

        dimProject.getFields()
            .add(new DimField("dc", "type", null, null, null, null, "PROJECT"));

        if (StringUtil.valueExists(exportProject.getNationalId())) {
            dimProject.getFields().add(new DimField("dc", "identifier", "other", null, null, null,
                exportProject.getNationalId()));
        }

        if (StringUtil.valueExists(exportProject.getDoi())) {
            dimProject.getFields().add(new DimField("dc", "identifier", "doi", null, null, null,
                exportProject.getDoi()));
        }

        addDimContent(dimProject, "title", null, exportProject.getName());
        addDimContent(dimProject, "title", "alternative", exportProject.getNameAbbreviation());
        addDimContent(dimProject, "description", "abstract", exportProject.getDescription());
        addDimContent(dimProject, "subject", null, exportProject.getKeywords());

        exportProject.getPersons().forEach(contribution -> {
            var name = contributionName(contribution);

            if (Objects.nonNull(name)) {
                dimProject.getFields().add(
                    new DimField("dc", "contributor", null, null, null, null, name));
            }
        });

        addDimDate(dimProject, exportProject.getDateFrom());
        addDimDate(dimProject, exportProject.getDateTo());

        return dimProject;
    }

    private static Consortium toConsortium(ExportProject exportProject,
                                           boolean supportLegacyIdentifiers) {
        var coordinators = new ArrayList<ParticipantReference>();
        var partners = new ArrayList<ParticipantReference>();
        var contractors = new ArrayList<ParticipantReference>();
        var inKindContributors = new ArrayList<ParticipantReference>();
        var members = new ArrayList<ParticipantReference>();

        for (var contribution : exportProject.getOrganisations()) {
            var reference = organisationParticipant(contribution.getOrganisationUnit(),
                priorityContent(contribution.getDisplayName()), supportLegacyIdentifiers);

            if (Objects.isNull(reference) || Objects.isNull(contribution.getContributionType())) {
                continue;
            }

            switch (contribution.getContributionType()) {
                case COORDINATOR -> coordinators.add(reference);
                case PARTNER -> partners.add(reference);
                case CONTRACTOR -> contractors.add(reference);
                case INKIND_CONTRIBUTOR -> inKindContributors.add(reference);
                case CONSORTIUM_MEMBER -> members.add(reference);
                default -> {
                }
            }
        }

        if (coordinators.isEmpty() && partners.isEmpty() && contractors.isEmpty() &&
            inKindContributors.isEmpty() && members.isEmpty()) {
            return null;
        }

        var consortium = new Consortium();
        consortium.setCoordinators(nullIfEmpty(coordinators));
        consortium.setPartners(nullIfEmpty(partners));
        consortium.setContractors(nullIfEmpty(contractors));
        consortium.setInKindContributors(nullIfEmpty(inKindContributors));
        consortium.setMembers(nullIfEmpty(members));

        return consortium;
    }

    private static Team toTeam(ExportProject exportProject, boolean supportLegacyIdentifiers) {
        var principalInvestigators = new ArrayList<ParticipantReference>();
        var contacts = new ArrayList<ParticipantReference>();
        var members = new ArrayList<ParticipantReference>();

        for (var contribution : exportProject.getPersons()) {
            var reference = personParticipant(contribution.getPerson(),
                contribution.getDisplayName(), supportLegacyIdentifiers);

            if (Objects.isNull(reference) || Objects.isNull(contribution.getContributionType())) {
                continue;
            }

            switch (contribution.getContributionType()) {
                case PRINCIPLE_INVESTIGATOR -> principalInvestigators.add(reference);
                case CONTACT -> contacts.add(reference);
                case TEAM_MEMBER -> members.add(reference);
                default -> {
                }
            }
        }

        if (principalInvestigators.isEmpty() && contacts.isEmpty() && members.isEmpty()) {
            return null;
        }

        var team = new Team();
        team.setPrincipalInvestigators(nullIfEmpty(principalInvestigators));
        team.setContacts(nullIfEmpty(contacts));
        team.setMembers(nullIfEmpty(members));

        return team;
    }

    private static List<Funded> toFunded(ExportProject exportProject,
                                         boolean supportLegacyIdentifiers) {
        if (Objects.isNull(exportProject.getFundingIds()) ||
            exportProject.getFundingIds().isEmpty()) {
            return null;
        }

        var query = new Query();
        query.addCriteria(Criteria.where("deleted").is(false));
        query.addCriteria(Criteria.where("database_id").in(exportProject.getFundingIds()));

        var funded = new ArrayList<Funded>();

        for (var funding : mongoTemplate.find(query, ExportFunding.class)) {
            var fundingStub = new Funding();
            fundingStub.setOldId(oaiReference("Fundings", funding.getOldIds(),
                funding.getDatabaseId(), supportLegacyIdentifiers));

            var as = new FundedAs();
            as.setFunding(fundingStub);

            var entry = new Funded();
            entry.setBy(
                organisationParticipant(funding.getFunder(), null, supportLegacyIdentifiers));
            entry.setAs(as);

            funded.add(entry);
        }

        return nullIfEmpty(funded);
    }

    static ParticipantReference organisationParticipant(ExportOrganisationUnit organisationUnit,
                                                        String displayName,
                                                        boolean supportLegacyIdentifiers) {
        if (Objects.isNull(organisationUnit) ||
            Objects.isNull(organisationUnit.getDatabaseId())) {
            return null;
        }

        var orgUnit = new OrgUnit();
        orgUnit.setOldId(oaiReference("Orgunits", organisationUnit.getOldIds(),
            organisationUnit.getDatabaseId(), supportLegacyIdentifiers));

        var reference = new ParticipantReference();
        reference.setDisplayName(displayName);
        reference.setOrgUnit(orgUnit);

        return reference;
    }

    static ParticipantReference personParticipant(ExportPerson exportPerson, String displayName,
                                                  boolean supportLegacyIdentifiers) {
        if (Objects.isNull(exportPerson) || Objects.isNull(exportPerson.getDatabaseId()) ||
            Boolean.TRUE.equals(exportPerson.getDeleted())) {
            return null;
        }

        var person = new rs.teslaris.core.model.oaipmh.person.Person();
        person.setOldId(oaiReference("Persons", exportPerson.getOldIds(),
            exportPerson.getDatabaseId(), supportLegacyIdentifiers));

        var reference = new ParticipantReference();
        reference.setDisplayName(displayName);
        reference.setPerson(person);

        return reference;
    }

    static String oaiReference(String setSpec, Set<Integer> oldIds, Integer databaseId,
                               boolean supportLegacyIdentifiers) {
        if (supportLegacyIdentifiers && Objects.nonNull(oldIds) && !oldIds.isEmpty()) {
            return setSpec + "/" + legacyIdentifierPrefix + oldIds.stream().findFirst().get();
        }

        return setSpec + "/" + IdentifierUtil.identifierPrefix + databaseId;
    }

    static void addIdentifier(List<Identifier> identifiers, String value, String type) {
        if (StringUtil.valueExists(value)) {
            identifiers.add(new Identifier(value, type));
        }
    }

    static List<MultilingualContent> toKeywords(List<ExportMultilingualContent> keywords) {
        if (Objects.isNull(keywords) || keywords.isEmpty()) {
            return null;
        }

        var converted = new ArrayList<MultilingualContent>();
        keywords.forEach(mc -> converted.add(
            new MultilingualContent(mc.getLanguageTag().toLowerCase(),
                mc.getContent().replace("\n", ";"))));

        return converted;
    }

    static String priorityContent(List<ExportMultilingualContent> content) {
        if (Objects.isNull(content)) {
            return null;
        }

        return content.stream().min(Comparator.comparingInt(ExportMultilingualContent::getPriority))
            .map(ExportMultilingualContent::getContent).orElse(null);
    }

    static String isoDate(FlexibleDate date) {
        return FlexibleDate.toISOString(date);
    }

    static String isoStartDate(FlexibleDate date) {
        var start = FlexibleDate.toLocalDate(date);
        return Objects.nonNull(start) ? DateTimeFormatter.ISO_LOCAL_DATE.format(start) : null;
    }

    static String isoEndDate(FlexibleDate date) {
        var end = FlexibleDate.toLocalDateEnd(date);
        return Objects.nonNull(end) ? DateTimeFormatter.ISO_LOCAL_DATE.format(end) : null;
    }

    static void addDate(List<String> dates, FlexibleDate date) {
        var isoDate = isoDate(date);
        if (Objects.nonNull(isoDate)) {
            dates.add(isoDate);
        }
    }

    static void addDimDate(Dim dim, FlexibleDate date) {
        var isoDate = isoDate(date);
        if (Objects.nonNull(isoDate)) {
            dim.getFields().add(new DimField("dc", "date", null, null, null, null, isoDate));
        }
    }

    static void addDimContent(Dim dim, String element, String qualifier,
                              List<ExportMultilingualContent> content) {
        addContentToList(
            content,
            ExportMultilingualContent::getContent,
            ExportMultilingualContent::getLanguageTag,
            (value, languageTag) -> dim.getFields().add(
                new DimField("dc", element, qualifier, languageTag, null, null, value))
        );
    }

    static <T> List<T> nullIfEmpty(List<T> values) {
        return values.isEmpty() ? null : values;
    }

    private static String contributionName(ExportProjectPersonContribution contribution) {
        if (StringUtil.valueExists(contribution.getDisplayName())) {
            return StringUtil.formatNameToLastNameFirst(contribution.getDisplayName());
        }

        if (Objects.isNull(contribution.getPerson()) ||
            Objects.isNull(contribution.getPerson().getName())) {
            return null;
        }

        var name = contribution.getPerson().getName();

        return StringUtil.formatNameToLastNameFirst(
            name.getFirstName() + " " + name.getLastName());
    }
}
