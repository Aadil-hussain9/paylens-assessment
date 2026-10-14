package com.incubyte.paylens.assistant.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import com.incubyte.paylens.assistant.service.AssistantService;
import com.incubyte.paylens.assistant.web.dto.AssistantContext;
import com.incubyte.paylens.assistant.web.dto.AssistantResponse;
import com.incubyte.paylens.common.GlobalExceptionHandler;

@ExtendWith(MockitoExtension.class)
class AssistantControllerTest {

    @Mock
    private AssistantService assistantService;

    @InjectMocks
    private AssistantController controller;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void shouldReturnAssistantAnswer() throws Exception {
        AssistantContext context = new AssistantContext(10, "Engineering", "India", "Average Salary", "USD", "2026-01-15T10:00:00Z");
        when(assistantService.handleQuery(any()))
                .thenReturn(new AssistantResponse("The average salary in Engineering (India) is $100,000.", context, "/analytics", "success", null));

        mockMvc.perform(post("/api/assistant/query")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\":\"What is the average engineering salary in India?\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("success"))
                .andExpect(jsonPath("$.answer").value("The average salary in Engineering (India) is $100,000."))
                .andExpect(jsonPath("$.context.department").value("Engineering"))
                .andExpect(jsonPath("$.context.reportingCurrency").value("USD"))
                .andExpect(jsonPath("$.relatedAnalyticsLink").value("/analytics"));
    }

    @Test
    void shouldRejectBlankQuestionWithValidationError() throws Exception {
        mockMvc.perform(post("/api/assistant/query")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"question\":\"   \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
                .andExpect(jsonPath("$.details[0]").value("question: question must not be blank"));

        verify(assistantService, never()).handleQuery(any());
    }

    @Test
    void shouldRejectMalformedJson() throws Exception {
        mockMvc.perform(post("/api/assistant/query")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{not json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
    }
}

