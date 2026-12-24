package rs.teslaris.core.integration;

import static org.junit.jupiter.api.Assertions.assertEquals;

import jakarta.persistence.EntityManager;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.transaction.annotation.Transactional;
import rs.teslaris.core.model.commontypes.ApproveStatus;
import rs.teslaris.core.model.commontypes.FlexibleDate;
import rs.teslaris.core.model.document.Thesis;
import rs.teslaris.core.model.document.ThesisType;
import rs.teslaris.core.model.institution.OrganisationUnit;
import rs.teslaris.core.repository.document.ThesisRepository;

@SpringBootTest
@Transactional
public class ThesisRepositoryTest {

    private static final LocalDate FIRST_QUARTER_START = LocalDate.of(2024, 1, 1);

    private static final LocalDate FIRST_QUARTER_END = LocalDate.of(2024, 3, 31);

    private final Map<String, Integer> thesisIds = new HashMap<>();

    @Autowired
    private ThesisRepository thesisRepository;

    @Autowired
    private EntityManager entityManager;

    private Integer institutionId;


    @BeforeEach
    public void setUp() {
        var institution = new OrganisationUnit();
        institution.setApproveStatus(ApproveStatus.APPROVED);
        entityManager.persist(institution);
        institutionId = institution.getId();

        persistThesis("year before", new FlexibleDate(2023));
        persistThesis("day before", new FlexibleDate(2023, 12, 31));
        persistThesis("month after", new FlexibleDate(2024, 4));
        persistThesis("day after", new FlexibleDate(2024, 4, 1));
        persistThesis("year overlapping", new FlexibleDate(2024));
        persistThesis("month overlapping", new FlexibleDate(2024, 3));
        persistThesis("day inside", new FlexibleDate(2024, 2, 10));
        persistThesis("not defended", null);

        entityManager.flush();
        entityManager.clear();
    }

    @Test
    public void shouldBackUpThesesDefendedInPeriodByOverlap() {
        assertEquals(idsOf("year overlapping", "month overlapping", "day inside"),
            findForBackup(true));
    }

    @Test
    public void shouldBackUpThesesNotDefendedInPeriod() {
        assertEquals(idsOf("year before", "day before", "month after", "day after",
            "not defended"), findForBackup(false));
    }

    private List<Integer> findForBackup(boolean defended) {
        return thesisRepository.findThesesForBackup(FIRST_QUARTER_START, FIRST_QUARTER_END,
                List.of(ThesisType.OTHER), List.of(institutionId), defended, true,
                PageRequest.of(0, 100)).getContent().stream()
            .map(Thesis::getId)
            .sorted()
            .toList();
    }

    private List<Integer> idsOf(String... names) {
        return Arrays.stream(names).map(thesisIds::get).sorted().toList();
    }

    private void persistThesis(String name, FlexibleDate defenceDate) {
        var institution = entityManager.find(OrganisationUnit.class, institutionId);

        var thesis = new Thesis();
        thesis.setApproveStatus(ApproveStatus.APPROVED);
        thesis.setThesisType(ThesisType.OTHER);
        thesis.setOrganisationUnit(institution);
        thesis.setThesisDefenceDate(defenceDate);
        entityManager.persist(thesis);

        thesisIds.put(name, thesis.getId());
    }
}
