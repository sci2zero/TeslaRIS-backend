package rs.teslaris.exporter.model.converter.skgif;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;
import rs.teslaris.core.model.skgif.agent.Agent;
import rs.teslaris.core.model.skgif.agent.SKGIFAffiliation;
import rs.teslaris.core.model.skgif.agent.SKGIFOrganisation;
import rs.teslaris.core.model.skgif.agent.SKGIFPerson;
import rs.teslaris.core.model.skgif.agent.TimePeriod;
import rs.teslaris.core.model.skgif.common.SKGIFIdentifier;
import rs.teslaris.core.util.language.LanguageAbbreviations;
import rs.teslaris.core.util.search.StringUtil;
import rs.teslaris.exporter.model.common.ExportMultilingualContent;
import rs.teslaris.exporter.model.common.ExportOrganisationUnit;
import rs.teslaris.exporter.model.common.ExportPerson;
import rs.teslaris.exporter.util.skgif.SKGIFLocalIdentifier;

public class AgentConverter extends BaseConverter {

    // The role has to be a term of the SKG-IF vocabulary, so the employment name is not used.
    private static final String AFFILIATION_ROLE = "affiliate";

    public static List<Agent> toSKGIF(ExportPerson person) {
        var organisations = new ArrayList<SKGIFOrganisation>();

        var affiliations = person.getEmployments().stream()
            .map(employment -> {
                var institution = employment.getEmploymentInstitution();

                // An external institution has only a display name.
                String affiliationName = extractTitleFromMC(Objects.nonNull(institution) ?
                    institution.getName() : employment.getDisplayOrganisationUnit());

                var institutionId =
                    Objects.nonNull(institution) ? institution.getDatabaseId() : null;
                if (Objects.nonNull(institutionId)) {
                    organisations.addAll(toSKGIF(employment.getEmploymentInstitution()));
                }

                return SKGIFAffiliation.builder()
                    .affiliation(
                        agentReference(institutionId, affiliationName, "organisation"))
                    .role(AFFILIATION_ROLE)
                    .period(new TimePeriod(
                        Objects.nonNull(employment.getDateFrom()) ?
                            employment.getDateFrom().atStartOfDay() : null,
                        Objects.nonNull(employment.getDateTo()) ?
                            employment.getDateTo().atTime(23, 59) : null
                    ))
                    .build();
            })
            .collect(Collectors.toList());

        var identifiers = getPersonIdentifiers(person);

        var response = new ArrayList<Agent>(List.of(SKGIFPerson.builder()
            .localIdentifier(SKGIFLocalIdentifier.of(SKGIFLocalIdentifier.PERSON,
                person.getDatabaseId()))
            .entityType("person")
            .name(person.getName().toString())
            .identifiers(identifiers)
            .givenName(person.getName().getFirstName())
            .familyName(person.getName().getLastName())
            .affiliations(affiliations)
            .build()));

        response.addAll(organisations);

        return response;
    }

    public static List<SKGIFOrganisation> toSKGIF(ExportOrganisationUnit institution) {
        var institutionName = extractTitleFromMC(institution.getName());
        var institutionNameAbbreviation = extractTitleFromMC(institution.getNameAbbreviation());

        var otherNames = Optional.ofNullable(institution.getName())
            .orElse(Collections.emptyList())
            .stream()
            .filter(Objects::nonNull)
            .filter(mc ->
                !LanguageAbbreviations.ENGLISH.equalsIgnoreCase(mc.getLanguageTag()) &&
                    !mc.getContent().equals(institutionName))
            .map(ExportMultilingualContent::getContent)
            .filter(Objects::nonNull)
            .collect(Collectors.toCollection(ArrayList::new));

        var identifiers = new ArrayList<SKGIFIdentifier>();
        if (StringUtil.valueExists(institution.getScopusAfid())) {
            identifiers.add(new SKGIFIdentifier("url",
                "https://www.scopus.com/pages/organization/" + institution.getScopusAfid()));
        }

        if (StringUtil.valueExists(institution.getRor())) {
            identifiers.add(new SKGIFIdentifier("ror", institution.getRor()));
        }

        if (StringUtil.valueExists(institution.getOpenAlex())) {
            identifiers.add(new SKGIFIdentifier("openalex", institution.getOpenAlex()));
        }

        var website = "";
        if (Objects.nonNull(institution.getUris()) && !institution.getUris().isEmpty()) {
            website = institution.getUris().getFirst();
        }

        return List.of(SKGIFOrganisation.builder()
            .localIdentifier(SKGIFLocalIdentifier.of(SKGIFLocalIdentifier.ORGANISATION,
                institution.getDatabaseId()))
            .entityType("organisation")
            .name(institutionName)
            .otherNames(otherNames)
            .shortName(institutionNameAbbreviation)
            .website(website.isBlank() ? null : website)
            .country(institution.getCountry())
            .identifiers(identifiers)
            .types(List.of("research"))
            .build());
    }

    public static List<SKGIFIdentifier> getPersonIdentifiers(ExportPerson person) {
        var identifiers = new ArrayList<SKGIFIdentifier>();
        if (StringUtil.valueExists(person.getOrcid())) {
            identifiers.add(new SKGIFIdentifier("orcid", person.getOrcid()));
        }

        if (StringUtil.valueExists(person.getOpenAlexId())) {
            identifiers.add(new SKGIFIdentifier("openalex", person.getOpenAlexId()));
        }

        if (StringUtil.valueExists(person.getScopusAuthorId())) {
            identifiers.add(new SKGIFIdentifier("url",
                "https://www.scopus.com/authid/detail.uri?authorId=" + person.getScopusAuthorId()));
        }

        return identifiers;
    }
}
