import React from 'react';
import { KpiCard } from '../components/KpiCard';
import { StatusBadge } from '../components/StatusBadge';
import { AnalyticsOverview, IncidentSummary, ServiceItem } from '../types/opspilot';

interface OverviewPageProps {
  analytics: AnalyticsOverview | null;
  services: ServiceItem[];
  incidents: IncidentSummary[];
  onOpenIncident: (id: string) => void;
}

export const OverviewPage: React.FC<OverviewPageProps> = ({
  analytics,
  services,
  incidents,
  onOpenIncident,
}) => {
  return (
    <div className="space-y-6">
      <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 xl:grid-cols-4">
        <KpiCard
          label="Active Incidents"
          value={analytics?.activeIncidents ?? 0}
          sublabel={`${analytics?.criticalIncidents ?? 0} critical severity`}
          accent={(analytics?.criticalIncidents ?? 0) > 0 ? 'danger' : 'default'}
        />
        <KpiCard
          label="Service Availability"
          value={`${analytics?.serviceAvailabilityPct ?? 100}%`}
          sublabel={`${services.filter((s) => s.healthStatus === 'HEALTHY').length} of ${services.length} services healthy`}
          accent={(analytics?.serviceAvailabilityPct ?? 100) < 80 ? 'warning' : 'success'}
        />
        <KpiCard
          label="MTTR / MTTA"
          value={`${analytics?.mttrMinutes ?? 0}m / ${analytics?.mttaMinutes ?? 0}m`}
          sublabel="Mean time to resolve & acknowledge"
        />
        <KpiCard
          label="AI RCA Coverage"
          value={`${analytics?.aiAnalysisCompletionRatePct ?? 100}%`}
          sublabel={`${analytics?.totalIncidents ?? 0} total incidents tracked`}
          accent="success"
        />
      </div>

      <div className="grid grid-cols-1 gap-6 lg:grid-cols-2">
        <div className="rounded-xl border border-panelBorder bg-panel p-5">
          <h2 className="mb-4 text-sm font-semibold text-white">Microservice Health Matrix</h2>
          <div className="space-y-3">
            {services.map((svc) => (
              <div
                key={svc.id}
                className="flex items-center justify-between rounded-lg border border-panelBorder bg-slate-900/50 px-4 py-3"
              >
                <div>
                  <div className="text-sm font-semibold text-white">{svc.name}</div>
                  <div className="text-xs text-slate-400">
                    {svc.environment} • Latency {svc.avgLatencyMs} ms • Error {svc.errorRate}%
                  </div>
                </div>
                <StatusBadge value={svc.healthStatus} />
              </div>
            ))}
          </div>
        </div>

        <div className="rounded-xl border border-panelBorder bg-panel p-5">
          <h2 className="mb-4 text-sm font-semibold text-white">Recent Incidents</h2>
          <div className="space-y-3">
            {incidents.slice(0, 5).map((inc) => (
              <button
                key={inc.id}
                onClick={() => onOpenIncident(inc.id)}
                className="flex w-full items-start justify-between rounded-lg border border-panelBorder bg-slate-900/50 px-4 py-3 text-left transition hover:border-indigo-500/50"
              >
                <div className="pr-4">
                  <div className="flex items-center gap-2">
                    <span className="font-mono text-xs font-semibold text-indigo-300">{inc.incidentKey}</span>
                    <span className="text-xs text-slate-400">{inc.serviceName}</span>
                  </div>
                  <div className="mt-1 text-sm font-medium text-white">{inc.title}</div>
                  <div className="mt-1 text-xs text-slate-400">
                    Assignee: {inc.assignedToName ?? 'Unassigned'}
                  </div>
                </div>
                <div className="flex flex-col items-end gap-1.5">
                  <StatusBadge value={inc.severity} />
                  <StatusBadge value={inc.status} />
                </div>
              </button>
            ))}
          </div>
        </div>
      </div>
    </div>
  );
};
