package rs.teslaris.migrator.pipeline;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import rs.teslaris.migrator.util.MigrationEntityType;

@Component
public class MigrationTouchCollector {

    private static final String SET_NOW = " e SET e.lastModification = :now WHERE e.id IN ";

    private static final Map<MigrationEntityType, String> TOUCH_STATEMENTS = Map.ofEntries(
        direct(MigrationEntityType.ORGANISATION_UNIT, "OrganisationUnit"),
        direct(MigrationEntityType.PERSON, "Person"),
        owned(MigrationEntityType.PERSON_EMPLOYMENT, "Person",
            "SELECT i.personInvolved.id FROM Involvement i WHERE i.id IN :ids"),
        owned(MigrationEntityType.PERSON_EDUCATION, "Person",
            "SELECT i.personInvolved.id FROM Involvement i WHERE i.id IN :ids"),
        owned(MigrationEntityType.PERSON_PRIZE, "Person",
            "SELECT p.person.id FROM Prize p WHERE p.id IN :ids"),
        direct(MigrationEntityType.THESIS_SUPERVISION, "Thesis"),
        direct(MigrationEntityType.THESIS_EXAMINATION, "Thesis"),
        direct(MigrationEntityType.PROJECT, "Project"),
        direct(MigrationEntityType.PROJECT_FUNDING, "Funding"),
        direct(MigrationEntityType.CV_FUNDING, "Funding"),
        owned(MigrationEntityType.PROJECT_DOCUMENT, "Project",
            "SELECT d.project.id FROM ProjectDocument d WHERE d.id IN :ids"),
        direct(MigrationEntityType.JOURNAL_PUBLICATION, "JournalPublication"),
        direct(MigrationEntityType.PROCEEDINGS_PUBLICATION, "ProceedingsPublication"),
        direct(MigrationEntityType.CONFERENCE_ABSTRACT, "ProceedingsPublication"),
        direct(MigrationEntityType.CONFERENCE_POSTER, "PerformanceRelatedOutput"),
        direct(MigrationEntityType.CONFERENCE_PRESENTATION, "PerformanceRelatedOutput"),
        direct(MigrationEntityType.PERFORMANCE_RELATED_OUTPUT, "PerformanceRelatedOutput"),
        direct(MigrationEntityType.THESIS, "Thesis"),
        direct(MigrationEntityType.MONOGRAPH, "Monograph"),
        direct(MigrationEntityType.MONOGRAPH_PUBLICATION, "MonographPublication"),
        direct(MigrationEntityType.CONFERENCE, "Conference"),
        direct(MigrationEntityType.PROCEEDINGS, "Proceedings"),
        direct(MigrationEntityType.PUBLISHER, "Publisher")
    );

    private final TransactionTemplate transactionTemplate;

    @PersistenceContext
    private EntityManager entityManager;

    private Map<MigrationEntityType, Set<Integer>> pending = new HashMap<>();


    public MigrationTouchCollector(PlatformTransactionManager transactionManager) {
        this.transactionTemplate = new TransactionTemplate(transactionManager);
    }

    private static Map.Entry<MigrationEntityType, String> direct(MigrationEntityType type,
                                                                 String entityName) {
        return Map.entry(type, "UPDATE " + entityName + SET_NOW + ":ids");
    }

    private static Map.Entry<MigrationEntityType, String> owned(MigrationEntityType type,
                                                                String ownerEntityName,
                                                                String ownerIdQuery) {
        return Map.entry(type, "UPDATE " + ownerEntityName + SET_NOW + "(" + ownerIdQuery + ")");
    }

    public synchronized void touch(MigrationEntityType type, Integer entityId) {
        if (Objects.isNull(type) || Objects.isNull(entityId) ||
            !TOUCH_STATEMENTS.containsKey(type)) {
            return;
        }

        pending.computeIfAbsent(type, key -> new HashSet<>()).add(entityId);
    }

    public void flush() {
        var drained = drain();

        if (drained.isEmpty()) {
            return;
        }

        var now = new Date();

        try {
            transactionTemplate.executeWithoutResult(status ->
                drained.forEach((type, ids) -> entityManager
                    .createQuery(TOUCH_STATEMENTS.get(type))
                    .setParameter("now", now)
                    .setParameter("ids", ids)
                    .executeUpdate()));
        } catch (RuntimeException e) {
            restore(drained);
            throw e;
        }
    }

    private synchronized Map<MigrationEntityType, Set<Integer>> drain() {
        var drained = pending;
        pending = new HashMap<>();
        return drained;
    }

    private synchronized void restore(Map<MigrationEntityType, Set<Integer>> drained) {
        drained.forEach((type, ids) ->
            pending.computeIfAbsent(type, key -> new HashSet<>()).addAll(ids));
    }
}
