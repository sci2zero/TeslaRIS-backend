package rs.teslaris.exporter.model.converter.skgif;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import rs.teslaris.core.model.skgif.common.SKGIFAccessRights;
import rs.teslaris.core.model.skgif.common.SKGIFIdentifier;
import rs.teslaris.core.model.skgif.researchproduct.SKGIFContribution;
import rs.teslaris.core.model.skgif.venue.Venue;
import rs.teslaris.core.util.search.StringUtil;
import rs.teslaris.exporter.model.common.ExportDocument;
import rs.teslaris.exporter.model.common.ExportPublicationType;
import rs.teslaris.exporter.util.skgif.SKGIFLocalIdentifier;

public class VenueConverter extends BaseConverter {

    public static List<Venue> toSKGIF(ExportDocument document) {
        var venue = new Venue();

        venue.setLocalIdentifier(
            SKGIFLocalIdentifier.ofVenue(document.getType(), document.getDatabaseId()));

        venue.setEntityType("venue");
        venue.setType(getEntityType(document.getType()));

        var identifiers = new ArrayList<SKGIFIdentifier>();
        populateIdentifiers(identifiers, document);
        venue.setIdentifiers(identifiers);

        venue.setTitle(extractTitleFromMC(document.getTitle()));

        if (Objects.nonNull(document.getAcronym()) && !document.getAcronym().isEmpty()) {
            venue.setAcronym(extractTitleFromMC(document.getAcronym()));
        }

        venue.setSeries(getSeriesName(document));

        if (StringUtil.valueExists(document.getDocumentDate())) {
            venue.setCreationDate(toDateTime(document.getDocumentDate()));
        }

        if (Objects.nonNull(document.getOpenAccess())) {
            venue.setAccessRights(
                new SKGIFAccessRights(document.getOpenAccess() ? "open" : "closed",
                    document.getOpenAccess() ? "Open Access" : "Closed Access"));
        }

        venue.setContributions(new ArrayList<>());
        document.getPublishers().forEach(publisher -> {
            var contribution = new SKGIFContribution();
            contribution.setBy(agentReference(publisher.getDatabaseId(),
                extractTitleFromMC(publisher.getName()), "organisation"));
            contribution.setRole("publisher");

            venue.getContributions().add(contribution);
        });

        document.getEditors().forEach(editor -> {
            var contribution = new SKGIFContribution();
            contribution.setBy(agentReference(
                Objects.nonNull(editor.getPerson()) ? editor.getPerson().getDatabaseId() : null,
                editor.getDisplayName(), "person"));
            contribution.setRole("editor");

            venue.getContributions().add(contribution);
        });

        document.getBoardMembers().forEach(boardMember -> {
            var contribution = new SKGIFContribution();
            contribution.setBy(agentReference(Objects.nonNull(boardMember.getPerson()) ?
                    boardMember.getPerson().getDatabaseId() : null,
                boardMember.getDisplayName(), "person"));

            venue.getContributions().add(contribution);
        });

        return List.of(venue);
    }

    private static String getEntityType(ExportPublicationType type) {
        return switch (type) {
            case PROCEEDINGS -> "conference";
            case MONOGRAPH -> "book";
            case JOURNAL, BOOK_SERIES -> "journal";
            default -> throw new IllegalArgumentException("No venue type for: " + type.name());
        };
    }

    private static String getSeriesName(ExportDocument document) {
        return switch (document.getType()) {
            case PROCEEDINGS -> Objects.nonNull(document.getEvent()) ?
                extractTitleFromMC(document.getEvent().getName()) : "";
            case MONOGRAPH -> (Objects.nonNull(document.getPublishers()) &&
                !document.getPublishers().isEmpty()) ?
                extractTitleFromMC(document.getPublishers().getFirst().getName()) : "";
            default -> "";
        };
    }
}
