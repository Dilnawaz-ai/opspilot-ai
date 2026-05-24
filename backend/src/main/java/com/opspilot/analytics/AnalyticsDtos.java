package com.opspilot.analytics;

import java.util.List;

public final class AnalyticsDtos {

    private AnalyticsDtos() {
    }

    public record ServiceIncidentCount(
            String serviceName,
            long incidentCount,
            double errorRate
    ) {}

    public record TrendPoint(
            String date,
            long incidents,
            long resolved
    ) {}

    public record AnalyticsOverview(
            long totalIncidents,
            long activeIncidents,
            long criticalIncidents,
            long resolvedIncidents,
            double mttaMinutes,
            double mttrMinutes,
            double serviceAvailabilityPct,
            double aiAnalysisCompletionRatePct,
            List<ServiceIncidentCount> problematicServices,
            List<TrendPoint> dailyTrends
    ) {}
}
