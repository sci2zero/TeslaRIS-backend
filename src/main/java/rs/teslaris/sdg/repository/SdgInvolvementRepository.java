package rs.teslaris.sdg.repository;

import java.util.Collection;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import rs.teslaris.core.model.person.Involvement;

@Repository
public interface SdgInvolvementRepository
    extends JpaRepository<Involvement, Integer> {

    String CLASSIFIABLE =
        "EXISTS (SELECT t.id FROM i.description t " +
            "WHERE LENGTH(TRIM(t.content)) > 0)";

    @Query("SELECT i.id FROM Involvement i " +
        "WHERE i.id > :afterId AND i.sdgs IS NULL AND " + CLASSIFIABLE +
        " ORDER BY i.id")
    List<Integer> findIdsWithoutSdgs(Integer afterId, Pageable pageable);

    @Query("SELECT i.id FROM Involvement i " +
        "WHERE i.id IN :ids AND i.sdgs IS NULL AND " + CLASSIFIABLE +
        " ORDER BY i.id")
    List<Integer> findIdsWithoutSdgsIn(Collection<Integer> ids);

    @Query("SELECT i.id FROM Involvement i " +
        "WHERE i.id > :afterId AND " + CLASSIFIABLE +
        " ORDER BY i.id")
    List<Integer> findClassifiableIds(Integer afterId, Pageable pageable);
}
