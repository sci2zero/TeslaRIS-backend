package rs.teslaris.core.repository.identifier;

import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import rs.teslaris.core.model.identifier.EntityIdentifier;

@Repository
public interface EntityIdentifierRepository extends JpaRepository<EntityIdentifier, Integer> {

    @Query("""
            SELECT COUNT(ei) > 0
            FROM EntityIdentifier ei
            WHERE ei.value = :value
              AND TYPE(ei) = :clazz AND (:id IS NULL OR ei.id <> :id)
        """)
    boolean existsByValueForType(String value, Class<? extends EntityIdentifier> clazz, Integer id);

    @Query("""
            SELECT ei
            FROM EntityIdentifier ei
            WHERE TYPE(ei) = :clazz AND ei.value IN :values
        """)
    List<EntityIdentifier> findByTypeAndValues(Class<? extends EntityIdentifier> clazz,
                                               Collection<String> values);
}
