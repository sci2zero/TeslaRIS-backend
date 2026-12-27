package rs.teslaris.sdg.repository;

import java.util.Collection;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import rs.teslaris.core.model.document.Document;

@Repository
public interface SdgDocumentRepository
    extends JpaRepository<Document, Integer> {

    String CLASSIFIABLE =
        "EXISTS (SELECT t.id FROM d.title t WHERE LENGTH(TRIM(t.content)) > 0)";

    @Query("SELECT d.id FROM Document d " +
        "WHERE d.id > :afterId AND d.sdgs IS NULL AND " + CLASSIFIABLE +
        " ORDER BY d.id")
    List<Integer> findIdsWithoutSdgs(Integer afterId, Pageable pageable);

    @Query("SELECT d.id FROM Document d " +
        "WHERE d.id IN :ids AND d.sdgs IS NULL AND " + CLASSIFIABLE +
        " ORDER BY d.id")
    List<Integer> findIdsWithoutSdgsIn(Collection<Integer> ids);

    @Query("SELECT d.id FROM Document d " +
        "WHERE d.id > :afterId AND " + CLASSIFIABLE +
        " ORDER BY d.id")
    List<Integer> findClassifiableIds(Integer afterId, Pageable pageable);
}
