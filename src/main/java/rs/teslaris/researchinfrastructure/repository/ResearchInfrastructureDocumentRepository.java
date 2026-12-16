package rs.teslaris.researchinfrastructure.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructureDocument;

@Repository
public interface ResearchInfrastructureDocumentRepository
    extends JpaRepository<ResearchInfrastructureDocument, Integer> {
}
