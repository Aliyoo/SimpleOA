package com.example.simpleoa.dto;

import com.example.simpleoa.model.PersonnelStatus;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.text.SimpleDateFormat;
import java.util.Date;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 测试PersonnelStatusUpdateDTO的JSON序列化/反序列化
 */
class PersonnelStatusUpdateDTOTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void testDeserializeFromFrontendPayload() throws Exception {
        // 模拟前端发送的JSON
        String json = """
            {
                "personnelStatus": "RESIGNED",
                "changeReason": "个人原因",
                "resignationReason": "寻求更好的发展机会",
                "resignationDate": "2025-11-01"
            }
            """;

        PersonnelStatusUpdateDTO dto = objectMapper.readValue(json, PersonnelStatusUpdateDTO.class);

        assertNotNull(dto);
        assertEquals(PersonnelStatus.RESIGNED, dto.getStatus());
        assertEquals("个人原因", dto.getReason());
        assertEquals("寻求更好的发展机会", dto.getResignationReason());
        assertNotNull(dto.getResignationDate());
    }

    @Test
    void testDeserializeWithoutResignationInfo() throws Exception {
        // 非离职状态的JSON
        String json = """
            {
                "personnelStatus": "ACTIVE",
                "changeReason": "试用期结束转正"
            }
            """;

        PersonnelStatusUpdateDTO dto = objectMapper.readValue(json, PersonnelStatusUpdateDTO.class);

        assertNotNull(dto);
        assertEquals(PersonnelStatus.ACTIVE, dto.getStatus());
        assertEquals("试用期结束转正", dto.getReason());
        assertNull(dto.getResignationReason());
        assertNull(dto.getResignationDate());
    }

    @Test
    void testSerializeToJson() throws Exception {
        PersonnelStatusUpdateDTO dto = new PersonnelStatusUpdateDTO();
        dto.setStatus(PersonnelStatus.RESIGNED);
        dto.setReason("个人原因");
        dto.setResignationReason("寻求更好的发展机会");
        dto.setResignationDate(new SimpleDateFormat("yyyy-MM-dd").parse("2025-11-01"));

        String json = objectMapper.writeValueAsString(dto);

        assertTrue(json.contains("\"personnelStatus\":\"RESIGNED\""));
        assertTrue(json.contains("\"changeReason\":\"个人原因\""));
        assertTrue(json.contains("\"resignationReason\":\"寻求更好的发展机会\""));
    }
}
