package rs.teslaris.revisioner.unit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import rs.teslaris.core.dto.commontypes.FlexibleDateDTO;
import rs.teslaris.core.dto.institution.OrganisationUnitsRelationResponseDTO;
import rs.teslaris.core.dto.person.PersonalInfoDTO;
import rs.teslaris.core.dto.person.PrizeResponseDTO;
import rs.teslaris.revisioner.util.ObjectMapperProvider;

class LegacyFlexibleDateDeserializerTest {

    private final ObjectMapper objectMapper = ObjectMapperProvider.provideObjectmapper();

    private FlexibleDateDTO read(String json) throws JsonProcessingException {
        return objectMapper.readValue(json, FlexibleDateDTO.class);
    }

    @ParameterizedTest
    @CsvSource(value = {
        "'\"2020-05-17\"', 2020, 5, 17",
        "'\"2020-05\"', 2020, 5, null",
        "'\"2020\"', 2020, null, null",
        "'\"2020-05-17T10:15:30\"', 2020, 5, 17",
        "'[2020,5,17]', 2020, 5, 17",
        "'{\"year\":2020,\"month\":5,\"day\":null,\"text\":null}', 2020, 5, null"
    }, nullValues = "null")
    void shouldReadLegacyAndCurrentFormats(String json, Integer year, Integer month, Integer day)
        throws JsonProcessingException {
        var date = read(json);

        assertEquals(new FlexibleDateDTO(year, month, day, null), date);
    }

    @Test
    void shouldReadNullAndBlankAsNoDate() throws JsonProcessingException {
        assertNull(read("null"));
        assertNull(read("\"\""));
    }

    @Test
    void shouldRejectMalformedString() {
        assertThrows(JsonProcessingException.class, () -> read("\"spring 2020\""));
    }

    @Test
    void shouldReadOldRevisionSnapshotIntoCurrentDTO() throws JsonProcessingException {
        var snapshot = "{\"id\":1,\"dateFrom\":\"2019-03-01\",\"dateTo\":null}";

        var dto = objectMapper.readValue(snapshot, OrganisationUnitsRelationResponseDTO.class);

        assertEquals(new FlexibleDateDTO(2019, 3, 1, null), dto.getDateFrom());
        assertNull(dto.getDateTo());
    }

    @Test
    void shouldReadRenamedBirthDateFromOldRevisionSnapshot() throws JsonProcessingException {
        var snapshot = "{\"localBirthDate\":\"1987-07-11\",\"placeOfBirth\":\"Novi Sad\"}";

        var dto = objectMapper.readValue(snapshot, PersonalInfoDTO.class);

        assertEquals(new FlexibleDateDTO(1987, 7, 11, null), dto.getBirthDate());
    }

    @Test
    void shouldReadCurrentBirthDateName() throws JsonProcessingException {
        var snapshot = "{\"birthDate\":{\"year\":1987}}";

        var dto = objectMapper.readValue(snapshot, PersonalInfoDTO.class);

        assertEquals(new FlexibleDateDTO(1987, null, null, null), dto.getBirthDate());
    }

    @Test
    void shouldReadRenamedPrizeDatesFromOldRevisionSnapshot() throws JsonProcessingException {
        var snapshot = "{\"id\":5,\"date\":\"2015-01-01\",\"endDate\":\"2016-06-30\"}";

        var dto = objectMapper.readValue(snapshot, PrizeResponseDTO.class);

        assertEquals(new FlexibleDateDTO(2015, 1, 1, null), dto.getDateFrom());
        assertEquals(new FlexibleDateDTO(2016, 6, 30, null), dto.getDateTo());
    }
}
