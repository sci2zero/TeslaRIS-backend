package rs.teslaris.core.service.impl.identifier;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rs.teslaris.core.annotation.Traceable;
import rs.teslaris.core.configuration.CachingConfiguration;
import rs.teslaris.core.converter.identifier.IdentifierConverter;
import rs.teslaris.core.dto.identifier.IdentifierDTO;
import rs.teslaris.core.dto.identifier.IdentifierResponseDTO;
import rs.teslaris.core.dto.identifier.NavigationIdentifierDTO;
import rs.teslaris.core.model.commontypes.AccessLevel;
import rs.teslaris.core.model.commontypes.ApplicableEntityType;
import rs.teslaris.core.model.commontypes.MultiLingualContent;
import rs.teslaris.core.model.identifier.Identifier;
import rs.teslaris.core.repository.identifier.IdentifierRepository;
import rs.teslaris.core.service.impl.JPAServiceImpl;
import rs.teslaris.core.service.interfaces.commontypes.LanguageTagService;
import rs.teslaris.core.service.interfaces.commontypes.MultilingualContentService;
import rs.teslaris.core.service.interfaces.identifier.IdentifierService;
import rs.teslaris.core.util.exceptionhandling.exception.IdentifierCodeInUseException;
import rs.teslaris.core.util.exceptionhandling.exception.IdentifierException;
import rs.teslaris.core.util.exceptionhandling.exception.IdentifierReferenceConstraintViolationException;
import rs.teslaris.core.util.language.LanguageAbbreviations;
import rs.teslaris.core.util.persistence.IdentifierUtil;
import rs.teslaris.core.util.search.CollectionOperations;
import rs.teslaris.core.util.search.StringUtil;

@Service
@RequiredArgsConstructor
@Traceable
@Slf4j
public class IdentifierServiceImpl extends JPAServiceImpl<Identifier> implements IdentifierService {

    private final IdentifierRepository identifierRepository;

    private final MultilingualContentService multilingualContentService;

    private final LanguageTagService languageTagService;

    private final CacheManager cacheManager;


    @Override
    protected JpaRepository<Identifier, Integer> getEntityRepository() {
        return identifierRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public Page<IdentifierResponseDTO> readAllIdentifiers(Pageable pageable, String language) {
        return identifierRepository.readAll(language, pageable).map(IdentifierConverter::toDTO);
    }

    @Override
    @Transactional(readOnly = true)
    public List<IdentifierResponseDTO> getIdentifiersApplicableToEntity(
        List<ApplicableEntityType> applicableEntityTypes) {
        if (!applicableEntityTypes.isEmpty() &&
            !applicableEntityTypes.contains(ApplicableEntityType.ALL)) {
            applicableEntityTypes.add(ApplicableEntityType.ALL);
        }

        return identifierRepository.getIdentifiersApplicableToEntity(applicableEntityTypes).stream()
            .map(IdentifierConverter::toDTO).collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public IdentifierResponseDTO readIdentifierById(
        Integer identifierId) {
        return IdentifierConverter.toDTO(findOne(identifierId));
    }

    @Override
    public AccessLevel readIdentifierAccessLevel(Integer identifierId) {
        return findOne(identifierId).getAccessLevel();
    }

    /**
     * A cached identifier is detached, which is safe only while nothing mutates a resolved one and
     * {@code EntityIdentifier.identifier} declares no cascade.
     */
    @Override
    @Cacheable(cacheNames = CachingConfiguration.IDENTIFIERS_CACHE, key = "#code",
        condition = "#code != null", unless = "#result == null")
    public Identifier getIdentifierByCode(String code) {
        return identifierRepository.findByCode(code);
    }

    @Override
    @Transactional
    @CacheEvict(cacheNames = CachingConfiguration.IDENTIFIERS_CACHE, allEntries = true)
    public Identifier createIdentifier(IdentifierDTO identifier) {
        var newIdentifier = new Identifier();

        setCommonFields(newIdentifier, identifier);

        return save(newIdentifier);
    }

    // A missing identifier is created, because the push knows every value of it.
    @Override
    @Transactional
    public Identifier getOrCreateNavigationIdentifier(
        NavigationIdentifierDTO navigationIdentifier) {
        var existingIdentifier = identifierRepository.findByCode(navigationIdentifier.code());

        if (Objects.nonNull(existingIdentifier)) {
            validateNavigationIdentifier(existingIdentifier, navigationIdentifier);
            return alignNavigationIdentifier(existingIdentifier, navigationIdentifier);
        }

        log.warn("Identifier '{}' does not exist, creating it.", navigationIdentifier.code());

        var english = languageTagService.findLanguageTagByValue(LanguageAbbreviations.ENGLISH);
        if (Objects.isNull(english.getId())) {
            throw new IdentifierException("Language tag '" + LanguageAbbreviations.ENGLISH +
                "' does not exist, therefore identifier '" + navigationIdentifier.code() +
                "' cannot be created.");
        }

        var identifier = new Identifier();
        identifier.setCode(navigationIdentifier.code());
        identifier.setTitle(
            new HashSet<>(Set.of(new MultiLingualContent(english, navigationIdentifier.title(),
                1))));
        identifier.setAccessLevel(AccessLevel.OPEN);
        identifier.setApplicableTypes(new HashSet<>(navigationIdentifier.applicableTypes()));
        identifier.setUrlTemplate(navigationIdentifier.urlTemplate());
        identifier.setRegularExpression(
            IdentifierUtil.prefixedValuePattern(navigationIdentifier.code()));
        identifier.setFeatured(true);
        identifier.setValuePrefixedWithCode(true);
        identifier.setValueHidden(true);

        var savedIdentifier = save(identifier);
        evictIdentifiers();

        return savedIdentifier;
    }

    // The configuration of the target is the source of the URL template.
    private Identifier alignNavigationIdentifier(Identifier identifier,
                                                 NavigationIdentifierDTO navigationIdentifier) {
        if (navigationIdentifier.urlTemplate().equals(identifier.getUrlTemplate())) {
            return identifier;
        }

        log.warn("Identifier '{}' has the URL template '{}', changing it to '{}'.",
            identifier.getCode(), identifier.getUrlTemplate(),
            navigationIdentifier.urlTemplate());

        identifier.setUrlTemplate(navigationIdentifier.urlTemplate());
        var savedIdentifier = save(identifier);
        evictIdentifiers();

        return savedIdentifier;
    }

    private void validateNavigationIdentifier(Identifier identifier,
                                              NavigationIdentifierDTO navigationIdentifier) {
        if (!Boolean.TRUE.equals(identifier.getValuePrefixedWithCode())) {
            throw new IdentifierException("Identifier '" + identifier.getCode() +
                "' has to prefix its values with its code.");
        }

        if (AccessLevel.OPEN != identifier.getAccessLevel()) {
            throw new IdentifierException("Identifier '" + identifier.getCode() +
                "' has to be open, otherwise the landing page hides it.");
        }

        var applicableTypes = Objects.requireNonNullElse(identifier.getApplicableTypes(),
            Set.<ApplicableEntityType>of());
        if (!applicableTypes.contains(ApplicableEntityType.ALL) &&
            !applicableTypes.containsAll(navigationIdentifier.applicableTypes())) {
            throw new IdentifierException("Identifier '" + identifier.getCode() +
                "' has to be applicable to " + navigationIdentifier.applicableTypes() +
                ", but it is applicable to " + applicableTypes + ".");
        }

        var sampleValue = IdentifierUtil.prefixedValueSample(identifier.getCode());
        if (StringUtil.valueExists(identifier.getRegularExpression()) &&
            !sampleValue.matches(identifier.getRegularExpression())) {
            throw new IdentifierException("The format check of identifier '" +
                identifier.getCode() + "' refuses the value '" + sampleValue + "'.");
        }
    }

    private void evictIdentifiers() {
        var cache = cacheManager.getCache(CachingConfiguration.IDENTIFIERS_CACHE);
        if (Objects.nonNull(cache)) {
            cache.clear();
        }
    }

    @Override
    @Transactional
    @CacheEvict(cacheNames = CachingConfiguration.IDENTIFIERS_CACHE, allEntries = true)
    public void updateIdentifier(Integer identifierId, IdentifierDTO identifier) {
        var identifierToUpdate = findOne(identifierId);

        setCommonFields(identifierToUpdate, identifier);

        save(identifierToUpdate);
    }

    private void setCommonFields(Identifier identifier, IdentifierDTO identifierDTO) {
        if (identifierRepository.identifierCodeInUse(identifierDTO.code(), identifier.getId())) {
            throw new IdentifierCodeInUseException(
                "Identifier code " + identifierDTO.code() + " is allready in use.");
        }

        identifier.setCode(identifierDTO.code());

        if (CollectionOperations.containsValues(identifierDTO.applicableTypes())) {
            identifier.setApplicableTypes(new HashSet<>(identifierDTO.applicableTypes()));
        } else {
            identifier.setApplicableTypes(new HashSet<>(List.of(ApplicableEntityType.ALL)));
        }

        identifier.setTitle(
            multilingualContentService.getMultilingualContentAndSetDefaultsIfNonExistent(
                identifierDTO.title()));
        identifier.setDescription(
            multilingualContentService.getMultilingualContentAndSetDefaultsIfNonExistent(
                identifierDTO.description()));
        identifier.setAccessLevel(identifierDTO.identifierAccessLevel());

        identifier.setRegularExpression(
            Objects.requireNonNullElse(identifierDTO.regularExpression(), ""));
        IdentifierUtil.validateUrlTemplate(identifierDTO.urlTemplate());
        identifier.setUrlTemplate(
            Objects.requireNonNullElse(identifierDTO.urlTemplate(), ""));
        identifier.setFeatured(Objects.requireNonNullElse(identifierDTO.featured(), false));
        identifier.setValuePrefixedWithCode(
            Objects.requireNonNullElse(identifierDTO.valuePrefixedWithCode(), false));
        identifier.setValueHidden(
            Objects.requireNonNullElse(identifierDTO.valueHidden(), false));
    }

    @Override
    @Transactional
    @CacheEvict(cacheNames = CachingConfiguration.IDENTIFIERS_CACHE, allEntries = true)
    public void deleteIdentifier(Integer identifierId) {
        if (identifierRepository.isInUse(identifierId)) {
            throw new IdentifierReferenceConstraintViolationException("identifierInUseMessage");
        }

        delete(identifierId);
    }
}
