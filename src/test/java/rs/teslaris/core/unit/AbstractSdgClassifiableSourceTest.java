package rs.teslaris.core.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import rs.teslaris.core.model.commontypes.SDGoal;
import rs.teslaris.core.model.commontypes.SdgClassificationTarget;
import rs.teslaris.core.model.commontypes.SdgGoalScore;
import rs.teslaris.core.model.person.Person;
import rs.teslaris.core.sdg.AbstractSdgClassifiableSource;
import rs.teslaris.core.sdg.SdgClassificationText;

public class AbstractSdgClassifiableSourceTest {

    private final Map<Integer, Person> people = new HashMap<>();

    private final Map<Integer, SdgClassificationText> currentTexts = new HashMap<>();

    private final List<Person> persisted = new ArrayList<>();

    private final List<Person> reindexed = new ArrayList<>();

    private TestSource source;


    @BeforeEach
    public void setUp() {
        source = new TestSource();
    }

    private Person person(Integer id, Set<SdgGoalScore> sdgs, String title) {
        var person = new Person();
        person.setId(id);
        person.setSdgs(sdgs);
        people.put(id, person);
        currentTexts.put(id, new SdgClassificationText(title, null, null));
        return person;
    }

    @Test
    public void shouldWriteGoalsWhenTextIsUnchanged() {
        var person = person(1, null, "Rivers");

        var result = source.saveGoals(Map.of(1, new SdgClassificationText("Rivers", null, null)),
            Map.of(1, Set.of(new SdgGoalScore(SDGoal.CLEAN_WATER_AND_SANITATION, 0.9))));

        assertEquals(1, result.written());
        assertEquals(Set.of(new SdgGoalScore(SDGoal.CLEAN_WATER_AND_SANITATION, 0.9)),
            person.getSdgs());
        assertEquals(List.of(person), persisted);
        assertEquals(List.of(person), reindexed);
    }

    @Test
    public void shouldStoreEmptyGoalsForMissingEntityBelowThreshold() {
        var person = person(1, null, "Compilers");

        var result = source.saveGoals(
            Map.of(1, new SdgClassificationText("Compilers", null, null)), Map.of(1, Set.of()));

        assertEquals(1, result.written());
        assertTrue(person.getSdgs().isEmpty());
    }

    @Test
    public void shouldDiscardResultForTextThatChangedMeanwhile() {
        var person = person(1, null, "New title");

        var result = source.saveGoals(
            Map.of(1, new SdgClassificationText("Old title", null, null)),
            Map.of(1, Set.of(new SdgGoalScore(SDGoal.CLIMATE_ACTION, 0.9))));

        assertEquals(1, result.stale());
        assertNull(person.getSdgs());
        assertTrue(persisted.isEmpty());
    }

    @Test
    public void shouldNotWriteUnchangedGoals() {
        person(1, new HashSet<>(Set.of(new SdgGoalScore(SDGoal.CLIMATE_ACTION, 0.9))), "Title");

        var result = source.saveGoals(Map.of(1, new SdgClassificationText("Title", null, null)),
            Map.of(1, Set.of(new SdgGoalScore(SDGoal.CLIMATE_ACTION, 0.9))));

        assertEquals(1, result.unchanged());
        assertTrue(persisted.isEmpty());
        assertTrue(reindexed.isEmpty());
    }

    @Test
    public void shouldKeepManualGoalsWhenSaving() {
        var person = person(1, new HashSet<>(Set.of(new SdgGoalScore(SDGoal.NO_POVERTY, null),
            new SdgGoalScore(SDGoal.CLIMATE_ACTION, 0.5))), "Title");

        source.saveGoals(Map.of(1, new SdgClassificationText("Title", null, null)),
            Map.of(1, Set.of(new SdgGoalScore(SDGoal.LIFE_ON_LAND, 0.8))));

        assertEquals(Set.of(new SdgGoalScore(SDGoal.NO_POVERTY, null),
            new SdgGoalScore(SDGoal.LIFE_ON_LAND, 0.8)), person.getSdgs());
    }

    @Test
    public void shouldMarkEntitiesMissing() {
        var person =
            person(1, new HashSet<>(Set.of(new SdgGoalScore(SDGoal.NO_POVERTY, 0.6))), "T");
        person(2, null, "T");

        source.markMissing(List.of(1, 2));

        assertNull(person.getSdgs());
        assertEquals(List.of(person), persisted);
    }

    @Test
    public void shouldBuildOnlyUsableTexts() {
        person(1, null, "Rivers");
        person(2, null, "Unusable");
        currentTexts.put(2, null);

        var texts = source.buildTexts(List.of(1, 2));

        assertEquals(Map.of(1, new SdgClassificationText("Rivers", null, null)), texts);
    }

    private class TestSource extends AbstractSdgClassifiableSource<Person> {

        @Override
        public SdgClassificationTarget target() {
            return SdgClassificationTarget.PERSON;
        }

        @Override
        public List<Integer> findIdsWithoutGoals(Integer afterId, int limit) {
            return List.of();
        }

        @Override
        public List<Integer> findAllIds(Integer afterId, int limit) {
            return List.of();
        }

        @Override
        public List<Integer> findIdsWithoutGoalsAmong(Collection<Integer> ids) {
            return List.of();
        }

        @Override
        protected List<Person> findAllByIds(Collection<Integer> ids) {
            return ids.stream().map(people::get).filter(Objects::nonNull).toList();
        }

        @Override
        protected SdgClassificationText buildText(Person entity) {
            return currentTexts.get(entity.getId());
        }

        @Override
        protected void persist(Person entity) {
            persisted.add(entity);
        }

        @Override
        protected void reindex(Collection<Person> entities) {
            reindexed.addAll(entities);
        }
    }
}
