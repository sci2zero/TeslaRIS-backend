package rs.teslaris.researchinfrastructure.service.impl;

import jakarta.validation.ValidationException;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rs.teslaris.core.annotation.Traceable;
import rs.teslaris.core.service.impl.JPAServiceImpl;
import rs.teslaris.core.service.interfaces.commontypes.MultilingualContentService;
import rs.teslaris.core.service.interfaces.person.PersonService;
import rs.teslaris.core.util.exceptionhandling.exception.ExpertiseOrSkillAlreadyExistsException;
import rs.teslaris.core.util.exceptionhandling.exception.NotFoundException;
import rs.teslaris.researchinfrastructure.converter.ResearchInfrastructureSkillConverter;
import rs.teslaris.researchinfrastructure.dto.ResearchInfrastructureSkillDTO;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructure;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructureSkill;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructureType;
import rs.teslaris.researchinfrastructure.repository.ResearchInfrastructureSkillRepository;
import rs.teslaris.researchinfrastructure.service.interfaces.ResearchInfrastructureService;
import rs.teslaris.researchinfrastructure.service.interfaces.ResearchInfrastructureSkillService;
import rs.teslaris.researchinfrastructure.service.interfaces.ResearchInfrastructureTypeService;

@Service
@RequiredArgsConstructor
@Transactional
@Traceable
public class ResearchInfrastructureSkillServiceImpl
    extends JPAServiceImpl<ResearchInfrastructureSkill>
    implements ResearchInfrastructureSkillService {

    private final ResearchInfrastructureSkillRepository researchInfrastructureSkillRepository;

    private final ResearchInfrastructureService researchInfrastructureService;

    private final ResearchInfrastructureTypeService researchInfrastructureTypeService;

    private final PersonService personService;

    private final MultilingualContentService multilingualContentService;


    @Override
    protected JpaRepository<ResearchInfrastructureSkill, Integer> getEntityRepository() {
        return researchInfrastructureSkillRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public List<ResearchInfrastructureSkillDTO> readSkillsForPerson(Integer personId) {
        return researchInfrastructureSkillRepository.findAllByPersonIdOrderByIdAsc(personId)
            .stream().map(ResearchInfrastructureSkillConverter::toDTO).toList();
    }

    @Override
    public ResearchInfrastructureSkillDTO addSkill(Integer personId,
                                                   ResearchInfrastructureSkillDTO dto) {
        var skill = new ResearchInfrastructureSkill();
        skill.setPerson(personService.findOne(personId));
        setFields(skill, dto, personId, null);

        return ResearchInfrastructureSkillConverter.toDTO(save(skill));
    }

    @Override
    public void updateSkill(Integer personId, Integer skillId,
                            ResearchInfrastructureSkillDTO dto) {
        var skill = findOwnSkill(personId, skillId);
        setFields(skill, dto, personId, skillId);
        save(skill);
    }

    @Override
    public void deleteSkill(Integer personId, Integer skillId) {
        findOwnSkill(personId, skillId);
        delete(skillId);
    }

    private ResearchInfrastructureSkill findOwnSkill(Integer personId, Integer skillId) {
        var skill = findOne(skillId);
        if (!Objects.equals(skill.getPerson().getId(), personId)) {
            throw new NotFoundException("Research infrastructure skill does not exist.");
        }

        return skill;
    }

    private void setFields(ResearchInfrastructureSkill skill, ResearchInfrastructureSkillDTO dto,
                           Integer personId, Integer skillId) {
        if (Objects.isNull(dto.getResearchInfrastructureId()) &&
            Objects.isNull(dto.getResearchInfrastructureTypeId())) {
            throw new ValidationException("researchInfrastructureSkillTargetRequiredMessage");
        }

        var researchInfrastructure = Objects.nonNull(dto.getResearchInfrastructureId()) ?
            researchInfrastructureService.findOne(dto.getResearchInfrastructureId()) : null;
        var type = Objects.nonNull(dto.getResearchInfrastructureTypeId()) ?
            researchInfrastructureTypeService.findOne(dto.getResearchInfrastructureTypeId()) :
            null;

        if (Objects.nonNull(researchInfrastructure) && Objects.nonNull(type) &&
            !isCompatible(researchInfrastructure, type)) {
            throw new ValidationException("incompatibleResearchInfrastructureSkillTypeMessage");
        }

        if (researchInfrastructureSkillRepository.existsDuplicate(personId, dto.getSkillType(),
            dto.getResearchInfrastructureId(), dto.getResearchInfrastructureTypeId(), skillId)) {
            throw new ExpertiseOrSkillAlreadyExistsException(
                "researchInfrastructureSkillAlreadyExistsMessage");
        }

        skill.setSkillType(dto.getSkillType());
        skill.setSkillLevel(dto.getSkillLevel());
        skill.setResearchInfrastructure(researchInfrastructure);
        skill.setResearchInfrastructureType(type);
        skill.setDescription(
            multilingualContentService.getMultilingualContent(dto.getDescription()));
    }

    private boolean isCompatible(ResearchInfrastructure researchInfrastructure,
                                 ResearchInfrastructureType type) {
        return researchInfrastructure.getTypes().stream()
            .anyMatch(infrastructureType -> isSameOrDescendant(infrastructureType, type));
    }

    private boolean isSameOrDescendant(ResearchInfrastructureType candidate,
                                       ResearchInfrastructureType ancestor) {
        var visited = new HashSet<Integer>();
        var current = candidate;
        while (Objects.nonNull(current) && visited.add(current.getId())) {
            if (Objects.equals(current.getId(), ancestor.getId())) {
                return true;
            }
            current = current.getSuperResearchInfrastructureType();
        }

        return false;
    }
}
