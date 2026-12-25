package rs.teslaris.researchinfrastructure.controller;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import rs.teslaris.core.annotation.Traceable;
import rs.teslaris.researchinfrastructure.dto.PersonResearchInfrastructureContributionDTO;
import rs.teslaris.researchinfrastructure.service.interfaces.PersonResearchInfrastructureContributionService;

@RestController
@RequestMapping("/api/person/{personId}/research-infrastructure-contribution")
@RequiredArgsConstructor
@Traceable
public class PersonResearchInfrastructureController {

    private final PersonResearchInfrastructureContributionService
        personResearchInfrastructureContributionService;


    @GetMapping
    public List<PersonResearchInfrastructureContributionDTO> readContributions(
        @PathVariable Integer personId) {
        return personResearchInfrastructureContributionService.readContributionsForPerson(
            personId);
    }
}
