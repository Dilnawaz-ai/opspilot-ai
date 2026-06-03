import React from 'react';
import { KpiCard } from '../components/KpiCard';
import { AnalyticsOverview } from '../types/opspilot';

interface AnalyticsPageProps {
  analytics: AnalyticsOverview | null;
}

export const AnalyticsPage: React.FC<AnalyticsPageProps> = ({ analytics }) => {
  if (!analytics) {
    return <div className="text-sm text-slate-400">Loading analytics...</div>;
  }

  return (
    <div className="space-y-6">
      <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
        <KpiCard label="Total Incidents" value={analytics.totalIncidents} />
        <KpiCard label="Resolved Incidents" value={analytics.resolvedIncidents} accent="success" />
        <KpiCard label="MTTA" value={`${analytics.mttaMinutes} min`} sublabel="Mean Time to Acknowledge" />
        <KpiCard label="MTTR" value={`${analytics.mttrMinutes} min`} sublabel="Mean Time to Resolve" />
      </div>

      <div className="grid grid-cols-1 gap-6 lg:grid-cols-2">
        <div className="rounded-xl border border-panelBorder bg-panel p-5">
          <h2 className="mb-4 text-sm font-semibold text-white">Most Problematic Services</h2>
          <div className="space-y-3">
            {analytics.problematicServices.map((svc) => (
              <div key={svc.serviceName} className="space-y-1">
                <div className="flex justify-between text-xs">
                  <span className="font-semibold text-slate-200">{svc.serviceName}</span>
                  <span className="text-slate-400">
                    {svc.incidentCount} incidents • {svc.errorRate}% error rate
                  </span>
                </div>
                <div className="h-2 overflow-hidden rounded-full bg-slate-800">
                  <div
                    className="h-full rounded-full bg-rose-500"
                    style={{ width: `${Math.min(100, Math.max(8, svc.errorRate * 2))}%` }}
                  />
                </div>
              </div>
            ))}
          </div>
        </div>

        <div className="rounded-xl border border-panelBorder bg-panel p-5">
          <h2 className="mb-4 text-sm font-semibold text-white">Daily Incident Trends</h2>
          <div className="space-y-2.5">
            {analytics.dailyTrends.map((pt) => (
              <div
                key={pt.date}
                className="flex items-center justify-between rounded-lg border border-panelBorder bg-slate-900/50 px-4 py-2.5 text-xs"
              >
                <span className="font-mono text-slate-300">{pt.date}</span>
                <div className="flex gap-4">
                  <span className="text-rose-300">{pt.incidents} detected</span>
                  <span className="text-emerald-300">{pt.resolved} resolved</span>
                </div>
              </div>
            ))}
          </div>
        </div>
      </div>
    </div>
  );
};
