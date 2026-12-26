package rs.teslaris.researchinfrastructure.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructureDocument;

@Repository
public interface ResearchInfrastructureDocumentRepository
    extends JpaRepository<ResearchInfrastructureDocument, Integer> {

    @Query("SELECT d FROM ResearchInfrastructureDocument d " +
        "WHERE d.researchInfrastructure.id = :researchInfrastructureId ORDER BY d.id")
    List<ResearchInfrastructureDocument> findAllByResearchInfrastructureId(
        Integer researchInfrastructureId);

    @Query("SELECT d FROM ResearchInfrastructureDocument d " +
        "WHERE d.document.id = :documentId ORDER BY d.id")
    List<ResearchInfrastructureDocument> findAllByDocumentId(Integer documentId);
}
