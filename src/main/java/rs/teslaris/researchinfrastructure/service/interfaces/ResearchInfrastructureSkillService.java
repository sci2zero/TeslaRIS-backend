package rs.teslaris.researchinfrastructure.service.interfaces;

import java.util.List;
import org.springframework.stereotype.Service;
import rs.teslaris.core.service.interfaces.JPAService;
import rs.teslaris.researchinfrastructure.dto.ResearchInfrastructureSkillDTO;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructureSkill;

@Service
public interface ResearchInfrastructureSkillService
    extends JPAService<ResearchInfrastructureSkill> {

    List<ResearchInfrastructureSkillDTO> readSkillsForPerson(Integer personId);

    ResearchInfrastructureSkillDTO addSkill(Integer personId, ResearchInfrastructureSkillDTO dto);

    void updateSkill(Integer personId, Integer skillId, ResearchInfrastructureSkillDTO dto);

    void deleteSkill(Integer personId, Integer skillId);
}
