package rs.teslaris.researchinfrastructure.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import rs.teslaris.core.applicationevent.ResearchInfrastructureDeletedEvent;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructure;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructureSkill;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructureType;
import rs.teslaris.researchinfrastructure.repository.ResearchInfrastructureSkillRepository;
import rs.teslaris.researchinfrastructure.service.impl.eventlistener.ResearchInfrastructureSkillListener;

@ExtendWith(MockitoExtension.class)
public class ResearchInfrastructureSkillListenerTest {

    @Mock
    private ResearchInfrastructureSkillRepository researchInfrastructureSkillRepository;

    @InjectMocks
    private ResearchInfrastructureSkillListener researchInfrastructureSkillListener;


    @Test
    public void shouldKeepTypedSkillAndDeleteUntypedSkillWhenInfrastructureIsDeleted() {
        // given
        var researchInfrastructure = new ResearchInfrastructure();
        researchInfrastructure.setId(5);
        var type = new ResearchInfrastructureType();
        type.setId(7);

        var typedSkill = new ResearchInfrastructureSkill();
        typedSkill.setResearchInfrastructure(researchInfrastructure);
        typedSkill.setResearchInfrastructureType(type);

        var untypedSkill = new ResearchInfrastructureSkill();
        untypedSkill.setResearchInfrastructure(researchInfrastructure);

        var skills = List.of(typedSkill, untypedSkill);
        when(researchInfrastructureSkillRepository.findAllByResearchInfrastructureId(5))
            .thenReturn(skills);

        // when
        researchInfrastructureSkillListener.handleResearchInfrastructureDeletion(
            new ResearchInfrastructureDeletedEvent(5));

        // then
        assertNull(typedSkill.getResearchInfrastructure());
        assertEquals(7, typedSkill.getResearchInfrastructureType().getId());
        assertFalse(typedSkill.getDeleted());
        assertTrue(untypedSkill.getDeleted());
        verify(researchInfrastructureSkillRepository).saveAll(skills);
    }
}
