package rs.teslaris.core.export;

import java.util.Collection;
import java.util.Date;
import java.util.List;
import java.util.Set;
import lombok.Builder;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import rs.teslaris.core.model.commontypes.FlexibleDate;
import rs.teslaris.core.model.commontypes.MonetaryAmount;
import rs.teslaris.core.model.commontypes.MultiLingualContent;
import rs.teslaris.core.model.funding.FundingType;
import rs.teslaris.core.model.institution.OrganisationUnit;
import rs.teslaris.core.model.person.Person;
import rs.teslaris.core.model.project.OrganisationUnitProjectContributionType;
import rs.teslaris.core.model.project.PersonProjectContributionType;
import rs.teslaris.core.model.project.PersonProjectInvestigationRole;
import rs.teslaris.core.model.project.ProjectCollaborationType;
import rs.teslaris.core.model.project.ProjectResearchType;
import rs.teslaris.core.model.project.ProjectStatus;

/**
 * Read the records in the transaction that gets them, because they contain lazy data.
 */
public interface ProjectExportSource {

    Page<ProjectRecord> findAllModifiedProjects(Pageable pageable, boolean allTime, Date since,
                                                Collection<Integer> failedIds);

    Page<FundingRecord> findAllModifiedFundings(Pageable pageable, boolean allTime, Date since,
                                                Collection<Integer> failedIds);

    /**
     * Marks the projects of a person as changed, so the next export takes them and their
     * fundings again.
     *
     * @return the number of projects marked
     */
    int markProjectsOfPersonChanged(Integer personId);

    int markProjectsAndFundingsOfOrganisationUnitChanged(Integer organisationUnitId);

    List<Integer> findFundingIdsOfDocument(Integer documentId);

    @Builder
    record ProjectRecord(
        Integer id,
        Date lastModification,
        Boolean deleted,
        Set<String> oldIds,
        String doi,
        String raid,
        String nationalId,
        List<IdentifierRecord> identifiers,
        Set<MultiLingualContent> name,
        Set<MultiLingualContent> description,
        Set<MultiLingualContent> nameAbbreviation,
        Set<MultiLingualContent> keywords,
        Set<String> uris,
        FlexibleDate dateFrom,
        FlexibleDate dateTo,
        ProjectStatus status,
        ProjectCollaborationType collaborationType,
        ProjectResearchType researchType,
        Boolean notFunded,
        MonetaryAmount costs,
        List<PersonContributionRecord> persons,
        List<OrganisationContributionRecord> organisations,
        // Documents linked to the project (ProjectDocument), without private entries.
        List<DocumentLinkRecord> documents,
        // Number of fundings of the project (not deleted). Used to credit outputs without
        // funding parts only when the project has exactly one funding.
        Integer fundingCount,
        Set<Integer> institutionIds,
        // IDs of the project's research areas, sorted.
        List<Integer> researchAreaIds
    ) {
    }

    /**
     * @param relationType the name of the project module's ProjectDocumentType (REPORT,
     *                     RESULT, USED, INTERNAL). A string, because core cannot use that enum.
     * @param fundingIds   the fundings that paid for this output (its funding parts); empty
     *                     when the output has no funding parts.
     */
    record DocumentLinkRecord(Integer documentId, String relationType, List<Integer> fundingIds) {
    }

    @Builder
    record FundingRecord(
        Integer id,
        Date lastModification,
        Boolean deleted,
        Set<String> oldIds,
        String doi,
        String grantAgreementId,
        List<IdentifierRecord> identifiers,
        ProjectRecord project,
        Set<MultiLingualContent> name,
        Set<MultiLingualContent> description,
        Set<MultiLingualContent> nameAbbreviation,
        Set<MultiLingualContent> keywords,
        Set<String> uris,
        OrganisationUnit funder,
        Set<MultiLingualContent> displayFunder,
        Set<MultiLingualContent> displayCall,
        Set<MultiLingualContent> displayProgram,
        Set<MultiLingualContent> fundingCallName,
        Set<MultiLingualContent> fundingProgramName,
        Set<FundingType> fundingTypes,
        MonetaryAmount amount,
        Boolean competitive,
        Boolean renewable,
        FlexibleDate dateSubmitted,
        FlexibleDate dateAwarded,
        FlexibleDate dateFrom,
        FlexibleDate dateTo,
        Boolean oaMandated,
        String oaMandateUrl,
        Boolean internalInvestment,
        Set<Integer> institutionIds,
        // IDs of the funding's research areas, sorted.
        List<Integer> researchAreaIds
    ) {
    }

    record PersonContributionRecord(
        Person person,
        String displayName,
        Integer orderNumber,
        PersonProjectContributionType contributionType,
        PersonProjectInvestigationRole investigationRole,
        List<Integer> institutionIds,
        FlexibleDate dateFrom,
        FlexibleDate dateTo
    ) {
    }

    record OrganisationContributionRecord(
        OrganisationUnit organisationUnit,
        Set<MultiLingualContent> displayName,
        Integer orderNumber,
        OrganisationUnitProjectContributionType contributionType,
        FlexibleDate dateFrom,
        FlexibleDate dateTo
    ) {
    }

    record IdentifierRecord(String code, String value, String urlTemplate) {
    }
}
