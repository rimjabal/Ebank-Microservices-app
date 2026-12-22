package ecommsapp.creditservice.dto;

import java.time.LocalDateTime;

public record TelegramLinkStatusDto(boolean linked, String telegramChatId, LocalDateTime linkedAt) {
}
