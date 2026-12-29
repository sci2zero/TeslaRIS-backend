package rs.teslaris.assessment.repository.indicator;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import rs.teslaris.assessment.model.indicator.EntityIndicatorSource;
import rs.teslaris.assessment.model.indicator.EventIndicator;
import rs.teslaris.core.model.commontypes.AccessLevel;
import rs.teslaris.core.model.commontypes.FlexibleDate;

@Repository
public interface EventIndicatorRepository extends JpaRepository<EventIndicator, Integer> {

    @Query("SELECT ei FROM EventIndicator ei " +
        "WHERE ei.event.id = :eventId AND ei.indicator.accessLevel <= :accessLevel")
    List<EventIndicator> findIndicatorsForEventAndIndicatorAccessLevel(Integer eventId,
                                                                       AccessLevel accessLevel);

    @Query("SELECT ei FROM EventIndicator ei WHERE ei.event.id = :eventId")
    Page<EventIndicator> findIndicatorsForEvent(Integer eventId, Pageable pageable);

    @Transactional
    @Query("SELECT ei FROM EventIndicator ei WHERE " +
        "ei.event.id = :eventId AND " +
        "ei.indicator.code = :code")
    Optional<EventIndicator> findIndicatorsForCodeAndEventId(String code, Integer eventId);

    @Query("SELECT ei " +
        "FROM EventIndicator ei " +
        "WHERE ei.event.id = :eventId " +
        "AND ei.indicator.code = :indicatorCode " +
        "AND ei.source = :source " +
        "AND (ei.dateFrom.year = :year OR (ei.dateFrom.year IS NULL AND :year IS NULL)) " +
        "AND (ei.dateFrom.month = :month OR (ei.dateFrom.month IS NULL AND :month IS NULL)) " +
        "AND (ei.dateFrom.day = :day OR (ei.dateFrom.day IS NULL AND :day IS NULL))")
    Optional<EventIndicator> existsByEventIdAndSourceAndDate(Integer eventId,
                                                             EntityIndicatorSource source,
                                                             Integer year, Integer month,
                                                             Integer day, String indicatorCode);

    default Optional<EventIndicator> existsByEventIdAndSourceAndDate(Integer eventId,
                                                                     EntityIndicatorSource source,
                                                                     FlexibleDate date,
                                                                     String indicatorCode) {
        if (Objects.isNull(date)) {
            return existsByEventIdAndSourceAndDate(eventId, source, null, null, null,
                indicatorCode);
        }

        return existsByEventIdAndSourceAndDate(eventId, source, date.getYear(), date.getMonth(),
            date.getDay(), indicatorCode);
    }
}
