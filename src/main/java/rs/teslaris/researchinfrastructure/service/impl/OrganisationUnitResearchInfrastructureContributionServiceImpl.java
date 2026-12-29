package rs.teslaris.researchinfrastructure.service.impl;

import jakarta.validation.ValidationException;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import rs.teslaris.core.annotation.Traceable;
import rs.teslaris.core.converter.commontypes.FlexibleDateConverter;
import rs.teslaris.core.converter.document.DocumentFileConverter;
import rs.teslaris.core.dto.document.DocumentFileDTO;
import rs.teslaris.core.dto.document.DocumentFileResponseDTO;
import rs.teslaris.core.model.commontypes.ApproveStatus;
import rs.teslaris.core.model.commontypes.FlexibleDate;
import rs.teslaris.core.model.document.DocumentFile;
import rs.teslaris.core.service.impl.JPAServiceImpl;
import rs.teslaris.core.service.interfaces.commontypes.MultilingualContentService;
import rs.teslaris.core.service.interfaces.document.DocumentFileService;
import rs.teslaris.core.service.interfaces.institution.OrganisationUnitService;
import rs.teslaris.core.service.interfaces.person.PersonService;
import rs.teslaris.core.util.exceptionhandling.exception.DateRangeException;
import rs.teslaris.core.util.exceptionhandling.exception.NotFoundException;
import rs.teslaris.researchinfrastructure.converter.OrganisationUnitResearchInfrastructureContributionConverter;
import rs.teslaris.researchinfrastructure.dto.OrganisationUnitResearchInfrastructureContributionDTO;
import rs.teslaris.researchinfrastructure.model.OrganisationUnitResearchInfrastructureContribution;
import rs.teslaris.researchinfrastructure.repository.OrganisationUnitResearchInfrastructureContributionRepository;
import rs.teslaris.researchinfrastructure.service.interfaces.OrganisationUnitResearchInfrastructureContributionService;
import rs.teslaris.researchinfrastructure.service.interfaces.ResearchInfrastructureService;

@Service
@RequiredArgsConstructor
@Transactional
@Traceable
public class OrganisationUnitResearchInfrastructureContributionServiceImpl
    extends JPAServiceImpl<OrganisationUnitResearchInfrastructureContribution>
    implements OrganisationUnitResearchInfrastructureContributionService {

    private final OrganisationUnitResearchInfrastructureContributionRepository
        organisationUnitResearchInfrastructureContributionRepository;

    private final ResearchInfrastructureService researchInfrastructureService;

    private final OrganisationUnitService organisationUnitService;

    private final PersonService personService;

    private final MultilingualContentService multilingualContentService;

    private final DocumentFileService documentFileService;


    @Override
    protected JpaRepository<OrganisationUnitResearchInfrastructureContribution, Integer>
    getEntityRepository() {
        return organisationUnitResearchInfrastructureContributionRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public List<OrganisationUnitResearchInfrastructureContributionDTO> readContributions(
        Integer researchInfrastructureId) {
        return organisationUnitResearchInfrastructureContributionRepository
            .findAllByResearchInfrastructureIdOrderByOrderNumberAsc(researchInfrastructureId)
            .stream()
            .map(OrganisationUnitResearchInfrastructureContributionConverter::toDTO)
            .toList();
    }

    @Override
    public OrganisationUnitResearchInfrastructureContributionDTO addContribution(
        Integer researchInfrastructureId,
        OrganisationUnitResearchInfrastructureContributionDTO dto) {
        var researchInfrastructure = researchInfrastructureService.findOne(researchInfrastructureId);
        var contribution = new OrganisationUnitResearchInfrastructureContribution();
        contribution.setResearchInfrastructure(researchInfrastructure);
        contribution.setApproveStatus(ApproveStatus.APPROVED);
        setCommonFields(contribution, dto);

        var savedContribution = save(contribution);
        researchInfrastructure.getOrganisations().add(savedContribution);
        researchInfrastructureService.refreshResearchInfrastructureIndex(
            researchInfrastructureId);

        return OrganisationUnitResearchInfrastructureContributionConverter.toDTO(
            savedContribution);
    }

    @Override
    public void updateContribution(Integer researchInfrastructureId, Integer contributionId,
                                   OrganisationUnitResearchInfrastructureContributionDTO dto) {
        var contribution = findOwnContribution(researchInfrastructureId, contributionId);
        setCommonFields(contribution, dto);

        save(contribution);
        researchInfrastructureService.refreshResearchInfrastructureIndex(
            researchInfrastructureId);
    }

    @Override
    public void deleteContribution(Integer researchInfrastructureId, Integer contributionId) {
        findOwnContribution(researchInfrastructureId, contributionId);
        delete(contributionId);
        researchInfrastructureService.refreshResearchInfrastructureIndex(
            researchInfrastructureId);
    }

    @Override
    public DocumentFileResponseDTO addProof(Integer researchInfrastructureId,
                                            Integer contributionId, DocumentFileDTO proof) {
        var contribution = findOwnContribution(researchInfrastructureId, contributionId);
        var documentFile = documentFileService.saveNewDocument(proof, false);
        contribution.getProofs().add(documentFile);
        save(contribution);

        return DocumentFileConverter.toDTO(documentFile);
    }

    @Override
    public DocumentFileResponseDTO updateProof(Integer researchInfrastructureId,
                                               Integer contributionId, DocumentFileDTO proof) {
        findProof(findOwnContribution(researchInfrastructureId, contributionId), proof.getId());
        return documentFileService.editDocumentFile(proof, false);
    }

    @Override
    public void deleteProof(Integer researchInfrastructureId, Integer contributionId,
                            Integer proofId) {
        var contribution = findOwnContribution(researchInfrastructureId, contributionId);
        var documentFile = findProof(contribution, proofId);
        contribution.getProofs().remove(documentFile);
        save(contribution);

        documentFileService.deleteDocumentFile(documentFile.getServerFilename());
    }

    private OrganisationUnitResearchInfrastructureContribution findOwnContribution(
        Integer researchInfrastructureId, Integer contributionId) {
        var contribution = findOne(contributionId);
        if (!contribution.getResearchInfrastructure().getId().equals(researchInfrastructureId)) {
            throw new NotFoundException("Research infrastructure contribution does not exist.");
        }

        return contribution;
    }

    private DocumentFile findProof(OrganisationUnitResearchInfrastructureContribution contribution,
                                   Integer proofId) {
        return contribution.getProofs().stream()
            .filter(proof -> proof.getId().equals(proofId))
            .findFirst()
            .orElseThrow(() -> new NotFoundException(
                "Research infrastructure contribution proof does not exist."));
    }

    private void setCommonFields(OrganisationUnitResearchInfrastructureContribution contribution,
                                 OrganisationUnitResearchInfrastructureContributionDTO dto) {
        validate(dto);

        contribution.setOrganisationUnit(Objects.nonNull(dto.getOrganisationUnitId()) ?
            organisationUnitService.findOne(dto.getOrganisationUnitId()) : null);
        contribution.setDisplayOrganisationUnit(
            Objects.nonNull(dto.getOrganisationUnitId()) ? new HashSet<>() :
                multilingualContentService.getMultilingualContent(
                    dto.getDisplayOrganisationUnit()));
        contribution.setContactPerson(Objects.nonNull(dto.getContactPersonId()) ?
            personService.findOne(dto.getContactPersonId()) : null);

        contribution.setContributionType(dto.getContributionType());
        contribution.setContributionDescription(
            multilingualContentService.getMultilingualContent(dto.getContributionDescription()));
        contribution.setOrderNumber(dto.getOrderNumber());
        contribution.setDateFrom(FlexibleDateConverter.fromDTONullable(dto.getDateFrom()));
        contribution.setDateTo(FlexibleDateConverter.fromDTONullable(dto.getDateTo()));
        contribution.setUris(Objects.requireNonNullElse(dto.getUris(), new HashSet<>()));
        contribution.setMainContributor(
            Objects.requireNonNullElse(dto.getIsMainContributor(), false));
        contribution.setFavorite(Objects.requireNonNullElse(dto.getFavorite(), false));
    }

    private void validate(OrganisationUnitResearchInfrastructureContributionDTO dto) {
        if (Objects.isNull(dto.getOrganisationUnitId()) && !hasDisplayName(dto)) {
            throw new ValidationException("researchInfrastructureOrganisationMissingMessage");
        }

        if (!FlexibleDate.isRangeOrdered(
            FlexibleDateConverter.fromDTONullable(dto.getDateFrom()),
            FlexibleDateConverter.fromDTONullable(dto.getDateTo()))) {
            throw new DateRangeException("dateRangeIssueMessage");
        }
    }

    private boolean hasDisplayName(OrganisationUnitResearchInfrastructureContributionDTO dto) {
        return Objects.nonNull(dto.getDisplayOrganisationUnit()) &&
            dto.getDisplayOrganisationUnit().stream()
                .anyMatch(name -> StringUtils.hasText(name.getContent()));
    }
}
