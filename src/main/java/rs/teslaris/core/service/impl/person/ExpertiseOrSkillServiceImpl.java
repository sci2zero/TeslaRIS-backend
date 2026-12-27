package rs.teslaris.core.service.impl.person;

import java.util.HashSet;
import java.util.Objects;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rs.teslaris.core.annotation.Traceable;
import rs.teslaris.core.converter.document.DocumentFileConverter;
import rs.teslaris.core.converter.person.ExpertiseOrSkillConverter;
import rs.teslaris.core.dto.document.DocumentFileDTO;
import rs.teslaris.core.dto.document.DocumentFileResponseDTO;
import rs.teslaris.core.dto.person.ExpertiseOrSkillDTO;
import rs.teslaris.core.dto.person.ExpertiseOrSkillResponseDTO;
import rs.teslaris.core.model.commontypes.SdgClassificationTarget;
import rs.teslaris.core.model.person.ExpertiseOrSkill;
import rs.teslaris.core.model.person.Person;
import rs.teslaris.core.repository.person.ExpertiseOrSkillRepository;
import rs.teslaris.core.sdg.SdgClassificationText;
import rs.teslaris.core.sdg.SdgTextBuilders;
import rs.teslaris.core.sdg.SdgTextChanges;
import rs.teslaris.core.service.impl.JPAServiceImpl;
import rs.teslaris.core.service.interfaces.commontypes.MultilingualContentService;
import rs.teslaris.core.service.interfaces.commontypes.ResearchAreaService;
import rs.teslaris.core.service.interfaces.document.DocumentFileService;
import rs.teslaris.core.service.interfaces.person.ExpertiseOrSkillService;
import rs.teslaris.core.service.interfaces.person.PersonService;
import rs.teslaris.core.util.exceptionhandling.exception.ExpertiseOrSkillAlreadyExistsException;

@Service
@RequiredArgsConstructor
@Transactional
@Traceable
public class ExpertiseOrSkillServiceImpl extends JPAServiceImpl<ExpertiseOrSkill>
    implements ExpertiseOrSkillService {

    private final ExpertiseOrSkillRepository expertiseOrSkillRepository;

    private final PersonService personService;

    private final MultilingualContentService multilingualContentService;

    private final DocumentFileService documentFileService;

    private final ResearchAreaService researchAreaService;

    private final ApplicationEventPublisher applicationEventPublisher;


    @Override
    protected JpaRepository<ExpertiseOrSkill, Integer> getEntityRepository() {
        return expertiseOrSkillRepository;
    }

    @Override
    public ExpertiseOrSkillResponseDTO addExpertiseOrSkill(Integer personId,
                                                           ExpertiseOrSkillDTO dto) {
        var person = personService.findOne(personId);
        var sdgTextBefore = SdgTextBuilders.forPerson(person);
        var newExpertiseOrSkill = new ExpertiseOrSkill();

        assertExpertiseOrSkillIsNotADuplicate(personId, dto);

        setCommonFields(newExpertiseOrSkill, dto);
        newExpertiseOrSkill.setPerson(person);
        var savedExpertiseOrSkill = expertiseOrSkillRepository.save(newExpertiseOrSkill);

        person.getExpertisesAndSkills().add(newExpertiseOrSkill);
        notifyPersonSdgText(person, sdgTextBefore);

        return ExpertiseOrSkillConverter.toDTO(savedExpertiseOrSkill);
    }

    @Override
    public ExpertiseOrSkillResponseDTO updateExpertiseOrSkill(Integer expertiseOrSkillId,
                                                              ExpertiseOrSkillDTO dto) {
        var expertiseOrSkill = findOne(expertiseOrSkillId);
        var person = expertiseOrSkill.getPerson();
        var sdgTextBefore = Objects.nonNull(person) ? SdgTextBuilders.forPerson(person) : null;

        setCommonFields(expertiseOrSkill, dto);

        var savedExpertiseOrSkill = expertiseOrSkillRepository.save(expertiseOrSkill);

        if (Objects.nonNull(person)) {
            notifyPersonSdgText(person, sdgTextBefore);
        }

        return ExpertiseOrSkillConverter.toDTO(savedExpertiseOrSkill);
    }

    @Override
    public void deleteExpertiseOrSkill(Integer expertiseOrSkillId, Integer personId) {
        var person = personService.findOne(personId);
        var sdgTextBefore = SdgTextBuilders.forPerson(person);

        person.setExpertisesAndSkills(person.getExpertisesAndSkills().stream().filter(
                expertiseOrSkill -> !Objects.equals(expertiseOrSkill.getId(), expertiseOrSkillId))
            .collect(Collectors.toSet()));
        delete(expertiseOrSkillId);

        notifyPersonSdgText(person, sdgTextBefore);
    }

    private void notifyPersonSdgText(Person person, SdgClassificationText before) {
        SdgTextChanges.onSave(applicationEventPublisher, SdgClassificationTarget.PERSON, person,
            before, SdgTextBuilders.forPerson(person));
    }

    @Override
    public DocumentFileResponseDTO addProof(Integer expertiseOrSkillId,
                                            DocumentFileDTO proof) {
        var expertiseOrSkill = findOne(expertiseOrSkillId);
        var documentFile =
            documentFileService.saveNewPersonalDocument(proof, false, expertiseOrSkill.getPerson());
        expertiseOrSkill.getProofs().add(documentFile);
        save(expertiseOrSkill);

        return DocumentFileConverter.toDTO(documentFile);
    }

    @Override
    public DocumentFileResponseDTO updateProof(DocumentFileDTO updatedProof) {
        return documentFileService.editDocumentFile(updatedProof, false);
    }

    @Override
    public void deleteProof(Integer proofId, Integer expertiseOrSkillId) {
        var expertiseOrSkill = findOne(expertiseOrSkillId);
        var documentFile = documentFileService.findDocumentFileById(proofId);

        expertiseOrSkill.setProofs(expertiseOrSkill.getProofs().stream()
            .filter(proof -> !Objects.equals(proof.getId(), proofId)).collect(
                Collectors.toSet()));
        save(expertiseOrSkill);

        documentFileService.deleteDocumentFile(documentFile.getServerFilename());
    }

    private void assertExpertiseOrSkillIsNotADuplicate(Integer personId,
                                                       ExpertiseOrSkillDTO dto) {
        if (Objects.isNull(dto.getName())) {
            return;
        }

        var names = dto.getName().stream()
            .map(name -> name.getContent().trim().toLowerCase())
            .filter(name -> !name.isEmpty())
            .collect(Collectors.toSet());

        if (names.isEmpty()) {
            return;
        }

        if (expertiseOrSkillRepository.existsForPersonWithName(personId, names)) {
            throw new ExpertiseOrSkillAlreadyExistsException(
                "expertiseOrSkillAlreadyExistsMessage");
        }
    }

    private void setCommonFields(ExpertiseOrSkill expertiseOrSkill, ExpertiseOrSkillDTO dto) {
        expertiseOrSkill.setName(multilingualContentService.getMultilingualContent(dto.getName()));
        expertiseOrSkill.setDescription(
            multilingualContentService.getMultilingualContent(dto.getDescription()));
        expertiseOrSkill.setKeywords(
            multilingualContentService.getMultilingualContent(dto.getKeywords()));
        expertiseOrSkill.setFavorite(Objects.requireNonNullElse(dto.getFavorite(), false));

        var researchAreas =
            researchAreaService.getResearchAreasByIds(dto.getResearchAreasId().stream().toList());
        expertiseOrSkill.setResearchAreas(new HashSet<>(researchAreas));
    }
}
