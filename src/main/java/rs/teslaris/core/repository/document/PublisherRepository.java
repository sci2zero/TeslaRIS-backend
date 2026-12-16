package rs.teslaris.core.repository.document;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import rs.teslaris.core.model.document.Publisher;

@Repository
public interface PublisherRepository extends JpaRepository<Publisher, Integer> {

    @Query("SELECT COUNT(ip) > 0 FROM IntellectualProperty ip JOIN ip.publisher p WHERE p.id = :publisherId")
    boolean hasPublishedIntellectualProperty(Integer publisherId);

    @Query("SELECT COUNT(pr) > 0 FROM Proceedings pr JOIN pr.publisher p WHERE p.id = :publisherId")
    boolean hasPublishedProceedings(Integer publisherId);

    @Query("SELECT COUNT(s) > 0 FROM IntangibleProduct s JOIN s.publisher p WHERE p.id = :publisherId")
    boolean hasPublishedIntangibleProduct(Integer publisherId);

    @Query("SELECT COUNT(t) > 0 FROM Thesis t JOIN t.publisher p WHERE p.id = :publisherId")
    boolean hasPublishedThesis(Integer publisherId);

    @Modifying
    @Query("UPDATE IntellectualProperty ip SET ip.publisher = null, " +
        "ip.lastModification = CURRENT_TIMESTAMP " +
        "WHERE ip.publisher.id = :publisherId")
    void unbindIntellectualProperty(Integer publisherId);

    @Modifying
    @Query("UPDATE Proceedings p SET p.publisher = null, " +
        "p.lastModification = CURRENT_TIMESTAMP " +
        "WHERE p.publisher.id = :publisherId")
    void unbindProceedings(Integer publisherId);

    @Modifying
    @Query("UPDATE IntangibleProduct s SET s.publisher = null, " +
        "s.lastModification = CURRENT_TIMESTAMP " +
        "WHERE s.publisher.id = :publisherId")
    void unbindIntangibleProduct(Integer publisherId);

    @Modifying
    @Query("UPDATE Thesis t SET t.publisher = null, " +
        "t.lastModification = CURRENT_TIMESTAMP " +
        "WHERE t.publisher.id = :publisherId")
    void unbindThesis(Integer publisherId);

    @Query(value = "SELECT * FROM publishers p WHERE p.id = :publisherId", nativeQuery = true)
    Optional<Publisher> findRaw(Integer publisherId);
}
