package rs.teslaris.core.repository.document;

import java.util.Collection;
import java.util.Date;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import rs.teslaris.core.model.document.Course;

@Repository
public interface CourseRepository extends JpaRepository<Course, Integer> {

    @Query(value = "SELECT * FROM courses c WHERE " +
        "(:allTime = TRUE OR c.last_modification >= :since " +
        "OR c.id IN (:failedIds)) " +
        "ORDER BY c.id", nativeQuery = true)
    Page<Course> findAllModified(Pageable pageable, boolean allTime, Date since,
                                 Collection<Integer> failedIds);
}
