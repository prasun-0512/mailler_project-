package com.example.bulkmailer;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;

@SpringBootTest
@AutoConfigureMockMvc
class CampaignControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void shouldCreateCampaignFromCsv() throws Exception {
        MockMultipartFile csv = new MockMultipartFile(
                "file",
                "contacts.csv",
                "text/csv",
                "email,name\nhello@example.com,Alex\nworld@example.com,Sam\n".getBytes()
        );

        mockMvc.perform(multipart("/api/campaigns")
                        .file(csv)
                        .param("subject", "Hello")
                        .param("message", "Welcome")
                        .param("fromName", "Growth Lab"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recipientCount").value(2));
    }
}
