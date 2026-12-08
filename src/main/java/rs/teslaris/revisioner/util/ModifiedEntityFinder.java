package rs.teslaris.revisioner.util;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.time.Instant;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import rs.teslaris.core.indexmodel.DocumentPublicationType;
import rs.teslaris.core.indexmodel.EntityType;

@Component
public class ModifiedEntityFinder {

    private static final Map<String, String> ENTITY_NAMES = Map.ofEntries(
        Map.entry(EntityType.PERSON.name(), "Person"),
        Map.entry(EntityType.ORGANISATION_UNIT.name(), "OrganisationUnit"),
        Map.entry(EntityType.PROJECT.name(), "Project"),
        Map.entry(EntityType.FUNDING.name(), "Funding"),
        Map.entry(EntityType.JOURNAL.name(), "Journal"),
        Map.entry(EntityType.BOOK_SERIES.name(), "BookSeries"),
        Map.entry(EntityType.PUBLISHER.name(), "Publisher"),
        Map.entry(EntityType.CONFERENCE.name(), "Conference"),
        Map.entry(EntityType.EXHIBITION.name(), "Exhibition"),
        Map.entry(EntityType.COURSE.name(), "Course"),
        Map.entry(EntityType.OTHER_EVENT.name(), "OtherEvent"),
        Map.entry(DocumentPublicationType.JOURNAL_PUBLICATION.name(), "JournalPublication"),
        Map.entry(DocumentPublicationType.PROCEEDINGS.name(), "Proceedings"),
        Map.entry(DocumentPublicationType.PROCEEDINGS_PUBLICATION.name(),
            "ProceedingsPublication"),
        Map.entry(DocumentPublicationType.MONOGRAPH.name(), "Monograph"),
        Map.entry(DocumentPublicationType.MONOGRAPH_PUBLICATION.name(), "MonographPublication"),
        Map.entry(DocumentPublicationType.THESIS.name(), "Thesis"),
        Map.entry(DocumentPublicationType.PERFORMANCE_RELATED_OUTPUT.name(),
            "PerformanceRelatedOutput"),
        Map.entry(DocumentPublicationType.INTANGIBLE_PRODUCT.name(), "IntangibleProduct"),
        Map.entry(DocumentPublicationType.MATERIAL_PRODUCT.name(), "MaterialProduct"),
        Map.entry(DocumentPublicationType.INTELLECTUAL_PROPERTY.name(), "IntellectualProperty"),
        Map.entry(DocumentPublicationType.GENETIC_MATERIAL.name(), "GeneticMaterial")
    );

    @PersistenceContext
    private EntityManager entityManager;


    @Transactional(readOnly = true)
    public Map<String, List<Integer>> findUpdatedBetween(Instant from, Instant to) {
        var fromDate = Date.from(from);
        var toDate = Date.from(to);
        var result = new LinkedHashMap<String, List<Integer>>();

        ENTITY_NAMES.forEach((entityType, entityName) -> {
            var ids = entityManager.createQuery(
                    "SELECT e.id FROM " + entityName + " e " +
                        "WHERE e.lastModification >= :from AND e.lastModification <= :to " +
                        "AND e.createDate < :from AND e.deleted = false ORDER BY e.id",
                    Integer.class)
                .setParameter("from", fromDate)
                .setParameter("to", toDate)
                .getResultList();

            if (!ids.isEmpty()) {
                result.put(entityType, ids);
            }
        });

        return result;
    }
}
