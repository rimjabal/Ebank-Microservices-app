package ecommsapp.creditservice.dto;

public record CreditStatsDto(
        long enAttente,
        long acceptees,
        long refusees,
        long total,
        Double averageDecisionDays,
        Double averageDecisionSeconds
) {
}
