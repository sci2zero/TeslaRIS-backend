package rs.teslaris.core.service.interfaces.person;

import java.util.Collection;
import java.util.Map;
import org.springframework.stereotype.Service;
import rs.teslaris.core.dto.person.PersonFieldVisibilityDTO;
import rs.teslaris.core.model.person.PersonFieldVisibility;
import rs.teslaris.core.service.interfaces.JPAService;

@Service
public interface PersonFieldVisibilityService extends JPAService<PersonFieldVisibility> {

    PersonFieldVisibilityDTO readPublicFieldConfiguration(Integer personId);

    Map<Integer, PersonFieldVisibilityDTO> readPublicFieldConfigurations(
        Collection<Integer> personIds);

    void savePublicFieldConfiguration(Integer personId, PersonFieldVisibilityDTO configuration);
}
