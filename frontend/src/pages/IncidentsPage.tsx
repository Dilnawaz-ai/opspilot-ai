import React, { useState } from 'react';
import { StatusBadge } from '../components/StatusBadge';
import { IncidentStatus, IncidentSummary } from '../types/opspilot';

interface IncidentsPageProps {
  incidents: IncidentSummary[];
  onSelectIncident: (id: string) => void;
}

const FILTERS: (IncidentStatus | 'ALL')[] = ['ALL', 'OPEN', 'INVESTIGATING', 'MITIGATED', 'RESOLVED', 'CLOSED'];

export const IncidentsPage: React.FC<IncidentsPageProps> = ({ incidents, onSelectIncident }) => {
  const [filter, setFilter] = useState<IncidentStatus | 'ALL'>('ALL');
  const filtered = filter === 'ALL' ? incidents : incidents.filter((i) => i.status === filter);

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center gap-2">
        {FILTERS.map((st) => (
          <button
            key={st}
            onClick={() => setFilter(st)}
            className={`rounded-lg px-3 py-1.5 text-xs font-semibold transition ${
              filter === st
                ? 'bg-indigo-600 text-white'
                : 'border border-panelBorder bg-panel text-slate-300 hover:bg-slate-800'
            }`}
          >
            {st}
          </button>
        ))}
      </div>

      <div className="overflow-hidden rounded-xl border border-panelBorder bg-panel">
        <table className="w-full text-left text-sm">
          <thead className="border-b border-panelBorder bg-slate-900/70 text-xs uppercase text-slate-400">
            <tr>
              <th className="px-4 py-3">Key</th>
              <th className="px-4 py-3">Incident</th>
              <th className="px-4 py-3">Service</th>
              <th className="px-4 py-3">Severity</th>
              <th className="px-4 py-3">Status</th>
              <th className="px-4 py-3">Assignee</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-panelBorder">
            {filtered.map((inc) => (
              <tr
                key={inc.id}
                onClick={() => onSelectIncident(inc.id)}
                className="cursor-pointer hover:bg-slate-800/40"
              >
                <td className="px-4 py-3 font-mono text-xs font-semibold text-indigo-300">
                  {inc.incidentKey}
                </td>
                <td className="px-4 py-3">
                  <div className="font-medium text-white">{inc.title}</div>
                  <div className="text-xs text-slate-400">
                    Error rate: {inc.errorRate ?? 0}% • Latency: {inc.avgLatencyMs ?? 0} ms
                  </div>
                </td>
                <td className="px-4 py-3 text-slate-300">{inc.serviceName}</td>
                <td className="px-4 py-3">
                  <StatusBadge value={inc.severity} />
                </td>
                <td className="px-4 py-3">
                  <StatusBadge value={inc.status} />
                </td>
                <td className="px-4 py-3 text-xs text-slate-300">{inc.assignedToName ?? 'Unassigned'}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </div>
  );
};
