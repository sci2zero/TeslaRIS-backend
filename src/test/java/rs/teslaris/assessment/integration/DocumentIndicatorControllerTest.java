package rs.teslaris.assessment.integration;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;
import rs.teslaris.assessment.dto.indicator.DocumentIndicatorDTO;
import rs.teslaris.core.dto.commontypes.FlexibleDateDTO;
import rs.teslaris.core.integration.BaseTest;

@SpringBootTest
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
public class DocumentIndicatorControllerTest extends BaseTest {

    @Autowired
    private ObjectMapper objectMapper;

    private DocumentIndicatorDTO getTestPayload() {
        var dto = new DocumentIndicatorDTO();
        dto.setNumericValue(12d);
        dto.setDateFrom(new FlexibleDateDTO(2023, 11, null, null));
        dto.setDateTo(new FlexibleDateDTO(2023, null, null, null));
        dto.setIndicatorId(1);
        dto.setDocumentId(5); // monograph

        return dto;
    }

    @Test
    public void testReadDocumentIndicatorsForDocument() throws Exception {
        mockMvc.perform(
            MockMvcRequestBuilders.get(
                    "http://localhost:8081/api/assessment/document-indicator/{documentId}", 4)
                .contentType(MediaType.APPLICATION_JSON)).andExpect(status().isOk());
    }

    @Test
    @Order(Integer.MAX_VALUE)
    @WithMockUser(username = "test.admin@test.com", password = "testAdmin")
    public void testCreateDocumentIndicator() throws Exception {
        String jwtToken = authenticateAdminAndGetToken();

        var documentIndicatorDTO = getTestPayload();

        String requestBody = objectMapper.writeValueAsString(documentIndicatorDTO);
        mockMvc.perform(
                MockMvcRequestBuilders.post(
                        "http://localhost:8081/api/assessment/document-indicator/{documentId}", 5)
                    .content(requestBody)
                    .contentType(MediaType.APPLICATION_JSON)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtToken)
                    .header("Idempotency-Key", "MOCK_KEY_DOCUMENT_INDICATOR"))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.numericValue").value("12.0"))
            .andExpect(jsonPath("$.dateFrom.year").value(2023))
            .andExpect(jsonPath("$.dateFrom.month").value(11))
            .andExpect(jsonPath("$.dateTo.year").value(2023));
    }

    @Test
    @WithMockUser(username = "test.admin@test.com", password = "testAdmin")
    public void testCreateDocumentIndicatorWithReversedRange() throws Exception {
        String jwtToken = authenticateAdminAndGetToken();

        var documentIndicatorDTO = getTestPayload();
        documentIndicatorDTO.setDateTo(new FlexibleDateDTO(2022, null, null, null));

        String requestBody = objectMapper.writeValueAsString(documentIndicatorDTO);
        mockMvc.perform(
                MockMvcRequestBuilders.post(
                        "http://localhost:8081/api/assessment/document-indicator/{documentId}", 5)
                    .content(requestBody)
                    .contentType(MediaType.APPLICATION_JSON)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtToken)
                    .header("Idempotency-Key", "MOCK_KEY_DOCUMENT_INDICATOR_REVERSED"))
            .andExpect(status().isBadRequest());
    }

    @Test
    @WithMockUser(username = "test.admin@test.com", password = "testAdmin")
    public void testUpdateDocumentIndicator() throws Exception {
        String jwtToken = authenticateAdminAndGetToken();

        var documentIndicatorDTO = getTestPayload();

        String requestBody = objectMapper.writeValueAsString(documentIndicatorDTO);
        mockMvc.perform(
                MockMvcRequestBuilders.put(
                        "http://localhost:8081/api/assessment/document-indicator/{documentId}/{entityIndicatorId}",
                        5, 1)
                    .content(requestBody).contentType(MediaType.APPLICATION_JSON)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwtToken))
            .andExpect(status().isNoContent());
    }
}
