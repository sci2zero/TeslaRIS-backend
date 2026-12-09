package rs.teslaris.researchinfrastructure.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import rs.teslaris.core.model.commontypes.ApproveStatus;
import rs.teslaris.core.model.commontypes.FlexibleDate;
import rs.teslaris.core.model.commontypes.GeoLocation;
import rs.teslaris.core.model.commontypes.LanguageTag;
import rs.teslaris.core.model.commontypes.MultiLingualContent;
import rs.teslaris.researchinfrastructure.converter.ResearchInfrastructureConverter;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructure;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructureKind;
import rs.teslaris.researchinfrastructure.model.ResearchInfrastructureType;

public class ResearchInfrastructureConverterTest {

    @Test
    void shouldConvertResearchInfrastructureToResponseDTO() {
        var language = new LanguageTag();
        language.setLanguageTag("EN");

        var name = new MultiLingualContent();
        name.setLanguage(language);
        name.setContent("Test microscope");
        name.setPriority(1);

        var type = new ResearchInfrastructureType();
        type.setId(7);
        type.setName(Set.of(name));

        var researchInfrastructure = new ResearchInfrastructure();
        researchInfrastructure.setId(1);
        researchInfrastructure.setName(Set.of(name));
        researchInfrastructure.setKind(ResearchInfrastructureKind.EQUIPMENT);
        researchInfrastructure.setApproveStatus(ApproveStatus.APPROVED);
        researchInfrastructure.setTypes(Set.of(type));
        researchInfrastructure.setLocations(Set.of(new GeoLocation(19.8, 45.2, "Test street 1")));
        researchInfrastructure.setModelName("Model X");
        researchInfrastructure.setDateCommissioned(new FlexibleDate(2020, 5));

        var dto = ResearchInfrastructureConverter.toResponseDTO(researchInfrastructure);

        assertEquals(1, dto.getId());
        assertEquals("Test microscope", dto.getName().getFirst().getContent());
        assertEquals(ResearchInfrastructureKind.EQUIPMENT, dto.getKind());
        assertEquals(ApproveStatus.APPROVED, dto.getApproveStatus());
        assertEquals(Set.of(7), dto.getTypeIds());
        assertEquals(7, dto.getTypes().getFirst().getId());
        assertEquals("Test street 1", dto.getLocations().getFirst().getAddress());
        assertEquals("Model X", dto.getModelName());
        assertEquals(2020, dto.getDateCommissioned().year());
        assertEquals(5, dto.getDateCommissioned().month());
        assertNull(dto.getDateDecommissioned());
        assertEquals(List.of(), dto.getFiles());
    }
}
