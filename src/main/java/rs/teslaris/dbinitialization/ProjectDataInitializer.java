package rs.teslaris.dbinitialization;

import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import rs.teslaris.core.model.commontypes.ApproveStatus;
import rs.teslaris.core.model.commontypes.LanguageTag;
import rs.teslaris.core.model.commontypes.MonetaryAmount;
import rs.teslaris.core.model.commontypes.MultiLingualContent;
import rs.teslaris.core.model.document.AffiliationStatement;
import rs.teslaris.core.model.document.Thesis;
import rs.teslaris.core.model.institution.OrganisationUnit;
import rs.teslaris.core.model.person.Person;
import rs.teslaris.core.model.person.PersonName;
import rs.teslaris.core.model.person.PersonNameType;
import rs.teslaris.core.model.project.OrganisationUnitProjectContributionType;
import rs.teslaris.core.model.project.PersonProjectContributionType;
import rs.teslaris.core.model.project.PersonProjectInvestigationRole;
import rs.teslaris.core.model.project.ProjectCollaborationType;
import rs.teslaris.core.model.project.ProjectResearchType;
import rs.teslaris.core.model.project.ProjectStatus;
import rs.teslaris.core.repository.commontypes.CurrencyRepository;
import rs.teslaris.core.repository.document.ThesisRepository;
import rs.teslaris.project.model.funding.Funding;
import rs.teslaris.project.model.funding.FundingApplication;
import rs.teslaris.project.model.funding.FundingCall;
import rs.teslaris.project.model.funding.FundingPart;
import rs.teslaris.project.model.funding.FundingProgram;
import rs.teslaris.project.model.project.OrganisationUnitProjectContribution;
import rs.teslaris.project.model.project.PersonProjectContribution;
import rs.teslaris.project.model.project.Project;
import rs.teslaris.project.model.project.ProjectDocument;
import rs.teslaris.project.model.project.ProjectDocumentType;
import rs.teslaris.project.repository.funding.FundingApplicationRepository;
import rs.teslaris.project.repository.funding.FundingCallRepository;
import rs.teslaris.project.repository.funding.FundingPartRepository;
import rs.teslaris.project.repository.funding.FundingProgramRepository;
import rs.teslaris.project.repository.funding.FundingRepository;
import rs.teslaris.project.repository.project.ProjectDocumentRepository;
import rs.teslaris.project.repository.project.ProjectRepository;

@Component
@RequiredArgsConstructor
@Transactional
public class ProjectDataInitializer {

    private final CurrencyRepository currencyRepository;

    private final FundingProgramRepository fundingProgramRepository;

    private final FundingCallRepository fundingCallRepository;

    private final FundingRepository fundingRepository;

    private final FundingPartRepository fundingPartRepository;

    private final FundingApplicationRepository fundingApplicationRepository;

    private final ProjectRepository projectRepository;

    private final ThesisRepository thesisRepository;

    private final ProjectDocumentRepository projectDocumentRepository;

    public void initializeProjectTestingData(LanguageTag englishTag, OrganisationUnit funder1,
                                             OrganisationUnit partner1, Person person1,
                                             Thesis document1) {
        var currencyEuro = currencyRepository.findByCode("EUR").orElseThrow();

        var fundingProgram1 = new FundingProgram();
        fundingProgram1.setName(
            Set.of(new MultiLingualContent(englishTag, "Horizon Europe", 1)));
        fundingProgram1.setDateFrom(LocalDate.of(2020, 1, 1));
        fundingProgram1.setDateTo(LocalDate.of(2035, 5, 14));
        fundingProgram1.setFunder(funder1);

        var fundingProgram2 = new FundingProgram();
        fundingProgram2.setName(
            Set.of(new MultiLingualContent(englishTag, "Ministry of Science", 1)));
        fundingProgram2.setDateFrom(LocalDate.of(2022, 12, 1));
        fundingProgram2.setDateTo(LocalDate.of(2025, 2, 1));
        fundingProgram2.setFunder(funder1);

        fundingProgramRepository.saveAll(List.of(fundingProgram1, fundingProgram2));

        var fundingCall1 = new FundingCall();
        fundingCall1.setName(
            Set.of(new MultiLingualContent(englishTag, "Funding Call 1", 1)));
        fundingCall1.setDateFrom(LocalDate.of(2020, 2, 1));
        fundingCall1.setDateTo(LocalDate.of(2021, 2, 1));
        fundingCall1.setFundingProgram(fundingProgram1);
        fundingCall1.setFunder(fundingProgram1.getFunder());

        var fundingCall2 = new FundingCall();
        fundingCall2.setName(
            Set.of(new MultiLingualContent(englishTag, "Funding Call 2", 1)));
        fundingCall2.setDateFrom(LocalDate.of(2022, 7, 6));
        fundingCall2.setDateTo(LocalDate.of(2023, 3, 17));
        fundingCall2.setFundingProgram(fundingProgram1);
        fundingCall2.setFunder(fundingProgram1.getFunder());

        fundingCallRepository.saveAll(List.of(fundingCall1, fundingCall2));

        var project1 = new Project();
        project1.setName(Set.of(new MultiLingualContent(englishTag, "Test Project 1", 1)));
        project1.setStatus(ProjectStatus.SUBMITTED);
        project1.setCollaborationType(ProjectCollaborationType.INTERNAL);
        project1.setResearchType(ProjectResearchType.OTHER);
        project1.setDateFrom(LocalDate.of(2023, 1, 1));
        project1.setDateTo(LocalDate.of(2026, 12, 31));
        project1.setNationalId("TEST-PROJ-0001");

        var project2 = new Project();
        project2.setName(Set.of(new MultiLingualContent(englishTag, "Test Project 2", 1)));
        project2.setStatus(ProjectStatus.SUBMITTED);
        project2.setCollaborationType(ProjectCollaborationType.NATIONAL);
        project2.setResearchType(ProjectResearchType.OTHER);
        project2.setDateFrom(LocalDate.of(2020, 6, 1));
        project2.setDateTo(LocalDate.of(2023, 5, 31));
        project2.setNationalId("TEST-PROJ-0002");

        var project3 = new Project();
        project3.setName(Set.of(new MultiLingualContent(englishTag, "Test Project 3", 1)));
        project3.setStatus(ProjectStatus.SUBMITTED);
        project3.setCollaborationType(ProjectCollaborationType.INTERNAL);
        project3.setResearchType(ProjectResearchType.OTHER);
        project3.setDateFrom(LocalDate.of(2023, 1, 1));
        project3.setDateTo(LocalDate.of(2026, 12, 31));
        project3.setNationalId("TEST-PROJ-0003");
        project3.setCosts(new MonetaryAmount(100000, currencyEuro));

        var project4 = new Project();
        project4.setName(Set.of(new MultiLingualContent(englishTag, "Test Project 4", 1)));
        project4.setStatus(ProjectStatus.SUBMITTED);
        project4.setCollaborationType(ProjectCollaborationType.INTERNAL);
        project4.setResearchType(ProjectResearchType.OTHER);
        project4.setDateFrom(LocalDate.of(2023, 1, 1));
        project4.setDateTo(LocalDate.of(2026, 12, 31));
        project4.setNationalId("TEST-PROJ-0004");

        var investigator = new PersonProjectContribution();
        investigator.setPerson(person1);
        investigator.setContributionType(
            PersonProjectContributionType.PRINCIPLE_INVESTIGATOR);
        investigator.setOrderNumber(1);
        investigator.setApproveStatus(ApproveStatus.APPROVED);
        investigator.setProject(project1);
        var investigatorStatement = new AffiliationStatement();
        investigatorStatement.setDisplayPersonName(new PersonName(
            person1.getName().getFirstname(), person1.getName().getOtherName(),
            person1.getName().getLastname(), null, null, PersonNameType.CITATION_NAME));
        investigator.setAffiliationStatement(investigatorStatement);

        var externalName = new PersonName();
        externalName.setLastname("Martins, Luis F. G.");
        var externalStatement = new AffiliationStatement();
        externalStatement.setDisplayPersonName(externalName);

        var externalMember = new PersonProjectContribution();
        externalMember.setAffiliationStatement(externalStatement);
        externalMember.setContributionType(PersonProjectContributionType.TEAM_MEMBER);
        externalMember.setInvestigationRole(PersonProjectInvestigationRole.RESEARCH_FELLOW);
        externalMember.setOrderNumber(2);
        externalMember.setApproveStatus(ApproveStatus.APPROVED);
        externalMember.setProject(project1);

        project1.setPersons(new HashSet<>(Set.of(investigator, externalMember)));

        var coordinator = new OrganisationUnitProjectContribution();
        coordinator.setOrganisationUnit(funder1);
        coordinator.setContributionType(OrganisationUnitProjectContributionType.COORDINATOR);
        coordinator.setOrderNumber(1);
        coordinator.setApproveStatus(ApproveStatus.APPROVED);
        coordinator.setProject(project1);

        var consortiumMember = new OrganisationUnitProjectContribution();
        consortiumMember.setOrganisationUnit(partner1);
        consortiumMember.setContributionType(
            OrganisationUnitProjectContributionType.CONSORTIUM_MEMBER);
        consortiumMember.setOrderNumber(2);
        consortiumMember.setApproveStatus(ApproveStatus.APPROVED);
        consortiumMember.setProject(project1);

        project1.setOrganisations(new HashSet<>(Set.of(coordinator, consortiumMember)));

        projectRepository.saveAll(List.of(project1, project2, project3, project4));

        var funding1 = new Funding();
        funding1.setName(Set.of(new MultiLingualContent(englishTag, "Test Funding", 1)));
        funding1.setDateFrom(LocalDate.of(2022, 7, 6));
        funding1.setDateTo(LocalDate.of(2023, 3, 17));
        funding1.setAmount(new MonetaryAmount(1000000, currencyEuro));
        funding1.setFunder(funder1);
        funding1.setFundingCall(fundingCall1);
        project1.addFunding(funding1);

        var funding2 = new Funding();
        funding2.setName(Set.of(new MultiLingualContent(englishTag, "Small Funding", 1)));
        funding2.setDateFrom(LocalDate.of(2023, 7, 6));
        funding2.setDateTo(LocalDate.of(2024, 3, 17));
        funding2.setAmount(new MonetaryAmount(1000000, currencyEuro));
        funding2.setFunder(funder1);
        funding2.setFundingCall(fundingCall1);
        project2.addFunding(funding2);

        var funding3 = new Funding();
        funding3.setName(Set.of(new MultiLingualContent(englishTag, "Big Funding", 1)));
        funding3.setDateFrom(LocalDate.of(2024, 7, 6));
        funding3.setDateTo(LocalDate.of(2025, 3, 17));
        funding3.setAmount(new MonetaryAmount(1000000000, currencyEuro));
        funding3.setFunder(funder1);
        funding3.setFundingCall(fundingCall1);
        project1.addFunding(funding3);

        var funding4 = new Funding();
        funding4.setName(Set.of(new MultiLingualContent(englishTag, "Other Funding", 1)));
        funding4.setDateFrom(LocalDate.of(2023, 7, 6));
        funding4.setDateTo(LocalDate.of(2024, 3, 17));
        funding4.setAmount(new MonetaryAmount(1000000, currencyEuro));
        funding4.setFunder(funder1);
        funding4.setFundingCall(fundingCall1);
        project4.addFunding(funding4);

        fundingRepository.saveAll(List.of(funding1, funding2, funding3, funding4));

        var fundingPart1 = new FundingPart();
        fundingPart1.setDescription(Set.of(new MultiLingualContent(englishTag, "Small Part", 1)));
        fundingPart1.setAmount(new MonetaryAmount(3000, currencyEuro));
        fundingPart1.setFunding(funding1);

        var fundingPart2 = new FundingPart();
        fundingPart2.setDescription(Set.of(new MultiLingualContent(englishTag, "Big Part", 1)));
        fundingPart2.setAmount(new MonetaryAmount(10000, currencyEuro));
        fundingPart2.setFunding(funding3);

        fundingPartRepository.saveAll(List.of(fundingPart1, fundingPart2));

        var fundingApplication1 = new FundingApplication();
        fundingApplication1.setFundingCall(fundingCall1);
        project1.addFundingApplication(fundingApplication1);

        var fundingApplication2 = new FundingApplication();
        fundingApplication2.setFundingCall(fundingCall1);
        project2.addFundingApplication(fundingApplication2);

        fundingApplicationRepository.saveAll(List.of(fundingApplication1, fundingApplication2));

        var projectDocument1 = new ProjectDocument();
        projectDocument1.setProject(project1);
        projectDocument1.setDocument(document1);
        projectDocument1.setRelationType(ProjectDocumentType.RESULT);

        projectDocumentRepository.save(projectDocument1);

    }
}
