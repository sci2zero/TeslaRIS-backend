package rs.teslaris.core.repository.person;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import rs.teslaris.core.model.person.Employment;

@Repository
public interface EmploymentRepository extends JpaRepository<Employment, Integer> {

    @Query("SELECT e FROM Employment e WHERE e.personInvolved.id = :personId ORDER BY e.id")
    List<Employment> findByPersonInvolvedId(Integer personId);

    @Query("SELECT e FROM Employment e WHERE " +
        "e.personInvolved.id = :personId AND " +
        "e.organisationUnit IS NULL " +
        "ORDER BY e.id")
    List<Employment> findExternalByPersonInvolvedId(Integer personId);

    @Query("SELECT e FROM Employment e JOIN FETCH e.personInvolved pe " +
        "WHERE e.organisationUnit.id = :institutionId " +
        "ORDER BY e.id")
    List<Employment> findByEmploymentInstitutionId(Integer institutionId);

    @Query("SELECT e FROM Employment e JOIN FETCH e.personInvolved pe " +
        "WHERE e.dateTo.year = :year AND (" +
        "(e.dateTo.month IS NULL AND :lastDayOfYear = true) OR " +
        "(e.dateTo.month = :month AND (e.dateTo.day = :day OR " +
        "(e.dateTo.day IS NULL AND :lastDayOfMonth = true)))) " +
        "ORDER BY e.id")
    List<Employment> findEmploymentsEndingOn(Integer year, Integer month, Integer day,
                                             boolean lastDayOfMonth, boolean lastDayOfYear);

    default List<Employment> findEmploymentsExpiringToday() {
        var today = LocalDate.now();
        return findEmploymentsEndingOn(today.getYear(), today.getMonthValue(),
            today.getDayOfMonth(), today.equals(YearMonth.from(today).atEndOfMonth()),
            today.getDayOfYear() == today.lengthOfYear());
    }
}
