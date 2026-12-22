package ecommsapp.ebankbot.agents;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import ecommsapp.ebankbot.credit.CreditRequestFlow;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.ToolCallbackProvider;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;

import java.util.Arrays;
import java.util.List;

@Service
public class EbankAiAgent {
    private final ChatClient chatClient;

    public EbankAiAgent(ChatClient.Builder chatClient, ChatMemory chatMemory, ToolCallbackProvider tools) {
        // Debug: shows in the console which MCP tools the bot received
        Arrays.stream(tools.getToolCallbacks())
                .forEach(t -> System.out.println("MCP tool: " + t.getToolDefinition().name()));

        // The credit tools (deposit, Telegram link) are driven by CreditRequestFlow only, after an
        // explicit confirmation of the client. They are not given to the LLM, so no prompt can make
        // the assistant deposit a request or link a chat on its own.
        List<ToolCallback> assistantTools = Arrays.stream(tools.getToolCallbacks())
                .filter(t -> !isCreditTool(t.getToolDefinition().name()))
                .toList();

        this.chatClient = chatClient
                .defaultSystem("""
                        Vous êtes un assistant bancaire qui répond aux questions de l'utilisateur
                        à propos des clients et des comptes bancaires.
                        Pour obtenir les données, utilisez toujours les outils (tools) disponibles :
                        par exemple, pour lister les comptes, appelez l'outil qui retourne tous les comptes.
                        Répondez uniquement à partir des résultats des outils.
                        Vous ne pouvez pas déposer de demande de crédit vous-même : si l'utilisateur
                        le demande, invitez-le à utiliser la commande /credit dans Telegram ou le
                        formulaire de son espace client.
                        Si les outils ne permettent pas de répondre, répondez : JE NE SAIS PAS.
                        """)
                .defaultAdvisors(MessageChatMemoryAdvisor.builder(chatMemory).build())
                .defaultToolCallbacks(assistantTools)
                .build();
    }

    private static boolean isCreditTool(String name) {
        return name.endsWith(CreditRequestFlow.MCP_TOOL_NAME) || name.endsWith(CreditRequestFlow.LINK_TOOL_NAME);
    }

    public String chat(String query, String conversationId) {
        return chatClient.prompt(query)
                .advisors(a -> a.param(ChatMemory.CONVERSATION_ID, conversationId))
                .call()
                .content();
    }

    public Flux<String> chatStream(String query, String conversationId) {
        return chatClient.prompt(query)
                .advisors(a -> a.param(ChatMemory.CONVERSATION_ID, conversationId))
                .stream()
                .content();
    }
}