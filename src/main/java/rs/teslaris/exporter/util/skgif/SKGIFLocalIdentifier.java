package rs.teslaris.exporter.util.skgif;

import java.util.List;
import rs.teslaris.core.util.persistence.IdentifierUtil;
import rs.teslaris.exporter.model.common.ExportPublicationType;

/**
 * Local identifiers of the SKG-IF endpoints. The entity type is a part of the identifier, so that
 * a product, a person and a grant that share a database ID stay separate entities when the output
 * of several endpoints is merged into one RDF graph. Only SKG-IF uses this form, because OAI-PMH,
 * CERIF and the push targets publish the untyped identifiers.
 */
public class SKGIFLocalIdentifier {

    public static final String PRODUCT = "product";

    public static final String PERSON = "person";

    public static final String ORGANISATION = "organisation";

    public static final String VENUE = "venue";

    public static final String GRANT = "grant";

    public static final String TOPIC = "topic";

    /**
     * The document types that are venues. Their database IDs come from separate tables, so the
     * type is a part of a venue identifier as well. Without it a journal and a proceedings with
     * the same ID are one entity.
     */
    public static final List<ExportPublicationType> VENUE_TYPES =
        List.of(ExportPublicationType.JOURNAL, ExportPublicationType.PROCEEDINGS,
            ExportPublicationType.MONOGRAPH, ExportPublicationType.BOOK_SERIES);

    public static String of(String entityType, Integer databaseId) {
        return IdentifierUtil.identifierPrefix + entityType + "-" + databaseId;
    }

    public static Integer parse(String localIdentifier, String entityType) {
        var value = IdentifierUtil.removeCommonPrefix(localIdentifier).trim();
        var typePrefix = entityType + "-";

        if (!value.startsWith(typePrefix)) {
            throw new IllegalArgumentException(
                "Invalid " + entityType + " identifier: " + localIdentifier);
        }

        try {
            return Integer.parseInt(value.substring(typePrefix.length()));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException(
                "Invalid " + entityType + " identifier: " + localIdentifier);
        }
    }

    public static String ofVenue(ExportPublicationType venueType, Integer databaseId) {
        return IdentifierUtil.identifierPrefix + VENUE + "-" +
            venueType.name().toLowerCase() + "-" + databaseId;
    }

    public static VenueReference parseVenue(String localIdentifier) {
        var value = IdentifierUtil.removeCommonPrefix(localIdentifier).trim();
        var typePrefix = VENUE + "-";

        if (!value.startsWith(typePrefix)) {
            throw invalidVenue(localIdentifier);
        }

        var kindAndId = value.substring(typePrefix.length());
        var separator = kindAndId.lastIndexOf('-');

        if (separator < 1) {
            throw invalidVenue(localIdentifier);
        }

        ExportPublicationType venueType;
        try {
            venueType = ExportPublicationType.valueOf(
                kindAndId.substring(0, separator).toUpperCase());
        } catch (IllegalArgumentException e) {
            throw invalidVenue(localIdentifier);
        }

        if (!VENUE_TYPES.contains(venueType)) {
            throw invalidVenue(localIdentifier);
        }

        try {
            return new VenueReference(venueType,
                Integer.parseInt(kindAndId.substring(separator + 1)));
        } catch (NumberFormatException e) {
            throw invalidVenue(localIdentifier);
        }
    }

    private static IllegalArgumentException invalidVenue(String localIdentifier) {
        return new IllegalArgumentException("Invalid venue identifier: " + localIdentifier);
    }

    public static String venueExample() {
        return IdentifierUtil.identifierPrefix + VENUE + "-journal-123456";
    }

    public static String example(String entityType) {
        return IdentifierUtil.identifierPrefix + entityType + "-123456";
    }

    public record VenueReference(ExportPublicationType venueType, Integer databaseId) {
    }
}
