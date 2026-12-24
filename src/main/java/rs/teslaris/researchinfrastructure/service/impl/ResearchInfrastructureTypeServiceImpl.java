package rs.teslaris.researchinfrastructure.service.impl;

import jakarta.validation.ValidationException;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rs.teslaris.core.annotation.Traceable;
import rs.teslaris.core.service.impl.JPAServiceImpl;
import rs.teslaris.core.service.interfaces.commontypes.MultilingualContentService;
import rs.teslaris.core.util.exceptionhandling.exception.ReferenceConstraintException;
import rs.teslaris.core.util.exceptionhandling.exception.SelfRelationException;
import rs.teslaris.core.util.search.StringUtil;
import rs.teslaris.researchinfrastructure.converter.ResearchInfrastructureTypeConverter;
import rs.teslaris.researchinfrastructure.dto.ResearchInfrastructureTypeDTO;
import rs.teslaris.researchinfrastructure.dto.ResearchInfrastructureTypeNodeDTO;
import rs.teslaris.researchinfrastructure.dto.ResearchInfrastructureTypeResponseDTO;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructureKind;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructureType;
import rs.teslaris.researchinfrastructure.repository.ResearchInfrastructureRepository;
import rs.teslaris.researchinfrastructure.repository.ResearchInfrastructureSkillRepository;
import rs.teslaris.researchinfrastructure.repository.ResearchInfrastructureTypeRepository;
import rs.teslaris.researchinfrastructure.service.interfaces.ResearchInfrastructureTypeService;

@Service
@RequiredArgsConstructor
@Transactional
@Traceable
public class ResearchInfrastructureTypeServiceImpl
    extends JPAServiceImpl<ResearchInfrastructureType>
    implements ResearchInfrastructureTypeService {

    private final ResearchInfrastructureTypeRepository researchInfrastructureTypeRepository;

    private final ResearchInfrastructureRepository researchInfrastructureRepository;

    private final ResearchInfrastructureSkillRepository researchInfrastructureSkillRepository;

    private final MultilingualContentService multilingualContentService;


    @Override
    protected JpaRepository<ResearchInfrastructureType, Integer> getEntityRepository() {
        return researchInfrastructureTypeRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public Page<ResearchInfrastructureTypeResponseDTO> searchTypes(
        Pageable pageable, String searchExpression, String languageTag,
        ResearchInfrastructureKind kind) {
        if (searchExpression.equals("*")) {
            searchExpression = "";
        }

        return researchInfrastructureTypeRepository.searchTypes(
                StringUtil.performSimpleLatinPreprocessing(searchExpression), languageTag, kind,
                pageable)
            .map(ResearchInfrastructureTypeConverter::toResponseDTO);
    }

    @Override
    @Transactional(readOnly = true)
    public ResearchInfrastructureTypeResponseDTO readType(Integer typeId) {
        return ResearchInfrastructureTypeConverter.toResponseDTO(findOne(typeId));
    }

    @Override
    @Transactional(readOnly = true)
    public List<ResearchInfrastructureTypeNodeDTO> getChildTypes(
        Integer parentId, ResearchInfrastructureKind kind) {
        var types = Objects.isNull(parentId) || parentId == 0 ?
            researchInfrastructureTypeRepository.getTopLevelTypes(kind) :
            researchInfrastructureTypeRepository.getChildTypes(parentId);

        return types.stream()
            .map(ResearchInfrastructureTypeConverter::toNodeDTO)
            .toList();
    }

    @Override
    public ResearchInfrastructureType createType(ResearchInfrastructureTypeDTO typeDTO) {
        var type = new ResearchInfrastructureType();
        setCommonFields(type, typeDTO);
        return save(type);
    }

    @Override
    public void updateType(Integer typeId, ResearchInfrastructureTypeDTO typeDTO) {
        var type = findOne(typeId);
        setCommonFields(type, typeDTO);
        save(type);
    }

    @Override
    public void deleteType(Integer typeId) {
        if (researchInfrastructureTypeRepository.hasChildTypes(typeId)) {
            throw new ReferenceConstraintException("researchInfrastructureTypeHasChildrenMessage");
        }

        if (researchInfrastructureRepository.isTypeInUse(typeId) ||
            researchInfrastructureSkillRepository.existsByResearchInfrastructureTypeId(typeId)) {
            throw new ReferenceConstraintException("researchInfrastructureTypeInUseMessage");
        }

        delete(typeId);
    }

    private void setCommonFields(ResearchInfrastructureType type,
                                 ResearchInfrastructureTypeDTO typeDTO) {
        var code = typeDTO.getCode().trim();
        var schemeName = Objects.nonNull(typeDTO.getSchemeName()) &&
            !typeDTO.getSchemeName().isBlank() ? typeDTO.getSchemeName().trim() : null;
        if (researchInfrastructureTypeRepository.existsBySchemeNameAndCodeExcludingType(schemeName,
            code, type.getId())) {
            throw new ValidationException("researchInfrastructureTypeCodeTakenMessage");
        }

        var uri = Objects.nonNull(typeDTO.getUri()) ? typeDTO.getUri().trim() : null;
        if (Objects.nonNull(uri) && uri.isEmpty()) {
            uri = null;
        }
        if (Objects.nonNull(uri) && !isHttpUri(uri)) {
            throw new ValidationException("invalidUriError");
        }

        var superType = resolveSuperType(type, typeDTO);

        if (Objects.nonNull(type.getId()) &&
            researchInfrastructureTypeRepository.hasChildTypesOfOtherKind(type.getId(),
                typeDTO.getKind())) {
            throw new ValidationException("researchInfrastructureTypeChildKindMismatchMessage");
        }

        type.setCode(code);
        type.setName(multilingualContentService.getMultilingualContentAndSetDefaultsIfNonExistent(
            typeDTO.getName()));
        type.setDescription(
            multilingualContentService.getMultilingualContentAndSetDefaultsIfNonExistent(
                typeDTO.getDescription()));
        type.setSchemeName(schemeName);
        type.setUri(uri);
        type.setKind(typeDTO.getKind());
        type.setSuperResearchInfrastructureType(superType);

        var processedName = new StringBuilder();
        type.getName().forEach(name -> processedName.append(" ")
            .append(StringUtil.performSimpleLatinPreprocessing(name.getContent())));
        type.setProcessedName(processedName.toString());
    }

    private ResearchInfrastructureType resolveSuperType(ResearchInfrastructureType type,
                                                        ResearchInfrastructureTypeDTO typeDTO) {
        var superTypeId = typeDTO.getSuperResearchInfrastructureTypeId();
        if (Objects.isNull(superTypeId)) {
            return null;
        }

        if (superTypeId.equals(type.getId())) {
            throw new SelfRelationException("researchInfrastructureTypeSelfParentMessage");
        }

        var superType = findOne(superTypeId);

        if (!superType.getKind().equals(typeDTO.getKind())) {
            throw new ValidationException("researchInfrastructureTypeParentKindMismatchMessage");
        }

        if (Objects.nonNull(type.getId())) {
            var visited = new HashSet<Integer>();
            var ancestor = superType;
            while (Objects.nonNull(ancestor) && visited.add(ancestor.getId())) {
                if (ancestor.getId().equals(type.getId())) {
                    throw new ValidationException("researchInfrastructureTypeCycleMessage");
                }
                ancestor = ancestor.getSuperResearchInfrastructureType();
            }
        }

        return superType;
    }

    private boolean isHttpUri(String uri) {
        try {
            var parsed = new URI(uri);
            return Objects.nonNull(parsed.getHost()) &&
                ("http".equalsIgnoreCase(parsed.getScheme()) ||
                    "https".equalsIgnoreCase(parsed.getScheme()));
        } catch (URISyntaxException e) {
            return false;
        }
    }
}
