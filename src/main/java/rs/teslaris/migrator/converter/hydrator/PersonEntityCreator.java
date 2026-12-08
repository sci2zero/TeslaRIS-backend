package rs.teslaris.migrator.converter.hydrator;

import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import rs.teslaris.core.dto.person.ImportPersonDTO;
import rs.teslaris.core.dto.person.PersonFieldVisibilityDTO;
import rs.teslaris.core.model.commontypes.ApproveStatus;
import rs.teslaris.core.service.interfaces.person.PersonFieldVisibilityService;
import rs.teslaris.core.service.interfaces.person.PersonService;
import rs.teslaris.migrator.model.MigrationRun;
import rs.teslaris.migrator.pipeline.EntityCreator;

/**
 * Creates the person with every personal field public, indexing it only once that configuration
 * is saved, so the index shows the birthdate and biography as well.
 */
@Component
@RequiredArgsConstructor
public class PersonEntityCreator implements EntityCreator<ImportPersonDTO> {

    private static final PersonFieldVisibilityDTO ALL_FIELDS_VISIBLE =
        new PersonFieldVisibilityDTO(true, true, true, true, true, true);

    private final PersonService personService;

    private final PersonFieldVisibilityService personFieldVisibilityService;


    @Override
    @Transactional
    public Integer create(ImportPersonDTO dto, MigrationRun run) {
        var person = personService.importPersonWithBasicInfo(dto, false);

        if (Objects.isNull(person)) {
            return null;
        }

        personFieldVisibilityService.savePublicFieldConfiguration(person.getId(),
            ALL_FIELDS_VISIBLE);

        if (run.isPerformIndex() && ApproveStatus.APPROVED.equals(person.getApproveStatus())) {
            personService.indexPerson(personService.findOne(person.getId()));
        }

        return person.getId();
    }
}
