package rs.teslaris.researchinfrastructure.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import rs.teslaris.core.dto.commontypes.FlexibleDateDTO;
import rs.teslaris.core.model.commontypes.FlexibleDate;
import rs.teslaris.core.model.commontypes.LanguageTag;
import rs.teslaris.core.model.commontypes.MultiLingualContent;
import rs.teslaris.core.model.commontypes.ResearchArea;
import rs.teslaris.core.model.document.AffiliationStatement;
import rs.teslaris.core.model.institution.OrganisationUnit;
import rs.teslaris.core.model.person.Person;
import rs.teslaris.core.model.person.PersonName;
import rs.teslaris.core.model.person.PersonNameType;
import rs.teslaris.researchinfrastructure.converter.PersonResearchInfrastructureContributionConverter;
import rs.teslaris.researchinfrastructure.model.PersonResearchInfrastructureContribution;
import rs.teslaris.researchinfrastructure.model.PersonResearchInfrastructureContributionType;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructure;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructureKind;

public class PersonResearchInfrastructureContributionConverterTest {

    private static MultiLingualContent content(String text) {
        var language = new LanguageTag();
        language.setLanguageTag("EN");

        var multilingualContent = new MultiLingualContent();
        multilingualContent.setLanguage(language);
        multilingualContent.setContent(text);
        multilingualContent.setPriority(1);
        return multilingualContent;
    }

    @Test
    void shouldConvertPersonResearchInfrastructureContributionToDTO() {
        // given
        var person = new Person();
        person.setId(5);

        var institution = new OrganisationUnit();
        institution.setId(3);
        institution.setName(Set.of(content("Faculty of Technical Sciences")));

        var researchArea = new ResearchArea();
        researchArea.setId(9);
        researchArea.setName(Set.of(content("Computer science")));

        var affiliation = new AffiliationStatement();
        affiliation.setDisplayAffiliationStatement(Set.of(content("FTN, Novi Sad")));
        affiliation.setDisplayPersonName(
            new PersonName("Ivan", "", "Mrsulja", null, null, PersonNameType.CITATION_NAME));

        var researchInfrastructure = new ResearchInfrastructure();
        researchInfrastructure.setId(7);
        researchInfrastructure.setName(Set.of(content("Electron microscope")));
        researchInfrastructure.setKind(ResearchInfrastructureKind.EQUIPMENT);

        var contribution = new PersonResearchInfrastructureContribution();
        contribution.setId(1);
        contribution.setPerson(person);
        contribution.setResearchInfrastructure(researchInfrastructure);
        contribution.setOrderNumber(2);
        contribution.setContributionDescription(Set.of(content("Runs the microscope")));
        contribution.setAffiliationStatement(affiliation);
        contribution.setInstitutions(Set.of(institution));
        contribution.setResearchAreas(Set.of(researchArea));
        contribution.setContributionType(PersonResearchInfrastructureContributionType.OPERATOR);
        contribution.setDateFrom(new FlexibleDate(2016, 1, 1));
        contribution.setDateTo(new FlexibleDate(2018, 12, 31));
        contribution.setUris(Set.of("https://example.org/operator"));
        contribution.setIsMainContributor(true);
        contribution.setIsInvitedContributor(false);

        // when
        var dto = PersonResearchInfrastructureContributionConverter.toDTO(contribution);

        // then
        assertEquals(1, dto.getId());
        assertEquals(5, dto.getPersonId());
        assertEquals(2, dto.getOrderNumber());
        assertEquals(PersonResearchInfrastructureContributionType.OPERATOR,
            dto.getContributionType());
        assertEquals("Runs the microscope", dto.getContributionDescription().getFirst()
            .getContent());
        assertEquals("FTN, Novi Sad", dto.getDisplayAffiliationStatement().getFirst()
            .getContent());
        assertEquals("Mrsulja", dto.getPersonName().getLastname());
        assertEquals(List.of(3), dto.getInstitutionIds());
        assertEquals(Set.of(9), dto.getResearchAreasId());
        assertEquals(new FlexibleDateDTO(2016, 1, 1, null), dto.getDateFrom());
        assertEquals(new FlexibleDateDTO(2018, 12, 31, null), dto.getDateTo());
        assertEquals(Set.of("https://example.org/operator"), dto.getUris());
        assertTrue(dto.getIsMainContributor());
        assertFalse(dto.getIsInvitedContributor());
        assertEquals(7, dto.getResearchInfrastructureId());
        assertEquals("Electron microscope", dto.getResearchInfrastructureName().getFirst()
            .getContent());
        assertEquals(ResearchInfrastructureKind.EQUIPMENT, dto.getResearchInfrastructureKind());
    }

    @Test
    void shouldConvertExternalContributorWithoutPersonOrDates() {
        // given
        var affiliation = new AffiliationStatement();
        affiliation.setDisplayPersonName(
            new PersonName("Ana", "", "Anic", null, null, PersonNameType.CITATION_NAME));

        var contribution = new PersonResearchInfrastructureContribution();
        contribution.setOrderNumber(1);
        contribution.setAffiliationStatement(affiliation);
        contribution.setContributionType(PersonResearchInfrastructureContributionType.USER);

        // when
        var dto = PersonResearchInfrastructureContributionConverter.toDTO(contribution);

        // then
        assertNull(dto.getPersonId());
        assertEquals("Anic", dto.getPersonName().getLastname());
        assertEquals(PersonResearchInfrastructureContributionType.USER,
            dto.getContributionType());
        assertNull(dto.getDateFrom());
        assertNull(dto.getDateTo());
        assertTrue(dto.getInstitutionIds().isEmpty());
        assertNull(dto.getResearchInfrastructureId());
        assertTrue(dto.getResearchInfrastructureName().isEmpty());
    }
}
