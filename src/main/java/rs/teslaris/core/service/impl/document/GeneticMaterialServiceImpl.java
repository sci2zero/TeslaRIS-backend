package rs.teslaris.core.service.impl.document;

import java.util.Collections;
import java.util.HashSet;
import java.util.Objects;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rs.teslaris.core.annotation.Traceable;
import rs.teslaris.core.applicationevent.ReindexExternalIndicatorsEvent;
import rs.teslaris.core.applicationevent.RevisionCreateEvent;
import rs.teslaris.core.applicationevent.RevisionType;
import rs.teslaris.core.converter.document.GeneticMaterialConverter;
import rs.teslaris.core.dto.document.GeneticMaterialDTO;
import rs.teslaris.core.indexmodel.DocumentPublicationIndex;
import rs.teslaris.core.indexmodel.DocumentPublicationType;
import rs.teslaris.core.indexrepository.DocumentPublicationIndexRepository;
import rs.teslaris.core.model.document.GeneticMaterial;
import rs.teslaris.core.repository.document.DocumentRepository;
import rs.teslaris.core.repository.institution.CommissionRepository;
import rs.teslaris.core.repository.person.InvolvementRepository;
import rs.teslaris.core.service.impl.document.cruddelegate.GeneticMaterialJPAServiceImpl;
import rs.teslaris.core.service.interfaces.classification.AssessmentGroupResolver;
import rs.teslaris.core.service.interfaces.commontypes.CountryService;
import rs.teslaris.core.service.interfaces.commontypes.CrisContextInformationService;
import rs.teslaris.core.service.interfaces.commontypes.MultilingualContentService;
import rs.teslaris.core.service.interfaces.commontypes.ResearchAreaService;
import rs.teslaris.core.service.interfaces.commontypes.SearchService;
import rs.teslaris.core.service.interfaces.document.CitationService;
import rs.teslaris.core.service.interfaces.document.DocumentFileService;
import rs.teslaris.core.service.interfaces.document.DocumentLookupService;
import rs.teslaris.core.service.interfaces.document.EventService;
import rs.teslaris.core.service.interfaces.document.GeneticMaterialService;
import rs.teslaris.core.service.interfaces.document.PublisherService;
import rs.teslaris.core.service.interfaces.institution.OrganisationUnitAssociationConfigurationService;
import rs.teslaris.core.service.interfaces.institution.OrganisationUnitService;
import rs.teslaris.core.service.interfaces.institution.OrganisationUnitTrustConfigurationService;
import rs.teslaris.core.service.interfaces.person.PersonContributionService;
import rs.teslaris.core.util.exceptionhandling.exception.NotFoundException;
import rs.teslaris.core.util.functional.FunctionalUtil;
import rs.teslaris.core.util.language.LanguageAbbreviations;
import rs.teslaris.core.util.migration.MigrationContext;
import rs.teslaris.core.util.reindex.ReindexResumeState;
import rs.teslaris.core.util.restoration.RestorationSupport;
import rs.teslaris.core.util.search.ExpressionTransformer;
import rs.teslaris.core.util.search.SearchFieldsLoader;
import rs.teslaris.core.util.session.SessionUtil;
import rs.teslaris.core.util.visibility.PublicVisibility;

@Service
@Traceable
@Slf4j
public class GeneticMaterialServiceImpl extends DocumentPublicationServiceImpl implements
    GeneticMaterialService {

    private final GeneticMaterialJPAServiceImpl geneticMaterialJPAService;

    private final PublisherService publisherService;


    @Autowired
    public GeneticMaterialServiceImpl(MultilingualContentService multilingualContentService,
                                      DocumentPublicationIndexRepository documentPublicationIndexRepository,
                                      SearchService<DocumentPublicationIndex> searchService,
                                      OrganisationUnitService organisationUnitService,
                                      DocumentRepository documentRepository,
                                      DocumentFileService documentFileService,
                                      CitationService citationService,
                                      ApplicationEventPublisher applicationEventPublisher,
                                      CrisContextInformationService crisContextInformationService,
                                      PersonContributionService personContributionService,
                                      ExpressionTransformer expressionTransformer,
                                      EventService eventService,
                                      CommissionRepository commissionRepository,
                                      SearchFieldsLoader searchFieldsLoader,
                                      OrganisationUnitTrustConfigurationService organisationUnitTrustConfigurationService,
                                      InvolvementRepository involvementRepository,
                                      OrganisationUnitAssociationConfigurationService organisationUnitAssociationConfigurationService,
                                      DocumentLookupService documentLookupService,
                                      CountryService countryService,
                                      AssessmentGroupResolver assessmentGroupResolver,
                                      ResearchAreaService researchAreaService,
                                      GeneticMaterialJPAServiceImpl geneticMaterialJPAService,
                                      PublisherService publisherService) {
        super(multilingualContentService, documentPublicationIndexRepository, searchService,
            organisationUnitService, documentRepository, documentFileService, citationService,
            applicationEventPublisher, crisContextInformationService, personContributionService,
            expressionTransformer, eventService, commissionRepository, searchFieldsLoader,
            organisationUnitTrustConfigurationService, involvementRepository,
            organisationUnitAssociationConfigurationService, documentLookupService, countryService,
            assessmentGroupResolver, researchAreaService);
        this.geneticMaterialJPAService = geneticMaterialJPAService;
        this.publisherService = publisherService;
    }

    @Override
    @Transactional
    public GeneticMaterial findGeneticMaterialById(Integer geneticMaterialId) {
        return geneticMaterialJPAService.findOne(geneticMaterialId);
    }

    @Override
    @Transactional(readOnly = true)
    public GeneticMaterialDTO readGeneticMaterialById(Integer geneticMaterialId) {
        GeneticMaterial geneticMaterial;
        try {
            geneticMaterial = geneticMaterialJPAService.findOne(geneticMaterialId);
        } catch (NotFoundException e) {
            log.info("Trying to read non-existent GENETIC_MATERIAL with ID {}. Clearing index.",
                geneticMaterialId);
            this.clearIndexWhenFailedRead(geneticMaterialId,
                DocumentPublicationType.GENETIC_MATERIAL);
            throw e;
        }

        if (!SessionUtil.isUserLoggedIn() &&
            !PublicVisibility.isPubliclyVisible(geneticMaterial)) {
            throw new NotFoundException("Document with given id does not exist.");
        }

        return GeneticMaterialConverter.toDTO(geneticMaterial);
    }

    @Override
    @Transactional
    public GeneticMaterial createGeneticMaterial(GeneticMaterialDTO geneticMaterialDTO,
                                                 Boolean index) {
        var newGeneticMaterial = new GeneticMaterial();

        checkForDocumentDate(geneticMaterialDTO);
        setCommonFields(newGeneticMaterial, geneticMaterialDTO, new HashSet<>());
        setGeneticMaterialRelatedFields(newGeneticMaterial, geneticMaterialDTO);

        var savedGeneticMaterial = geneticMaterialJPAService.save(newGeneticMaterial);

        if (!MigrationContext.isActive()) {
            applicationEventPublisher.publishEvent(
                new RevisionCreateEvent(
                    DocumentPublicationType.GENETIC_MATERIAL.name(),
                    savedGeneticMaterial.getId(),
                    null,
                    GeneticMaterialConverter.toDTO(savedGeneticMaterial),
                    RevisionType.CREATE
                )
            );
        }

        if (index) {
            indexGeneticMaterial(savedGeneticMaterial, new DocumentPublicationIndex());
        }

        sendNotifications(savedGeneticMaterial, Collections.emptySet());

        return savedGeneticMaterial;
    }

    @Override
    @Transactional
    public void editGeneticMaterial(Integer geneticMaterialId,
                                    GeneticMaterialDTO geneticMaterialDTO) {
        var geneticMaterialToUpdate = geneticMaterialJPAService.findOne(geneticMaterialId);

        if (!MigrationContext.isActive()) {
            applicationEventPublisher.publishEvent(
                new RevisionCreateEvent(
                    DocumentPublicationType.GENETIC_MATERIAL.name(),
                    geneticMaterialId,
                    GeneticMaterialConverter.toDTO(geneticMaterialToUpdate),
                    geneticMaterialDTO,
                    RevisionType.UPDATE
                )
            );
        }

        checkForDocumentDate(geneticMaterialDTO);
        var oldContributorIds = clearCommonFields(geneticMaterialToUpdate);
        setCommonFields(geneticMaterialToUpdate, geneticMaterialDTO, oldContributorIds);

        setGeneticMaterialRelatedFields(geneticMaterialToUpdate, geneticMaterialDTO);

        geneticMaterialJPAService.save(geneticMaterialToUpdate);

        indexGeneticMaterial(geneticMaterialToUpdate,
            documentPublicationIndexRepository.findDocumentPublicationIndexByDatabaseId(
                    geneticMaterialId)
                .orElse(new DocumentPublicationIndex()));

        sendNotifications(geneticMaterialToUpdate, oldContributorIds);
    }

    @Override
    @Transactional
    public void deleteGeneticMaterial(Integer geneticMaterialId) {
        var geneticMaterialToDelete = geneticMaterialJPAService.findOne(geneticMaterialId);

        updateIndexedPersonContributions(geneticMaterialToDelete);

        deleteProofsAndFileItems(geneticMaterialToDelete);

        geneticMaterialJPAService.delete(geneticMaterialId);
        documentRepository.deleteDocumentContributions(geneticMaterialId);
        save(geneticMaterialToDelete);

        documentPublicationIndexRepository.delete(
            findDocumentPublicationIndexByDatabaseId(geneticMaterialId));
    }

    @Override
    @Transactional(readOnly = true)
    public void reindexGeneticMaterials(ReindexResumeState resumeState) {
        // Super service does the initial deletion

        FunctionalUtil.processAllPages(
            100,
            Sort.by(Sort.Direction.ASC, "id"),
            geneticMaterialJPAService::findAll,
            geneticMaterial -> {
                if (resumeState.isIndexed(geneticMaterial.getId())) {
                    return;
                }

                var index = indexGeneticMaterial(geneticMaterial, new DocumentPublicationIndex());
                applicationEventPublisher.publishEvent(new ReindexExternalIndicatorsEvent(index));
            }
        );
    }

    @Override
    @Transactional(readOnly = true)
    public void indexGeneticMaterial(GeneticMaterial geneticMaterial) {
        indexGeneticMaterial(geneticMaterial,
            documentPublicationIndexRepository.findDocumentPublicationIndexByDatabaseId(
                geneticMaterial.getId()).orElse(new DocumentPublicationIndex()));
    }

    private void setGeneticMaterialRelatedFields(GeneticMaterial geneticMaterial,
                                                 GeneticMaterialDTO geneticMaterialDTO) {
        geneticMaterial.setInternalNumber(geneticMaterialDTO.getInternalNumber());
        geneticMaterial.setGeneticMaterialType(geneticMaterialDTO.getGeneticMaterialType());

        geneticMaterial.setPublisher(null);
        geneticMaterial.setAuthorReprint(false);

        if (Objects.nonNull(geneticMaterialDTO.getAuthorReprint()) &&
            geneticMaterialDTO.getAuthorReprint()) {
            geneticMaterial.setAuthorReprint(true);
        } else {
            geneticMaterial.setPublisher(RestorationSupport.resolveOptional(
                geneticMaterialDTO.getPublisherId(), publisherService, publisherService::findOne,
                "publisherId",
                "restorePublisherMissingMessage"));
        }
    }

    private DocumentPublicationIndex indexGeneticMaterial(GeneticMaterial geneticMaterial,
                                                          DocumentPublicationIndex index) {
        indexCommonFields(geneticMaterial, index);

        index.setType(DocumentPublicationType.GENETIC_MATERIAL.name());
        if (Objects.nonNull(geneticMaterial.getPublisher())) {
            index.setPublisherId(geneticMaterial.getPublisher().getId());
        }
        index.setAuthorReprint(geneticMaterial.getAuthorReprint());

        index.setApa(
            citationService.craftCitationInGivenStyle(
                "apa", index, LanguageAbbreviations.ENGLISH)
        );

        documentPublicationIndexRepository.save(index);

        return index;
    }
}

