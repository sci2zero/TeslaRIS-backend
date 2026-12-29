package rs.teslaris.researchinfrastructure.service.impl;

import jakarta.validation.ValidationException;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import rs.teslaris.core.annotation.Traceable;
import rs.teslaris.core.applicationevent.PersonContributionsChangeEvent;
import rs.teslaris.core.converter.commontypes.FlexibleDateConverter;
import rs.teslaris.core.converter.document.DocumentFileConverter;
import rs.teslaris.core.dto.document.DocumentFileDTO;
import rs.teslaris.core.dto.document.DocumentFileResponseDTO;
import rs.teslaris.core.model.commontypes.ApproveStatus;
import rs.teslaris.core.model.commontypes.FlexibleDate;
import rs.teslaris.core.model.document.AffiliationStatement;
import rs.teslaris.core.model.document.DocumentFile;
import rs.teslaris.core.model.person.Person;
import rs.teslaris.core.model.person.PersonName;
import rs.teslaris.core.model.person.PersonNameType;
import rs.teslaris.core.service.impl.JPAServiceImpl;
import rs.teslaris.core.service.interfaces.commontypes.MultilingualContentService;
import rs.teslaris.core.service.interfaces.commontypes.ResearchAreaService;
import rs.teslaris.core.service.interfaces.document.DocumentFileService;
import rs.teslaris.core.service.interfaces.institution.OrganisationUnitService;
import rs.teslaris.core.service.interfaces.person.PersonService;
import rs.teslaris.core.util.exceptionhandling.exception.DateRangeException;
import rs.teslaris.core.util.exceptionhandling.exception.NotFoundException;
import rs.teslaris.researchinfrastructure.converter.PersonResearchInfrastructureContributionConverter;
import rs.teslaris.researchinfrastructure.dto.PersonResearchInfrastructureContributionDTO;
import rs.teslaris.researchinfrastructure.model.PersonResearchInfrastructureContribution;
import rs.teslaris.researchinfrastructure.repository.PersonResearchInfrastructureContributionRepository;
import rs.teslaris.researchinfrastructure.service.interfaces.PersonResearchInfrastructureContributionService;
import rs.teslaris.researchinfrastructure.service.interfaces.ResearchInfrastructureService;

@Service
@RequiredArgsConstructor
@Transactional
@Traceable
public class PersonResearchInfrastructureContributionServiceImpl
    extends JPAServiceImpl<PersonResearchInfrastructureContribution>
    implements PersonResearchInfrastructureContributionService {

    private final PersonResearchInfrastructureContributionRepository
        personResearchInfrastructureContributionRepository;

    private final ResearchInfrastructureService researchInfrastructureService;

    private final PersonService personService;

    private final OrganisationUnitService organisationUnitService;

    private final ResearchAreaService researchAreaService;

    private final MultilingualContentService multilingualContentService;

    private final DocumentFileService documentFileService;

    private final ApplicationEventPublisher applicationEventPublisher;


    @Override
    protected JpaRepository<PersonResearchInfrastructureContribution, Integer>
    getEntityRepository() {
        return personResearchInfrastructureContributionRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public List<PersonResearchInfrastructureContributionDTO> readContributions(
        Integer researchInfrastructureId) {
        return personResearchInfrastructureContributionRepository
            .findAllByResearchInfrastructureIdOrderByOrderNumberAsc(researchInfrastructureId)
            .stream()
            .map(PersonResearchInfrastructureContributionConverter::toDTO)
            .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<PersonResearchInfrastructureContributionDTO> readContributionsForPerson(
        Integer personId) {
        personService.findOne(personId);
        return personResearchInfrastructureContributionRepository.findAllForPerson(personId)
            .stream()
            .map(PersonResearchInfrastructureContributionConverter::toDTO)
            .toList();
    }

    @Override
    public PersonResearchInfrastructureContributionDTO addContribution(
        Integer researchInfrastructureId, PersonResearchInfrastructureContributionDTO dto) {
        var researchInfrastructure = researchInfrastructureService.findOne(researchInfrastructureId);
        var contribution = new PersonResearchInfrastructureContribution();
        contribution.setResearchInfrastructure(researchInfrastructure);
        contribution.setApproveStatus(ApproveStatus.APPROVED);
        setCommonFields(contribution, dto);

        var savedContribution = save(contribution);
        researchInfrastructure.getPersons().add(savedContribution);
        researchInfrastructureService.refreshResearchInfrastructureIndex(
            researchInfrastructureId);
        publishContributorsChange(savedContribution.getPerson());

        return PersonResearchInfrastructureContributionConverter.toDTO(savedContribution);
    }

    @Override
    public void updateContribution(Integer researchInfrastructureId, Integer contributionId,
                                   PersonResearchInfrastructureContributionDTO dto) {
        var contribution = findOwnContribution(researchInfrastructureId, contributionId);
        var previousContributor = contribution.getPerson();
        setCommonFields(contribution, dto);

        save(contribution);
        researchInfrastructureService.refreshResearchInfrastructureIndex(
            researchInfrastructureId);
        publishContributorsChange(previousContributor, contribution.getPerson());
    }

    @Override
    public void deleteContribution(Integer researchInfrastructureId, Integer contributionId) {
        var contributor = findOwnContribution(researchInfrastructureId, contributionId).getPerson();
        delete(contributionId);
        researchInfrastructureService.refreshResearchInfrastructureIndex(
            researchInfrastructureId);
        publishContributorsChange(contributor);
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

    private PersonResearchInfrastructureContribution findOwnContribution(
        Integer researchInfrastructureId, Integer contributionId) {
        var contribution = findOne(contributionId);
        if (!contribution.getResearchInfrastructure().getId().equals(researchInfrastructureId)) {
            throw new NotFoundException("Research infrastructure contribution does not exist.");
        }

        return contribution;
    }

    private void publishContributorsChange(Person... contributors) {
        var personIds = Stream.of(contributors)
            .filter(Objects::nonNull)
            .map(Person::getId)
            .collect(Collectors.toSet());

        if (!personIds.isEmpty()) {
            applicationEventPublisher.publishEvent(new PersonContributionsChangeEvent(personIds));
        }
    }

    private DocumentFile findProof(PersonResearchInfrastructureContribution contribution,
                                   Integer proofId) {
        return contribution.getProofs().stream()
            .filter(proof -> proof.getId().equals(proofId))
            .findFirst()
            .orElseThrow(() -> new NotFoundException(
                "Research infrastructure contribution proof does not exist."));
    }

    private void setCommonFields(PersonResearchInfrastructureContribution contribution,
                                 PersonResearchInfrastructureContributionDTO dto) {
        validate(dto);

        var contributor =
            Objects.nonNull(dto.getPersonId()) ? personService.findOne(dto.getPersonId()) : null;
        contribution.setPerson(contributor);
        contribution.setOrderNumber(dto.getOrderNumber());
        contribution.setContributionType(dto.getContributionType());
        contribution.setContributionDescription(
            multilingualContentService.getMultilingualContent(dto.getContributionDescription()));

        contribution.setInstitutions(new HashSet<>());
        if (Objects.nonNull(dto.getInstitutionIds())) {
            contribution.setInstitutions(dto.getInstitutionIds().stream()
                .map(organisationUnitService::findOne)
                .collect(Collectors.toSet()));
        }

        var affiliation = new AffiliationStatement();
        affiliation.setDisplayAffiliationStatement(
            multilingualContentService.getMultilingualContent(
                dto.getDisplayAffiliationStatement()));
        affiliation.setDisplayPersonName(buildDisplayPersonName(dto, contributor));
        contribution.setAffiliationStatement(affiliation);

        contribution.setResearchAreas(new HashSet<>());
        if (Objects.nonNull(dto.getResearchAreasId()) && !dto.getResearchAreasId().isEmpty()) {
            contribution.setResearchAreas(new HashSet<>(
                researchAreaService.getResearchAreasByIds(
                    dto.getResearchAreasId().stream().toList())));
        }

        contribution.setFavorite(Objects.requireNonNullElse(dto.getFavorite(), false));
        contribution.setKeywords(
            multilingualContentService.getMultilingualContent(dto.getKeywords()));
        contribution.setDateFrom(FlexibleDateConverter.fromDTONullable(dto.getDateFrom()));
        contribution.setDateTo(FlexibleDateConverter.fromDTONullable(dto.getDateTo()));
        contribution.setUris(Objects.requireNonNullElse(dto.getUris(), new HashSet<>()));
        contribution.setIsMainContributor(
            Objects.requireNonNullElse(dto.getIsMainContributor(), false));
        contribution.setIsInvitedContributor(
            Objects.requireNonNullElse(dto.getIsInvitedContributor(), false));
    }

    private void validate(PersonResearchInfrastructureContributionDTO dto) {
        if (Objects.isNull(dto.getPersonId()) && !hasName(dto)) {
            throw new ValidationException("researchInfrastructureContributorMissingMessage");
        }

        if (!FlexibleDate.isRangeOrdered(
            FlexibleDateConverter.fromDTONullable(dto.getDateFrom()),
            FlexibleDateConverter.fromDTONullable(dto.getDateTo()))) {
            throw new DateRangeException("dateRangeIssueMessage");
        }
    }

    private boolean hasName(PersonResearchInfrastructureContributionDTO dto) {
        var name = dto.getPersonName();
        return Objects.nonNull(name) &&
            (StringUtils.hasText(name.getFirstname()) || StringUtils.hasText(name.getLastname()));
    }

    private PersonName buildDisplayPersonName(PersonResearchInfrastructureContributionDTO dto,
                                              Person contributor) {
        if (hasName(dto)) {
            var name = dto.getPersonName();
            return new PersonName(name.getFirstname(), name.getOtherName(), name.getLastname(),
                FlexibleDateConverter.fromDTONullable(name.getDateFrom()),
                FlexibleDateConverter.fromDTONullable(name.getDateTo()),
                Objects.requireNonNullElse(name.getPersonNameType(),
                    PersonNameType.CITATION_NAME));
        }

        if (Objects.nonNull(contributor) && Objects.nonNull(contributor.getName())) {
            var name = contributor.getName();
            return new PersonName(name.getFirstname(), name.getOtherName(), name.getLastname(),
                name.getDateFrom(), name.getDateTo(),
                Objects.requireNonNullElse(name.getNameType(), PersonNameType.CITATION_NAME));
        }

        return new PersonName();
    }
}
