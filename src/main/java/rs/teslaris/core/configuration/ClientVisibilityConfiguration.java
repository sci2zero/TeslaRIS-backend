package rs.teslaris.core.configuration;

import java.util.List;
import java.util.Optional;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import rs.teslaris.core.indexmodel.DocumentPublicationIndex;
import rs.teslaris.core.indexmodel.EntityType;
import rs.teslaris.core.indexmodel.PersonIndex;
import rs.teslaris.core.indexrepository.DocumentPublicationIndexRepository;
import rs.teslaris.core.indexrepository.PersonIndexRepository;
import rs.teslaris.core.model.document.Document;
import rs.teslaris.core.model.person.Person;
import rs.teslaris.core.repository.document.DocumentRepository;
import rs.teslaris.core.repository.person.PersonRepository;
import rs.teslaris.core.revision.ClientVisibilityRefresher;
import rs.teslaris.core.revision.RepositoryClientVisibilityRefresher;
import rs.teslaris.core.service.interfaces.commontypes.SearchService;
import rs.teslaris.core.service.interfaces.document.DocumentLookupService;
import rs.teslaris.core.service.interfaces.document.DocumentPublicationService;
import rs.teslaris.core.service.interfaces.person.PersonService;

@Configuration
public class ClientVisibilityConfiguration {

    @Bean
    public ClientVisibilityRefresher personClientVisibilityRefresher(
        SearchService<PersonIndex> searchService, PersonRepository personRepository,
        PersonIndexRepository personIndexRepository, PersonService personService,
        PlatformTransactionManager transactionManager,
        ApplicationEventPublisher applicationEventPublisher) {
        return RepositoryClientVisibilityRefresher.<Person, PersonIndex>builder()
            .indexName("person")
            .indexClass(PersonIndex.class)
            .organisationUnitFields(
                List.of("employment_institutions_id", "employment_institutions_id_hierarchy"))
            .searchService(searchService)
            .entityRepository(personRepository)
            .indexRepository(personIndexRepository)
            .indexLookup(personIndexRepository::findByDatabaseId)
            .entityLookup(index -> personRepository.findById(index.getDatabaseId()))
            .databaseIdExtractor(PersonIndex::getDatabaseId)
            .scopeIndexer((person, index) ->
                personService.setPersonIndexEmploymentDetails(index, person))
            .entityTypeExtractor(person -> EntityType.PERSON.name())
            .transactionOperations(new TransactionTemplate(transactionManager))
            .applicationEventPublisher(applicationEventPublisher)
            .build();
    }

    @Bean
    public ClientVisibilityRefresher documentClientVisibilityRefresher(
        SearchService<DocumentPublicationIndex> searchService,
        DocumentRepository documentRepository,
        DocumentPublicationIndexRepository documentPublicationIndexRepository,
        DocumentPublicationService documentPublicationService,
        DocumentLookupService documentLookupService,
        PlatformTransactionManager transactionManager,
        ApplicationEventPublisher applicationEventPublisher) {
        return RepositoryClientVisibilityRefresher.<Document, DocumentPublicationIndex>builder()
            .indexName("document_publication")
            .indexClass(DocumentPublicationIndex.class)
            .organisationUnitFields(
                List.of("organisation_unit_ids", "organisation_unit_ids_specified",
                    "organisation_unit_ids_active", "organisation_unit_ids_year_of_publication"))
            .searchService(searchService)
            .entityRepository(documentRepository)
            .indexRepository(documentPublicationIndexRepository)
            .indexLookup(
                documentPublicationIndexRepository::findDocumentPublicationIndexByDatabaseId)
            .entityLookup(
                index -> Optional.of(documentLookupService.fastDocumentLookup(index)))
            .databaseIdExtractor(DocumentPublicationIndex::getDatabaseId)
            .scopeIndexer(documentPublicationService::indexInstitutionScope)
            .entityTypeExtractor(document -> document.getDocumentType().name())
            .transactionOperations(new TransactionTemplate(transactionManager))
            .applicationEventPublisher(applicationEventPublisher)
            .build();
    }
}
