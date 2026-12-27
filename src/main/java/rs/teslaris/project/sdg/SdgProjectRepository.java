package rs.teslaris.project.sdg;

import java.util.Collection;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import rs.teslaris.project.model.project.Project;

@Repository
public interface SdgProjectRepository
    extends JpaRepository<Project, Integer> {

    String CLASSIFIABLE =
        "EXISTS (SELECT t.id FROM p.name t WHERE LENGTH(TRIM(t.content)) > 0)";

    @Query("SELECT p.id FROM Project p " +
        "WHERE p.id > :afterId AND p.sdgs IS NULL AND " + CLASSIFIABLE +
        " ORDER BY p.id")
    List<Integer> findIdsWithoutSdgs(Integer afterId, Pageable pageable);

    @Query("SELECT p.id FROM Project p " +
        "WHERE p.id IN :ids AND p.sdgs IS NULL AND " + CLASSIFIABLE +
        " ORDER BY p.id")
    List<Integer> findIdsWithoutSdgsIn(Collection<Integer> ids);

    @Query("SELECT p.id FROM Project p " +
        "WHERE p.id > :afterId AND " + CLASSIFIABLE +
        " ORDER BY p.id")
    List<Integer> findClassifiableIds(Integer afterId, Pageable pageable);
}
