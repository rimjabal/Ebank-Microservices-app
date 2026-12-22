package ecommsapp.creditservice.dto;

import java.time.LocalDateTime;

public record TelegramLinkCodeDto(String code, LocalDateTime expiresAt) {
}
