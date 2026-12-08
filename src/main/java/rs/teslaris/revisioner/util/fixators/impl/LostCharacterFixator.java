package rs.teslaris.revisioner.util.fixators.impl;

import java.util.Objects;
import org.springframework.stereotype.Component;
import rs.teslaris.core.dto.document.DocumentDTO;
import rs.teslaris.core.dto.document.EventDTO;
import rs.teslaris.core.dto.document.PublicationSeriesDTO;
import rs.teslaris.core.dto.document.PublisherDTO;
import rs.teslaris.core.dto.funding.FundingDTO;
import rs.teslaris.core.dto.institution.OrganisationUnitDTO;
import rs.teslaris.core.dto.person.PersonNameDTO;
import rs.teslaris.core.dto.person.PersonSnapshotDTO;
import rs.teslaris.core.dto.project.ProjectDTO;
import rs.teslaris.core.revision.DataQualityFixator;
import rs.teslaris.revisioner.util.fixators.LostCharacterRules;

/**
 * Removes the "¿" runs a source left in place of characters it could not encode.
 */
@Component
public class LostCharacterFixator implements DataQualityFixator {

    @Override
    public String key() {
        return "lostCharacter";
    }

    @Override
    public String name() {
        return "Removal of characters the source could not encode (¿)";
    }

    @Override
    public void applyFix(DocumentDTO document) {
        LostCharacterRules.normalise(document.getTitle());
        LostCharacterRules.normalise(document.getSubTitle());
        LostCharacterRules.normalise(document.getDescription());
        LostCharacterRules.normalise(document.getKeywords());
        LostCharacterRules.normalise(document.getCity());
        LostCharacterRules.normalise(document.getEdition());
        LostCharacterRules.normalise(document.getGeoSpaceDescription());
        LostCharacterRules.normalise(document.getChronologicalSpaceDescription());
    }

    @Override
    public void applyFix(PersonSnapshotDTO person) {
        normaliseName(person.getPersonName());

        if (Objects.nonNull(person.getPersonOtherNames())) {
            person.getPersonOtherNames().forEach(this::normaliseName);
        }

        LostCharacterRules.normalise(person.getBiography());
        LostCharacterRules.normalise(person.getKeyword());

        var personalInfo = person.getPersonalInfo();

        if (Objects.nonNull(personalInfo)) {
            LostCharacterRules.normalise(personalInfo.getDisplayTitle());
            personalInfo.setPlaceOfBirth(
                LostCharacterRules.normalise(personalInfo.getPlaceOfBirth()));
        }
    }

    @Override
    public void applyFix(OrganisationUnitDTO organisationUnit) {
        LostCharacterRules.normalise(organisationUnit.getName());
        LostCharacterRules.normalise(organisationUnit.getNameAbbreviation());
        LostCharacterRules.normalise(organisationUnit.getDescription());
        LostCharacterRules.normalise(organisationUnit.getKeyword());
    }

    @Override
    public void applyFix(EventDTO event) {
        LostCharacterRules.normalise(event.getName());
        LostCharacterRules.normalise(event.getNameAbbreviation());
        LostCharacterRules.normalise(event.getDescription());
        LostCharacterRules.normalise(event.getKeywords());
        LostCharacterRules.normalise(event.getPlace());
        LostCharacterRules.normalise(event.getDisplayOrganizer());
    }

    @Override
    public void applyFix(PublicationSeriesDTO publicationSeries) {
        LostCharacterRules.normalise(publicationSeries.getTitle());
        LostCharacterRules.normalise(publicationSeries.getNameAbbreviation());
        LostCharacterRules.normalise(publicationSeries.getSubtitle());
    }

    @Override
    public void applyFix(ProjectDTO project) {
        LostCharacterRules.normalise(project.getName());
        LostCharacterRules.normalise(project.getNameAbbreviation());
        LostCharacterRules.normalise(project.getDescription());
        LostCharacterRules.normalise(project.getKeywords());
    }

    @Override
    public void applyFix(FundingDTO funding) {
        LostCharacterRules.normalise(funding.getName());
        LostCharacterRules.normalise(funding.getNameAbbreviation());
        LostCharacterRules.normalise(funding.getDescription());
        LostCharacterRules.normalise(funding.getKeywords());
        LostCharacterRules.normalise(funding.getDisplayCall());
        LostCharacterRules.normalise(funding.getDisplayProgram());
        LostCharacterRules.normalise(funding.getDisplayFunder());
    }

    @Override
    public void applyFix(PublisherDTO publisher) {
        LostCharacterRules.normalise(publisher.getName());
        LostCharacterRules.normalise(publisher.getPlace());
        LostCharacterRules.normalise(publisher.getState());
    }

    private void normaliseName(PersonNameDTO personName) {
        if (Objects.isNull(personName)) {
            return;
        }

        personName.setFirstname(LostCharacterRules.normalise(personName.getFirstname()));
        personName.setOtherName(LostCharacterRules.normalise(personName.getOtherName()));
        personName.setLastname(LostCharacterRules.normalise(personName.getLastname()));
    }
}
