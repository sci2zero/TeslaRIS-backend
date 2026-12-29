package rs.teslaris.exporter.model.converter.skgif;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;
import rs.teslaris.core.model.project.OrganisationUnitProjectContributionType;
import rs.teslaris.core.model.project.PersonProjectContributionType;
import rs.teslaris.core.model.skgif.agent.SKGIFOrganisation;
import rs.teslaris.core.model.skgif.common.SKGIFIdentifier;
import rs.teslaris.core.model.skgif.grant.Grant;
import rs.teslaris.core.model.skgif.grant.GrantContribution;
import rs.teslaris.core.model.skgif.grant.GrantDuration;
import rs.teslaris.core.util.persistence.IdentifierUtil;
import rs.teslaris.core.util.search.StringUtil;
import rs.teslaris.exporter.model.common.ExportEntityIdentifier;
import rs.teslaris.exporter.model.common.ExportFunding;
import rs.teslaris.exporter.model.common.ExportMonetaryAmount;
import rs.teslaris.exporter.model.common.ExportMultilingualContent;
import rs.teslaris.exporter.model.common.ExportProject;
import rs.teslaris.exporter.util.skgif.SKGIFLocalIdentifier;

public class GrantConverter extends BaseConverter {

    private static final String DISPLAYED_FUNDER_PREFIX = "displayed-funder-";

    private static final List<OrganisationUnitProjectContributionType> BENEFICIARY_TYPES =
        List.of(OrganisationUnitProjectContributionType.COORDINATOR,
            OrganisationUnitProjectContributionType.PARTNER,
            OrganisationUnitProjectContributionType.CONSORTIUM_MEMBER);


    public static List<Grant> toSKGIF(ExportFunding funding) {
        var grant = new Grant();
        var project = funding.getProject();

        grant.setLocalIdentifier(
            SKGIFLocalIdentifier.of(SKGIFLocalIdentifier.GRANT, funding.getDatabaseId()));
        grant.setEntityType("grant");

        if (StringUtil.valueExists(funding.getGrantAgreementId())) {
            grant.setGrantNumber(funding.getGrantAgreementId());
        }

        var uris = getUris(funding, project);
        populateGrantIdentifiers(grant.getIdentifiers(), funding, project, uris);

        grant.setTitles(toLanguageMap(
            firstNonEmpty(funding.getName(), projectField(project, ExportProject::getName))));
        grant.setAbstracts(toLanguageMap(firstNonEmpty(funding.getDescription(),
            projectField(project, ExportProject::getDescription))));

        var acronym = extractTitleFromMC(firstNonEmpty(funding.getNameAbbreviation(),
            projectField(project, ExportProject::getNameAbbreviation)));
        if (StringUtil.valueExists(acronym)) {
            grant.setAcronym(acronym);
        }

        grant.setFundingAgency(getFundingAgency(funding));
        grant.setFundingStream(getFundingStream(funding));
        setFundedAmount(grant, funding.getAmount());
        grant.setKeywords(getKeywords(funding, project));
        grant.setDuration(getDuration(funding, project));

        if (!uris.isEmpty()) {
            grant.setWebsite(uris.getFirst());
        }

        grant.setBeneficiaries(getBeneficiaries(project));
        grant.setContributions(getContributions(project));

        return List.of(grant);
    }

    private static List<String> getUris(ExportFunding funding, ExportProject project) {
        var uris = new LinkedHashSet<String>();

        if (Objects.nonNull(funding.getUris())) {
            uris.addAll(funding.getUris());
        }

        if (Objects.nonNull(project) && Objects.nonNull(project.getUris())) {
            uris.addAll(project.getUris());
        }

        uris.removeIf(uri -> !StringUtil.valueExists(uri));

        return new ArrayList<>(uris);
    }

    private static void populateGrantIdentifiers(List<SKGIFIdentifier> identifiers,
                                                 ExportFunding funding, ExportProject project,
                                                 List<String> uris) {
        if (StringUtil.valueExists(funding.getDoi())) {
            identifiers.add(new SKGIFIdentifier("doi", funding.getDoi()));
        }

        if (Objects.nonNull(project)) {
            if (StringUtil.valueExists(project.getRaid())) {
                identifiers.add(new SKGIFIdentifier("raid", project.getRaid()));
            }

            if (StringUtil.valueExists(project.getNationalId())) {
                identifiers.add(new SKGIFIdentifier("national_id", project.getNationalId()));
            }
        }

        addConfiguredIdentifiers(identifiers, funding.getIdentifiers());
        addConfiguredIdentifiers(identifiers,
            projectField(project, ExportProject::getIdentifiers));

        // The spec allows a single website, so the remaining addresses are kept as identifiers.
        uris.stream().skip(1)
            .forEach(uri -> identifiers.add(new SKGIFIdentifier("url", uri)));
    }

    private static void addConfiguredIdentifiers(List<SKGIFIdentifier> identifiers,
                                                 List<ExportEntityIdentifier> configured) {
        if (Objects.isNull(configured)) {
            return;
        }

        configured.stream()
            .filter(Objects::nonNull)
            .filter(identifier -> StringUtil.valueExists(identifier.getCode()) &&
                StringUtil.valueExists(identifier.getValue()))
            .forEach(identifier -> identifiers.add(
                new SKGIFIdentifier(identifier.getCode(), identifier.getValue())));
    }

    private static SKGIFOrganisation getFundingAgency(ExportFunding funding) {
        if (Objects.nonNull(funding.getFunder())) {
            return AgentConverter.toSKGIF(funding.getFunder()).getFirst();
        }

        var displayFunder = extractTitleFromMC(funding.getDisplayFunder());
        if (!StringUtil.valueExists(displayFunder)) {
            return null;
        }

        // A nested organisation must have an identifier, so this generated one does not resolve.
        var fundingAgency = new SKGIFOrganisation();
        fundingAgency.setLocalIdentifier(IdentifierUtil.identifierPrefix +
            DISPLAYED_FUNDER_PREFIX + funding.getDatabaseId());
        fundingAgency.setName(displayFunder);
        fundingAgency.setTypes(List.of("funder"));

        return fundingAgency;
    }

    private static String getFundingStream(ExportFunding funding) {
        var fundingStream = extractTitleFromMC(
            firstNonEmpty(funding.getFundingProgramName(), funding.getFundingCallName(),
                funding.getDisplayProgram(), funding.getDisplayCall()));

        return StringUtil.valueExists(fundingStream) ? fundingStream : null;
    }

    private static void setFundedAmount(Grant grant, ExportMonetaryAmount amount) {
        if (Objects.isNull(amount) || !StringUtil.valueExists(amount.getCurrencyCode())) {
            return;
        }

        grant.setCurrency(amount.getCurrencyCode());
        grant.setFundedAmount(Math.round(amount.getAmount()));
    }

    private static List<String> getKeywords(ExportFunding funding, ExportProject project) {
        var keywords = firstNonEmpty(funding.getKeywords(),
            projectField(project, ExportProject::getKeywords));

        if (Objects.isNull(keywords)) {
            return null;
        }

        return keywords.stream()
            .filter(Objects::nonNull)
            .map(ExportMultilingualContent::getContent)
            .filter(StringUtil::valueExists)
            .distinct()
            .toList();
    }

    private static GrantDuration getDuration(ExportFunding funding, ExportProject project) {
        var start = toStartDateTime(Objects.nonNull(funding.getDateFrom()) ?
            funding.getDateFrom() : projectField(project, ExportProject::getDateFrom));

        if (Objects.isNull(start)) {
            return null;
        }

        var end = toEndDateTime(Objects.nonNull(funding.getDateTo()) ?
            funding.getDateTo() : projectField(project, ExportProject::getDateTo));

        return new GrantDuration(start.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME),
            Objects.nonNull(end) ? end.format(DateTimeFormatter.ISO_LOCAL_DATE_TIME) : null);
    }

    private static List<Object> getBeneficiaries(ExportProject project) {
        if (Objects.isNull(project) || Objects.isNull(project.getOrganisations())) {
            return null;
        }

        return project.getOrganisations().stream()
            .filter(Objects::nonNull)
            .filter(contribution -> BENEFICIARY_TYPES.contains(contribution.getContributionType()))
            .map(contribution -> agentReference(
                Objects.nonNull(contribution.getOrganisationUnit()) ?
                    contribution.getOrganisationUnit().getDatabaseId() : null,
                extractTitleFromMC(contribution.getDisplayName()), "organisation"))
            .filter(Objects::nonNull)
            .distinct()
            .toList();
    }

    private static List<GrantContribution> getContributions(ExportProject project) {
        if (Objects.isNull(project) || Objects.isNull(project.getPersons())) {
            return null;
        }

        var contributions = new ArrayList<GrantContribution>();

        project.getPersons().stream().filter(Objects::nonNull).forEach(personContribution -> {
            var role = getContributionRole(personContribution.getContributionType());
            if (Objects.isNull(role)) {
                return;
            }

            var by = agentReference(Objects.nonNull(personContribution.getPerson()) ?
                    personContribution.getPerson().getDatabaseId() : null,
                personContribution.getDisplayName(), "person");

            if (Objects.isNull(by)) {
                return;
            }

            contributions.add(new GrantContribution(by,
                getDeclaredAffiliations(personContribution.getDeclaredContributions()),
                List.of(role)));
        });

        return contributions;
    }

    private static List<String> getDeclaredAffiliations(List<Integer> declaredContributions) {
        if (Objects.isNull(declaredContributions) || declaredContributions.isEmpty()) {
            return null;
        }

        return declaredContributions.stream()
            .filter(Objects::nonNull)
            .map(institutionId -> SKGIFLocalIdentifier.of(SKGIFLocalIdentifier.ORGANISATION,
                institutionId))
            .distinct()
            .toList();
    }

    private static String getContributionRole(PersonProjectContributionType contributionType) {
        if (Objects.isNull(contributionType)) {
            return null;
        }

        return switch (contributionType) {
            case PRINCIPLE_INVESTIGATOR -> "project leader";
            case TEAM_MEMBER, PARTICIPATION -> "project member";
            default -> null;
        };
    }

    private static <T> T projectField(ExportProject project,
                                      Function<ExportProject, T> getter) {
        return Objects.nonNull(project) ? getter.apply(project) : null;
    }

    @SafeVarargs
    private static <T> List<T> firstNonEmpty(List<T>... candidates) {
        for (var candidate : candidates) {
            if (Objects.nonNull(candidate) && !candidate.isEmpty()) {
                return candidate;
            }
        }

        return null;
    }

}
