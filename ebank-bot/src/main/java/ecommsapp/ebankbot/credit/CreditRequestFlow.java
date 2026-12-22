package ecommsapp.ebankbot.credit;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;
import org.springframework.ai.tool.ToolCallback;
import org.springframework.ai.tool.ToolCallbackProvider;

import java.util.Arrays;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Handles the deterministic Telegram commands:
 * <ul>
 *   <li>{@code /link CODE} associates the chat with the E-Bank identity of the client, using the
 *       one-time code shown in his authenticated Angular session;</li>
 *   <li>{@code /credit} runs the "deposit a credit request" conversation.</li>
 * </ul>
 * No MCP tool is called until the client has explicitly confirmed the recap.
 */
@Component
public class CreditRequestFlow {

    public static final String MCP_TOOL_NAME = "submitCreditRequest";
    public static final String LINK_TOOL_NAME = "linkTelegramAccount";

    private static final String HELP = """
            👋 Bienvenue sur le bot E-Bank.
            • /link CODE : associer ce chat à votre compte (code affiché dans l'espace client Angular)
            • /credit : déposer une demande de crédit
            • /credit 15000 24 : dépôt rapide (montant puis durée en mois)""";

    private final Map<Long, CreditConversation> pending = new ConcurrentHashMap<>();
    private final ToolCallbackProvider tools;
    private final ObjectMapper objectMapper;

    public CreditRequestFlow(ToolCallbackProvider tools, ObjectMapper objectMapper) {
        this.tools = tools;
        this.objectMapper = objectMapper;
    }

    /**
     * @return the answer to send to the client, or empty when this message is not part of a credit flow.
     */
    public Optional<String> handle(Long chatId, String rawText) {
        // "/credit@MyBot 15000 24" (command sent in a group) is handled like "/credit 15000 24"
        String text = (rawText == null ? "" : rawText.trim()).replaceFirst("^(/\\w+)@\\w+", "$1");
        String lower = text.toLowerCase(Locale.FRENCH);

        if (lower.equals("/start") || lower.equals("/aide") || lower.equals("/help")) {
            return Optional.of(HELP);
        }

        if (isLinkCommand(lower)) {
            pending.remove(chatId);
            String[] args = text.split("\\s+");
            if (args.length < 2) {
                return Optional.of("Pour associer ce chat à votre compte E-Bank, ouvrez l'espace client Angular, "
                        + "menu « Lier Telegram », puis envoyez ici : /link VOTRE_CODE");
            }
            return Optional.of(linkViaMcp(chatId, args[1]));
        }

        if (isStartCommand(lower)) {
            pending.put(chatId, new CreditConversation());
            String[] args = text.split("\\s+");
            if (args.length >= 3) {
                try {
                    double amount = parseAmount(args[1]);
                    int duration = parseDuration(args[2]);
                    CreditConversation conversation = pending.get(chatId);
                    conversation.setAmount(amount);
                    conversation.setDurationMonths(duration);
                    conversation.setStep(CreditConversation.Step.AWAITING_CONFIRMATION);
                    return Optional.of(recap(amount, duration));
                } catch (IllegalArgumentException e) {
                    return Optional.of("Montant ou durée invalide. Exemple : /credit 15000 24");
                }
            }
            return Optional.of("💳 Nouvelle demande de crédit.\nEntrez le montant souhaité (ex : 15000) :");
        }

        CreditConversation conversation = pending.get(chatId);
        if (conversation == null) {
            return Optional.empty();
        }
        if (conversation.isExpired()) {
            pending.remove(chatId);
            return Optional.of("Session de demande de crédit expirée. Aucune demande n'a été créée. "
                    + "Tapez /credit pour recommencer.");
        }

        return switch (conversation.getStep()) {
            case AWAITING_AMOUNT -> readAmount(chatId, conversation, text);
            case AWAITING_DURATION -> readDuration(conversation, text);
            case AWAITING_CONFIRMATION -> readConfirmation(chatId, conversation, lower);
        };
    }

    private boolean isStartCommand(String lower) {
        return lower.equals("/credit") || lower.equals("/demande")
                || lower.startsWith("/credit ") || lower.startsWith("/demande ");
    }

    private boolean isLinkCommand(String lower) {
        return lower.equals("/link") || lower.equals("/lier")
                || lower.startsWith("/link ") || lower.startsWith("/lier ");
    }

    private Optional<String> readAmount(Long chatId, CreditConversation conversation, String text) {
        double amount;
        try {
            amount = parseAmount(text);
        } catch (IllegalArgumentException e) {
            return Optional.of("Montant invalide. Entrez un nombre positif (ex : 15000 ou 15000,50) :");
        }
        conversation.setAmount(amount);
        conversation.setStep(CreditConversation.Step.AWAITING_DURATION);
        return Optional.of("Montant : " + format(amount) + ".\nEntrez la durée du crédit en mois (ex : 24) :");
    }

    private Optional<String> readDuration(CreditConversation conversation, String text) {
        int duration;
        try {
            duration = parseDuration(text);
        } catch (IllegalArgumentException e) {
            return Optional.of("Durée invalide. Entrez un nombre de mois entre 1 et 360 (ex : 24) :");
        }
        conversation.setDurationMonths(duration);
        conversation.setStep(CreditConversation.Step.AWAITING_CONFIRMATION);
        return Optional.of(recap(conversation.getAmount(), duration));
    }

    private Optional<String> readConfirmation(Long chatId, CreditConversation conversation, String lower) {
        if (isYes(lower)) {
            pending.remove(chatId); // remove first: a failing/uninterrupted exchange never leaves a pending request
            return Optional.of(submitViaMcp(chatId, conversation.getAmount(), conversation.getDurationMonths()));
        }
        if (isNo(lower)) {
            pending.remove(chatId);
            return Optional.of("Demande annulée : aucune demande n'a été créée.");
        }
        return Optional.of("Récapitulatif : " + format(conversation.getAmount())
                + " sur " + conversation.getDurationMonths() + " mois.\n"
                + "Répondez OUI pour confirmer ou NON pour annuler.");
    }

    private boolean isYes(String text) {
        return text.matches("(?i)(oui+|o|yes|y|confirm(e|er)?|d'accord|ok)");
    }

    private boolean isNo(String text) {
        return text.matches("(?i)(non+|n|no|annul(er|e)?|stop|cancel)");
    }

    private String recap(double amount, int duration) {
        return "📋 Récapitulatif de votre demande :\n"
                + "• Montant : " + format(amount) + "\n"
                + "• Durée : " + duration + " mois\n\n"
                + "Répondez OUI pour confirmer et recevoir la référence, ou NON pour annuler.";
    }

    private double parseAmount(String text) {
        String cleaned = text.replace(",", ".")
                .replaceAll("(?i)(dh|mad|eur|€|\\s)", "");
        double value = Double.parseDouble(cleaned);
        if (!Double.isFinite(value) || value <= 0) {
            throw new IllegalArgumentException("amount must be positive");
        }
        return value;
    }

    private int parseDuration(String text) {
        int value = Integer.parseInt(text.replaceAll("(?i)(mois|months?|\\s)", ""));
        if (value <= 0 || value > 360) {
            throw new IllegalArgumentException("duration must be between 1 and 360 months");
        }
        return value;
    }

    private String format(double amount) {
        return String.format(Locale.FRANCE, "%,.2f", amount);
    }

    /** Calls the credit-service MCP tool exposed by Spring AI; no HTTP call is hard-coded in the bot. */
    private String submitViaMcp(Long chatId, double amount, int durationMonths) {
        String result;
        try {
            result = callTool(MCP_TOOL_NAME, Map.of(
                    "telegramChatId", String.valueOf(chatId),
                    "amount", amount,
                    "durationMonths", durationMonths));
        } catch (Exception e) {
            return "⚠️ La demande n'a pas pu être enregistrée : " + rootMessage(e);
        }

        String reference = extractField(result, "reference");
        if (reference != null) {
            return "✅ Demande enregistrée.\nRéférence : " + reference
                    + "\nStatut : EN_ATTENTE\nVous la retrouverez dans votre espace client Angular.";
        }
        return "⚠️ La demande n'a pas pu être enregistrée : " + result;
    }

    /** Sends the one-time code to credit-service, which checks it and stores the chat/client link. */
    private String linkViaMcp(Long chatId, String code) {
        String result;
        try {
            result = callTool(LINK_TOOL_NAME, Map.of(
                    "telegramChatId", String.valueOf(chatId),
                    "code", code));
        } catch (Exception e) {
            return "⚠️ Association impossible : " + rootMessage(e);
        }

        if (extractField(result, "telegramChatId") != null) {
            return "✅ Ce chat est maintenant associé à votre compte E-Bank.\n"
                    + "Tapez /credit pour déposer une demande de crédit.";
        }
        return "⚠️ Association impossible : " + result;
    }

    private String callTool(String toolName, Map<String, Object> arguments) {
        // Spring AI prefixes MCP tool names with the client connection name (e.g. "credit_submitCreditRequest").
        ToolCallback tool = Arrays.stream(tools.getToolCallbacks())
                .filter(t -> {
                    String name = t.getToolDefinition().name();
                    return toolName.equals(name)
                            || name.endsWith("_" + toolName)
                            || name.endsWith("." + toolName);
                })
                .findFirst()
                .orElseThrow(() -> new IllegalStateException(
                        "le service de crédit est momentanément indisponible. Réessayez dans quelques minutes."));

        String json;
        try {
            json = objectMapper.writeValueAsString(arguments);
        } catch (Exception e) {
            throw new IllegalStateException("Unable to build MCP tool arguments", e);
        }
        return tool.call(json);
    }

    /** MCP tool results are JSON arrays of {type, text} entries; the text itself is often JSON. */
    private String extractField(String result, String field) {
        if (result == null || result.isBlank()) {
            return null;
        }
        try {
            JsonNode node = objectMapper.readTree(result);
            if (node.isArray()) {
                for (JsonNode entry : node) {
                    if (entry.has("text")) {
                        String value = extractField(entry.get("text").asText(), field);
                        if (value != null) {
                            return value;
                        }
                    }
                }
            }
            if (node.hasNonNull(field)) {
                return node.get(field).asText();
            }
            if (node.has("result")) {
                return extractField(node.get("result").asText(), field);
            }
            if (node.isTextual()) {
                return extractField(node.asText(), field);
            }
        } catch (Exception ignored) {
            // plain-text error returned by the tool
        }
        return null;
    }

    private String rootMessage(Throwable error) {
        Throwable current = error;
        while (current.getCause() != null && current.getCause() != current) {
            current = current.getCause();
        }
        String message = current.getMessage();
        return message == null || message.isBlank() ? error.getClass().getSimpleName() : message;
    }
}
