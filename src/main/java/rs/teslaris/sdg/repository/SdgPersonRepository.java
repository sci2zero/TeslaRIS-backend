package rs.teslaris.sdg.repository;

import java.util.Collection;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import rs.teslaris.core.model.person.Person;

@Repository
public interface SdgPersonRepository
    extends JpaRepository<Person, Integer> {

    String CLASSIFIABLE =
        "(EXISTS (SELECT b.id FROM p.biography b WHERE LENGTH(TRIM(b.content)) > 0) " +
            "OR EXISTS (SELECT k.id FROM p.keyword k WHERE LENGTH(TRIM(k.content)) > 0) " +
            "OR EXISTS (SELECT n.id FROM p.expertisesAndSkills e JOIN e.name n " +
            "WHERE TYPE(e) <> LanguageKnowledge AND LENGTH(TRIM(n.content)) > 0))";

    @Query("SELECT p.id FROM Person p " +
        "WHERE p.id > :afterId AND p.sdgs IS NULL AND " + CLASSIFIABLE +
        " ORDER BY p.id")
    List<Integer> findIdsWithoutSdgs(Integer afterId, Pageable pageable);

    @Query("SELECT p.id FROM Person p " +
        "WHERE p.id IN :ids AND p.sdgs IS NULL AND " + CLASSIFIABLE +
        " ORDER BY p.id")
    List<Integer> findIdsWithoutSdgsIn(Collection<Integer> ids);

    @Query("SELECT p.id FROM Person p " +
        "WHERE p.id > :afterId AND " + CLASSIFIABLE +
        " ORDER BY p.id")
    List<Integer> findClassifiableIds(Integer afterId, Pageable pageable);
}
