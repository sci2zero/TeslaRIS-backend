package rs.teslaris.researchinfrastructure.service.impl.eventlistener;

import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import rs.teslaris.core.applicationevent.ResearchInfrastructureDeletedEvent;
import rs.teslaris.researchinfrastructure.repository.ResearchInfrastructureSkillRepository;

@Component
@RequiredArgsConstructor
public class ResearchInfrastructureSkillListener {

    private final ResearchInfrastructureSkillRepository researchInfrastructureSkillRepository;


    @EventListener
    public void handleResearchInfrastructureDeletion(ResearchInfrastructureDeletedEvent event) {
        var skills = researchInfrastructureSkillRepository.findAllByResearchInfrastructureId(
            event.researchInfrastructureId());

        skills.forEach(skill -> {
            if (Objects.nonNull(skill.getResearchInfrastructureType())) {
                skill.setResearchInfrastructure(null);
            } else {
                skill.setDeleted(true);
            }
        });

        researchInfrastructureSkillRepository.saveAll(skills);
    }
}
