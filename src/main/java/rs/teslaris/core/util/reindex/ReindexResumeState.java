package rs.teslaris.core.util.reindex;

import java.util.Set;

/**
 * Tells a reindex whether it resumes an interrupted run. A resumed run keeps the existing
 * index and skips the entities that are already in it; a fresh run drops and rebuilds it.
 */
public record ReindexResumeState(
    boolean resume,
    Set<Integer> indexedDatabaseIds
) {

    public static ReindexResumeState fresh() {
        return new ReindexResumeState(false, Set.of());
    }

    public boolean isIndexed(Integer databaseId) {
        return resume && indexedDatabaseIds.contains(databaseId);
    }
}
