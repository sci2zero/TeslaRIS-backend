package rs.teslaris.core.service.impl.person;

import java.util.Collection;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import rs.teslaris.core.annotation.Traceable;
import rs.teslaris.core.dto.person.PersonFieldVisibilityDTO;
import rs.teslaris.core.indexrepository.PersonIndexRepository;
import rs.teslaris.core.model.person.Person;
import rs.teslaris.core.model.person.PersonFieldVisibility;
import rs.teslaris.core.repository.person.PersonFieldVisibilityRepository;
import rs.teslaris.core.service.impl.JPAServiceImpl;
import rs.teslaris.core.service.interfaces.person.PersonFieldVisibilityService;
import rs.teslaris.core.service.interfaces.person.PersonService;

@Service
@RequiredArgsConstructor
@Traceable
public class PersonFieldVisibilityServiceImpl extends JPAServiceImpl<PersonFieldVisibility>
    implements PersonFieldVisibilityService {

    private final PersonFieldVisibilityRepository personFieldVisibilityRepository;

    private final PersonService personService;

    private final PersonIndexRepository personIndexRepository;


    @Override
    protected JpaRepository<PersonFieldVisibility, Integer> getEntityRepository() {
        return personFieldVisibilityRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public PersonFieldVisibilityDTO readPublicFieldConfiguration(Integer personId) {
        return toDTO(personFieldVisibilityRepository.getFieldVisibilityConfiguration(personId)
            .orElse(new PersonFieldVisibility()));
    }

    @Override
    @Transactional(readOnly = true)
    public Map<Integer, PersonFieldVisibilityDTO> readPublicFieldConfigurations(
        Collection<Integer> personIds) {
        if (Objects.isNull(personIds) || personIds.isEmpty()) {
            return Map.of();
        }

        // A person without a configuration hides every field.
        var configurations = new HashMap<Integer, PersonFieldVisibilityDTO>();
        var defaultConfiguration = toDTO(new PersonFieldVisibility());
        personIds.forEach(personId -> configurations.put(personId, defaultConfiguration));

        personFieldVisibilityRepository.findAllByPersonIdIn(personIds).forEach(configuration ->
            configurations.put(configuration.getPerson().getId(), toDTO(configuration)));

        return configurations;
    }

    private PersonFieldVisibilityDTO toDTO(PersonFieldVisibility configuration) {
        return new PersonFieldVisibilityDTO(
            configuration.getPhoneNumberVisible(),
            configuration.getContactEmailVisible(),
            configuration.getDateOfBirthVisible(),
            configuration.getSexVisible(),
            configuration.getBiographyVisible(),
            configuration.getBirthplaceVisible()
        );
    }

    @Override
    @Transactional
    public void savePublicFieldConfiguration(Integer personId,
                                             PersonFieldVisibilityDTO configuration) {
        var savedConfiguration =
            personFieldVisibilityRepository.getFieldVisibilityConfiguration(personId)
                .orElse(new PersonFieldVisibility());

        if (Objects.isNull(savedConfiguration.getPerson())) {
            savedConfiguration.setPerson(personService.findOne(personId));
        }

        savedConfiguration.setPhoneNumberVisible(configuration.phoneNumberVisible());
        savedConfiguration.setContactEmailVisible(configuration.contactEmailVisible());
        savedConfiguration.setDateOfBirthVisible(configuration.dateOfBirthVisible());
        savedConfiguration.setSexVisible(configuration.sexVisible());
        savedConfiguration.setBiographyVisible(configuration.biographyVisible());
        savedConfiguration.setBirthplaceVisible(configuration.birthplaceVisible());

        personFieldVisibilityRepository.save(savedConfiguration);
        personFieldVisibilityRepository.flush();

        personIndexRepository.findByDatabaseId(personId).ifPresent(personIndex -> {
            personIndex.setDisplayBirthdate(savedConfiguration.getDateOfBirthVisible());
            personIndex.setDisplayBiography(savedConfiguration.getBiographyVisible());
            personIndexRepository.save(personIndex);
        });

        markPersonChanged(savedConfiguration.getPerson());
    }

    // The configuration is a separate entity, so this makes the daily export take the person
    // again.
    private void markPersonChanged(Person person) {
        if (Objects.isNull(person)) {
            return;
        }

        person.setLastModification(new Date());
        personService.save(person);
    }
}
