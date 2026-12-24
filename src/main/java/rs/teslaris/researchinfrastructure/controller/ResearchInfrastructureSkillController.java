package rs.teslaris.researchinfrastructure.controller;

import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import rs.teslaris.core.annotation.Idempotent;
import rs.teslaris.core.annotation.PersonEditCheck;
import rs.teslaris.core.annotation.Traceable;
import rs.teslaris.researchinfrastructure.dto.ResearchInfrastructureSkillDTO;
import rs.teslaris.researchinfrastructure.service.interfaces.ResearchInfrastructureSkillService;

@RestController
@RequestMapping("/api/person/{personId}/research-infrastructure-skill")
@RequiredArgsConstructor
@Traceable
public class ResearchInfrastructureSkillController {

    private final ResearchInfrastructureSkillService researchInfrastructureSkillService;


    @GetMapping
    public List<ResearchInfrastructureSkillDTO> readSkills(@PathVariable Integer personId) {
        return researchInfrastructureSkillService.readSkillsForPerson(personId);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('EDIT_PERSON_INFORMATION')")
    @PersonEditCheck
    @Idempotent
    public ResearchInfrastructureSkillDTO addSkill(@PathVariable Integer personId,
                                                   @RequestBody @Valid
                                                   ResearchInfrastructureSkillDTO dto) {
        return researchInfrastructureSkillService.addSkill(personId, dto);
    }

    @PutMapping("/{skillId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('EDIT_PERSON_INFORMATION')")
    @PersonEditCheck
    public void updateSkill(@PathVariable Integer personId, @PathVariable Integer skillId,
                            @RequestBody @Valid ResearchInfrastructureSkillDTO dto) {
        researchInfrastructureSkillService.updateSkill(personId, skillId, dto);
    }

    @DeleteMapping("/{skillId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('EDIT_PERSON_INFORMATION')")
    @PersonEditCheck
    public void deleteSkill(@PathVariable Integer personId, @PathVariable Integer skillId) {
        researchInfrastructureSkillService.deleteSkill(personId, skillId);
    }
}
