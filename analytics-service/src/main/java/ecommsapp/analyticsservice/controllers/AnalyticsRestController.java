package ecommsapp.analyticsservice.controllers;

import ecommsapp.analyticsservice.model.AnalyticsSummary;
import ecommsapp.analyticsservice.streams.AnalyticsQueryService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Real-time indicators for the advisor dashboard. Restricted to CONSEILLER in {@code SecurityConfig}. */
@RestController
@RequestMapping("/api/analytics")
public class AnalyticsRestController {

    private final AnalyticsQueryService queryService;

    public AnalyticsRestController(AnalyticsQueryService queryService) {
        this.queryService = queryService;
    }

    @GetMapping("/summary")
    public AnalyticsSummary summary(@RequestParam(defaultValue = "30") int minutes) {
        return queryService.summary(minutes);
    }
}
