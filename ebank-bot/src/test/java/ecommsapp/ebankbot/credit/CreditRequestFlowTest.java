package ecommsapp.ebankbot.credit;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.ai.tool.definition.ToolDefinition;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.*;

class CreditRequestFlowTest {

    private final ToolCallback tool = mock(ToolCallback.class);
    private final CreditRequestFlow flow = new CreditRequestFlow(
            ToolCallbackProvider.from(tool), new ObjectMapper());

    private void stubTool() {
        ToolDefinition definition = mock(ToolDefinition.class);
        when(definition.name()).thenReturn("credit_" + CreditRequestFlow.MCP_TOOL_NAME);
        when(tool.getToolDefinition()).thenReturn(definition);
    }

    @Test
    void noMcpCallBeforeExplicitConfirmation() {
        stubTool();

        assertTrue(flow.handle(1L, "/credit").isPresent());
        assertTrue(flow.handle(1L, "15000").isPresent());
        assertTrue(flow.handle(1L, "24").isPresent());
        verify(tool, never()).call(anyString());

        Optional<String> cancelled = flow.handle(1L, "non");
        assertTrue(cancelled.orElseThrow().contains("aucune demande"));
        verify(tool, never()).call(anyString());

        // the conversation is over: further messages are not treated as a credit flow
        assertTrue(flow.handle(1L, "oui").isEmpty());
        verify(tool, never()).call(anyString());
    }

    @Test
    void confirmationCallsMcpToolAndReturnsReference() {
        stubTool();
        when(tool.call(anyString())).thenReturn(
                "[{\"type\":\"text\",\"text\":\"{\\\"reference\\\":\\\"CRD-2026-ABCD\\\",\\\"status\\\":\\\"EN_ATTENTE\\\"}\"}]");

        assertTrue(flow.handle(1L, "/credit 15000 24").orElseThrow().contains("Récapitulatif"));
        String answer = flow.handle(1L, "oui").orElseThrow();

        assertTrue(answer.contains("CRD-2026-ABCD"));
        verify(tool).call(argThat(json -> json.contains("\"telegramChatId\":\"1\"")
                && json.contains("\"amount\":15000.0")
                && json.contains("\"durationMonths\":24")));
    }

    @Test
    void unlinkedClientGetsExplanatoryError() {
        stubTool();
        when(tool.call(anyString())).thenThrow(new IllegalStateException(
                "Compte Telegram non associé : veuillez lier votre chat depuis l'espace client Angular."));

        flow.handle(1L, "/credit 5000 12");
        String answer = flow.handle(1L, "oui").orElseThrow();

        assertTrue(answer.contains("Compte Telegram non associé"));
        verify(tool).call(anyString());
    }
}
