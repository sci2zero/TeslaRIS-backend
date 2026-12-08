package rs.teslaris.researchinfrastructure.repository;

import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructureKind;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructureType;

@Repository
public interface ResearchInfrastructureTypeRepository
    extends JpaRepository<ResearchInfrastructureType, Integer> {

    @Query(value =
        "SELECT DISTINCT t FROM ResearchInfrastructureType t JOIN t.name n WHERE " +
            "(:kind IS NULL OR t.kind = :kind) AND n.language.languageTag = :languageTag AND " +
            "(LOWER(n.content) LIKE LOWER(CONCAT('%', :searchExpression, '%')) OR " +
            "t.processedName LIKE CONCAT('%', :searchExpression, '%') OR " +
            "LOWER(t.code) LIKE LOWER(CONCAT('%', :searchExpression, '%')))",
        countQuery =
            "SELECT COUNT(DISTINCT t) FROM ResearchInfrastructureType t JOIN t.name n WHERE " +
                "(:kind IS NULL OR t.kind = :kind) AND n.language.languageTag = :languageTag AND " +
                "(LOWER(n.content) LIKE LOWER(CONCAT('%', :searchExpression, '%')) OR " +
                "t.processedName LIKE CONCAT('%', :searchExpression, '%') OR " +
                "LOWER(t.code) LIKE LOWER(CONCAT('%', :searchExpression, '%')))")
    Page<ResearchInfrastructureType> searchTypes(String searchExpression, String languageTag,
                                                 ResearchInfrastructureKind kind,
                                                 Pageable pageable);

    @Query("SELECT t FROM ResearchInfrastructureType t " +
        "WHERE t.superResearchInfrastructureType.id = :parentId")
    List<ResearchInfrastructureType> getChildTypes(Integer parentId);

    @Query("SELECT t FROM ResearchInfrastructureType t " +
        "WHERE t.superResearchInfrastructureType IS NULL AND (:kind IS NULL OR t.kind = :kind)")
    List<ResearchInfrastructureType> getTopLevelTypes(ResearchInfrastructureKind kind);

    @Query("SELECT COUNT(t) > 0 FROM ResearchInfrastructureType t " +
        "WHERE t.superResearchInfrastructureType.id = :typeId")
    boolean hasChildTypes(Integer typeId);

    @Query("SELECT COUNT(t) > 0 FROM ResearchInfrastructureType t " +
        "WHERE t.superResearchInfrastructureType.id = :typeId AND t.kind <> :kind")
    boolean hasChildTypesOfOtherKind(Integer typeId, ResearchInfrastructureKind kind);

    @Query("SELECT COUNT(t) > 0 FROM ResearchInfrastructureType t " +
        "WHERE LOWER(COALESCE(t.schemeName, '')) = LOWER(COALESCE(:schemeName, '')) " +
        "AND LOWER(t.code) = LOWER(:code) AND (:typeId IS NULL OR t.id <> :typeId)")
    boolean existsBySchemeNameAndCodeExcludingType(String schemeName, String code,
                                                   Integer typeId);
}
