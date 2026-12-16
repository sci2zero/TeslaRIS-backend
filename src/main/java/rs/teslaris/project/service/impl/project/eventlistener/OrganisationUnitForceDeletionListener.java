package rs.teslaris.project.service.impl.project.eventlistener;

import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import rs.teslaris.core.applicationevent.FundingReindexRequestEvent;
import rs.teslaris.core.applicationevent.OrganisationUnitForceDeletionEvent;
import rs.teslaris.core.model.commontypes.MultiLingualContent;
import rs.teslaris.core.model.institution.OrganisationUnit;
import rs.teslaris.project.indexmodel.funding.FundingCallIndex;
import rs.teslaris.project.indexmodel.funding.FundingProgramIndex;
import rs.teslaris.project.indexrepository.funding.FundingCallIndexRepository;
import rs.teslaris.project.indexrepository.funding.FundingProgramIndexRepository;
import rs.teslaris.project.repository.funding.FundingCallRepository;
import rs.teslaris.project.repository.funding.FundingProgramRepository;
import rs.teslaris.project.repository.funding.FundingRepository;
import rs.teslaris.project.repository.project.OrganisationUnitProjectContributionRepository;
import rs.teslaris.project.repository.project.ProjectRepository;
import rs.teslaris.project.service.interfaces.funding.FundingCallService;
import rs.teslaris.project.service.interfaces.funding.FundingProgramService;

@Component
@RequiredArgsConstructor
public class OrganisationUnitForceDeletionListener {

    private final ProjectRepository projectRepository;

    private final OrganisationUnitProjectContributionRepository contributionRepository;

    private final FundingRepository fundingRepository;

    private final FundingCallRepository fundingCallRepository;

    private final FundingProgramRepository fundingProgramRepository;

    private final FundingCallIndexRepository fundingCallIndexRepository;

    private final FundingProgramIndexRepository fundingProgramIndexRepository;

    private final FundingCallService fundingCallService;

    private final FundingProgramService fundingProgramService;

    private final ApplicationEventPublisher applicationEventPublisher;


    private static Set<MultiLingualContent> copyName(OrganisationUnit organisationUnit) {
        return organisationUnit.getName().stream()
            .map(MultiLingualContent::new)
            .collect(Collectors.toSet());
    }

    @EventListener
    @Transactional
    public void handleOrganisationUnitForceDeletion(OrganisationUnitForceDeletionEvent event) {
        var organisationUnitId = event.organisationUnitId();

        projectRepository.markContributionsOfOrganisationUnitChanged(organisationUnitId);
        contributionRepository.findByOrganisationUnitId(organisationUnitId)
            .forEach(contribution -> {
                contribution.getDisplayOrganisationUnit()
                    .addAll(copyName(contribution.getOrganisationUnit()));
                contribution.setOrganisationUnit(null);
            });

        fundingRepository.findByFunderId(organisationUnitId).forEach(funding -> {
            funding.getDisplayFunder().addAll(copyName(funding.getFunder()));
            funding.setFunder(null);
            applicationEventPublisher.publishEvent(
                FundingReindexRequestEvent.forFunding(funding.getId()));
        });

        fundingProgramRepository.findByFunderId(organisationUnitId).forEach(program -> {
            program.setFunder(null);
            fundingProgramService.indexFundingProgram(program,
                fundingProgramIndexRepository.findFundingProgramIndexByDatabaseId(program.getId())
                    .orElseGet(FundingProgramIndex::new));
        });

        fundingCallRepository.findByFunderId(organisationUnitId).forEach(call -> {
            call.setFunder(null);
            fundingCallService.indexFundingCall(call,
                fundingCallIndexRepository.findFundingCallIndexByDatabaseId(call.getId())
                    .orElseGet(FundingCallIndex::new));
        });
    }
}
