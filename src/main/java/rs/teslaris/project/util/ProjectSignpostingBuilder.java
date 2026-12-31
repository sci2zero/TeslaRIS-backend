package rs.teslaris.project.util;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import rs.teslaris.core.dto.funding.FundingDTO;
import rs.teslaris.core.dto.project.ProjectDTO;
import rs.teslaris.core.model.commontypes.AccessLevel;
import rs.teslaris.core.model.funding.FundingType;
import rs.teslaris.core.model.identifier.EntityIdentifier;
import rs.teslaris.core.util.persistence.IdentifierUtil;
import rs.teslaris.core.util.search.StringUtil;
import rs.teslaris.core.util.signposting.FairSignpostingL1Utility;
import rs.teslaris.core.util.signposting.FairSignpostingL2Utility;
import rs.teslaris.core.util.signposting.FairSignpostingLinksetUtility;
import rs.teslaris.core.util.signposting.FairSignpostingLinksetUtility.LinkEntry;
import rs.teslaris.core.util.signposting.LinksetFormat;
import rs.teslaris.core.util.visibility.ClientVisibility;
import rs.teslaris.project.indexrepository.funding.FundingIndexRepository;
import rs.teslaris.project.model.funding.Funding;
import rs.teslaris.project.repository.funding.FundingRepository;
import rs.teslaris.project.repository.identifier.FundingIdentifierRepository;
import rs.teslaris.project.repository.identifier.ProjectIdentifierRepository;

@Component
@RequiredArgsConstructor
public class ProjectSignpostingBuilder {

    private static final String PROJECT_API_PATH = "/api/project";

    private static final String FUNDING_API_PATH = "/api/funding";

    private static final String TURTLE_MEDIA_TYPE = "text/turtle";

    private final ProjectIdentifierRepository projectIdentifierRepository;

    private final FundingIdentifierRepository fundingIdentifierRepository;

    private final FundingRepository fundingRepository;

    private final FundingIndexRepository fundingIndexRepository;

    @Value("${export.base.url}")
    private String baseUrl;

    @Value("${frontend.application.address}")
    private String frontendUrl;

    @Value("${default.locale}")
    private String defaultLocale;


    public HttpHeaders buildProjectHeaders(ProjectDTO project) {
        return buildHeaders(buildProjectLinks(project), PROJECT_API_PATH, project.getId());
    }

    public HttpHeaders buildFundingHeaders(FundingDTO funding) {
        return buildHeaders(buildFundingLinks(funding), FUNDING_API_PATH, funding.getId());
    }

    public String buildProjectLinkset(ProjectDTO project, LinksetFormat format) {
        return buildLinkset(buildProjectLinks(project), landingPageUrl("project", project.getId()),
            format);
    }

    public String buildFundingLinkset(FundingDTO funding, LinksetFormat format) {
        return buildLinkset(buildFundingLinks(funding), landingPageUrl("funding", funding.getId()),
            format);
    }

    private List<LinkEntry> buildProjectLinks(ProjectDTO project) {
        var anchor = landingPageUrl("project", project.getId());
        var links = new ArrayList<LinkEntry>();

        links.add(new LinkEntry("https://schema.org/ResearchProject", "type", null, anchor));

        var persistentUrls = new ArrayList<String>();
        addResolvableUrl(persistentUrls, "https://doi.org/", project.getDoi());
        addResolvableUrl(persistentUrls, "https://raid.org/", project.getRaid());
        addIdentifierLinks(links, persistentUrls,
            projectIdentifierRepository.findIdentifiersForProjectAndIdentifierAccessLevel(
                project.getId(), AccessLevel.OPEN), anchor);

        links.add(new LinkEntry(baseUrl + PROJECT_API_PATH + "/" + project.getId(), "describedby",
            MediaType.APPLICATION_JSON_VALUE, anchor));

        fundingRepository.findByProjectId(project.getId()).stream()
            .filter(funding -> ClientVisibility.isPubliclyVisible(
                funding.getPublicationCandidate(),
                () -> fundingIndexRepository.findFundingIndexByDatabaseId(funding.getId())))
            .filter(funding -> hasGrant(funding.getFundingTypes(), funding.getDateAwarded()))
            .sorted(Comparator.comparing(Funding::getId))
            .forEach(funding -> links.add(new LinkEntry(grantUrl(funding.getId()), "related",
                MediaType.APPLICATION_JSON_VALUE, anchor)));

        return links;
    }

    private List<LinkEntry> buildFundingLinks(FundingDTO funding) {
        var anchor = landingPageUrl("funding", funding.getId());
        var links = new ArrayList<LinkEntry>();

        links.add(new LinkEntry("https://schema.org/Grant", "type", null, anchor));

        var persistentUrls = new ArrayList<String>();
        addResolvableUrl(persistentUrls, "https://doi.org/", funding.getDoi());
        addIdentifierLinks(links, persistentUrls,
            fundingIdentifierRepository.findIdentifiersForFundingAndIdentifierAccessLevel(
                funding.getId(), AccessLevel.OPEN), anchor);

        links.add(new LinkEntry(baseUrl + FUNDING_API_PATH + "/" + funding.getId(), "describedby",
            MediaType.APPLICATION_JSON_VALUE, anchor));

        if (hasGrant(funding.getFundingTypes(), funding.getDateAwarded())) {
            var grantUrl = grantUrl(funding.getId());
            links.add(new LinkEntry(grantUrl, "describedby", MediaType.APPLICATION_JSON_VALUE,
                anchor));
            links.add(new LinkEntry(grantUrl + "?format=ttl", "describedby", TURTLE_MEDIA_TYPE,
                anchor));
        }

        return links;
    }

    private void addIdentifierLinks(List<LinkEntry> links, List<String> persistentUrls,
                                    List<? extends EntityIdentifier> identifiers, String anchor) {
        var citeAs = persistentUrls.isEmpty() ? anchor : persistentUrls.getFirst();
        links.add(new LinkEntry(citeAs, "cite-as", null, anchor));

        var relatedUrls = new ArrayList<>(persistentUrls);
        identifiers.stream()
            .map(this::resolvableUrl)
            .filter(Objects::nonNull)
            .forEach(relatedUrls::add);

        relatedUrls.stream()
            .distinct()
            .filter(url -> !url.equals(citeAs))
            .forEach(url -> links.add(
                new LinkEntry(url, "related", MediaType.TEXT_HTML_VALUE, anchor)));
    }

    private void addResolvableUrl(List<String> urls, String resolver, String value) {
        if (StringUtil.valueExists(value)) {
            urls.add(FairSignpostingL1Utility.buildSafeUri(resolver + value));
        }
    }

    private String resolvableUrl(EntityIdentifier entityIdentifier) {
        var identifier = entityIdentifier.getIdentifier();
        if (Objects.isNull(identifier)) {
            return null;
        }

        var url = IdentifierUtil.buildIdentifierUrl(identifier.getUrlTemplate(),
            identifier.getCode(), identifier.getValuePrefixedWithCode(),
            entityIdentifier.getValue());

        return Objects.isNull(url) ? null : FairSignpostingL1Utility.buildSafeUri(url);
    }

    private boolean hasGrant(Collection<FundingType> fundingTypes, Object dateAwarded) {
        return Objects.nonNull(dateAwarded) || Objects.isNull(fundingTypes) ||
            !fundingTypes.contains(FundingType.CALL);
    }

    private String grantUrl(Integer fundingId) {
        return FairSignpostingL1Utility.buildSafeUri(
            baseUrl + "/api/skg-if/grants/" + IdentifierUtil.typedIdentifier("grant", fundingId));
    }

    private String landingPageUrl(String path, Integer entityId) {
        return frontendUrl + defaultLocale + "/" + path + "/" + entityId;
    }

    private HttpHeaders buildHeaders(List<LinkEntry> links, String apiPath, Integer entityId) {
        var headers = new HttpHeaders();

        FairSignpostingLinksetUtility.addLinkHeaders(headers, links);
        FairSignpostingL1Utility.addLinksetReferences(headers, apiPath, String.valueOf(entityId));

        return headers;
    }

    private String buildLinkset(List<LinkEntry> links, String anchor, LinksetFormat format) {
        var linksetEntries = new ArrayList<LinkEntry>();
        linksetEntries.add(new LinkEntry("https://schema.org/AboutPage", "type", null, anchor));
        linksetEntries.addAll(links);

        links.stream()
            .filter(link -> link.rel().equals("describedby"))
            .forEach(link -> linksetEntries.add(
                new LinkEntry(anchor, "describes", MediaType.TEXT_HTML_VALUE, link.href())));

        return FairSignpostingL2Utility.serializeToLinksetFormat(linksetEntries, format);
    }
}
