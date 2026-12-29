package rs.teslaris.researchinfrastructure.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Set;
import org.junit.jupiter.api.Test;
import rs.teslaris.core.dto.commontypes.FlexibleDateDTO;
import rs.teslaris.core.model.commontypes.FlexibleDate;
import rs.teslaris.core.model.commontypes.LanguageTag;
import rs.teslaris.core.model.commontypes.MultiLingualContent;
import rs.teslaris.core.model.document.DocumentFile;
import rs.teslaris.core.model.institution.OrganisationUnit;
import rs.teslaris.core.model.person.Person;
import rs.teslaris.core.model.person.PersonName;
import rs.teslaris.core.model.person.PersonNameType;
import rs.teslaris.researchinfrastructure.converter.OrganisationUnitResearchInfrastructureContributionConverter;
import rs.teslaris.researchinfrastructure.model.OrganisationUnitResearchInfrastructureContribution;
import rs.teslaris.researchinfrastructure.model.OrganisationUnitResearchInfrastructureContributionType;

public class OrganisationUnitResearchInfrastructureContributionConverterTest {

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
    void shouldConvertOrganisationUnitResearchInfrastructureContributionToDTO() {
        // given
        var organisationUnit = new OrganisationUnit();
        organisationUnit.setId(1);
        organisationUnit.setName(Set.of(content("Faculty of Technical Sciences")));

        var contactPerson = new Person();
        contactPerson.setId(5);
        contactPerson.setName(
            new PersonName("Ivan", "", "Mrsulja", null, null, PersonNameType.DISPLAY_NAME));

        var proof = new DocumentFile();
        proof.setId(7);
        proof.setFilename("ownership.pdf");

        var contribution = new OrganisationUnitResearchInfrastructureContribution();
        contribution.setId(2);
        contribution.setOrganisationUnit(organisationUnit);
        contribution.setContactPerson(contactPerson);
        contribution.setContributionType(
            OrganisationUnitResearchInfrastructureContributionType.OWNER);
        contribution.setContributionDescription(Set.of(content("Legal owner")));
        contribution.setOrderNumber(1);
        contribution.setDateFrom(new FlexibleDate(2016, 1, 1));
        contribution.setDateTo(new FlexibleDate(2018, 12, 31));
        contribution.setUris(Set.of("https://example.org/owner"));
        contribution.setMainContributor(true);
        contribution.setFavorite(false);
        contribution.setProofs(Set.of(proof));

        // when
        var dto = OrganisationUnitResearchInfrastructureContributionConverter.toDTO(contribution);

        // then
        assertEquals(2, dto.getId());
        assertEquals(1, dto.getOrganisationUnitId());
        assertEquals("Faculty of Technical Sciences",
            dto.getOrganisationUnitName().getFirst().getContent());
        assertEquals(OrganisationUnitResearchInfrastructureContributionType.OWNER,
            dto.getContributionType());
        assertEquals("Legal owner", dto.getContributionDescription().getFirst().getContent());
        assertEquals(1, dto.getOrderNumber());
        assertEquals(new FlexibleDateDTO(2016, 1, 1, null), dto.getDateFrom());
        assertEquals(new FlexibleDateDTO(2018, 12, 31, null), dto.getDateTo());
        assertEquals(Set.of("https://example.org/owner"), dto.getUris());
        assertTrue(dto.getIsMainContributor());
        assertFalse(dto.getFavorite());
        assertEquals(5, dto.getContactPersonId());
        assertEquals("Mrsulja", dto.getContactPersonName().getLastname());
        assertEquals(7, dto.getProofs().getFirst().getId());
    }

    @Test
    void shouldConvertExternalOrganisationWithoutContactPersonOrDates() {
        // given
        var contribution = new OrganisationUnitResearchInfrastructureContribution();
        contribution.setDisplayOrganisationUnit(Set.of(content("External Lab")));
        contribution.setContributionType(
            OrganisationUnitResearchInfrastructureContributionType.HOST);
        contribution.setOrderNumber(2);

        // when
        var dto = OrganisationUnitResearchInfrastructureContributionConverter.toDTO(contribution);

        // then
        assertNull(dto.getOrganisationUnitId());
        assertTrue(dto.getOrganisationUnitName().isEmpty());
        assertEquals("External Lab", dto.getDisplayOrganisationUnit().getFirst().getContent());
        assertEquals(OrganisationUnitResearchInfrastructureContributionType.HOST,
            dto.getContributionType());
        assertNull(dto.getContactPersonId());
        assertNull(dto.getContactPersonName());
        assertNull(dto.getDateFrom());
        assertNull(dto.getDateTo());
        assertTrue(dto.getProofs().isEmpty());
    }
}
