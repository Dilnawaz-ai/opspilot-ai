import React, { useEffect, useState } from 'react';
import { Search } from 'lucide-react';
import { StatusBadge } from '../components/StatusBadge';
import { api } from '../services/api';
import { ServiceItem, TelemetryLog } from '../types/opspilot';

interface LogsPageProps {
  services: ServiceItem[];
}

export const LogsPage: React.FC<LogsPageProps> = ({ services }) => {
  const [logs, setLogs] = useState<TelemetryLog[]>([]);
  const [query, setQuery] = useState('');
  const [serviceId, setServiceId] = useState('');

  const load = async () => {
    const items = await api.searchLogs(query, serviceId || undefined);
    setLogs(items);
  };

  useEffect(() => {
    void load();
  }, [serviceId]);

  const handleSearch = (e: React.FormEvent) => {
    e.preventDefault();
    void load();
  };

  return (
    <div className="space-y-4">
      <form onSubmit={handleSearch} className="flex flex-wrap gap-3 rounded-xl border border-panelBorder bg-panel p-4">
        <div className="relative flex-1 min-w-[220px]">
          <Search className="absolute left-3 top-2.5 h-4 w-4 text-slate-400" />
          <input
            value={query}
            onChange={(e) => setQuery(e.target.value)}
            placeholder="Search error message or trace ID..."
            className="w-full rounded-lg border border-panelBorder bg-slate-900 py-2 pl-9 pr-3 text-sm text-white focus:border-indigo-500 focus:outline-none"
          />
        </div>
        <select
          value={serviceId}
          onChange={(e) => setServiceId(e.target.value)}
          className="rounded-lg border border-panelBorder bg-slate-900 px-3 py-2 text-sm text-white"
        >
          <option value="">All services</option>
          {services.map((s) => (
            <option key={s.id} value={s.id}>
              {s.name}
            </option>
          ))}
        </select>
        <button
          type="submit"
          className="rounded-lg bg-indigo-600 px-4 py-2 text-sm font-semibold text-white hover:bg-indigo-500"
        >
          Search Logs
        </button>
      </form>

      <div className="overflow-hidden rounded-xl border border-panelBorder bg-panel">
        <table className="w-full text-left text-xs">
          <thead className="border-b border-panelBorder bg-slate-900/70 uppercase text-slate-400">
            <tr>
              <th className="px-4 py-3">Time</th>
              <th className="px-4 py-3">Service</th>
              <th className="px-4 py-3">Level</th>
              <th className="px-4 py-3">Trace ID</th>
              <th className="px-4 py-3">Message</th>
              <th className="px-4 py-3">Latency</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-panelBorder font-mono">
            {logs.map((l) => (
              <tr key={l.id} className="hover:bg-slate-800/40">
                <td className="px-4 py-2.5 text-slate-400">
                  {new Date(l.occurredAt).toLocaleTimeString()}
                </td>
                <td className="px-4 py-2.5 text-indigo-300">{l.serviceName}</td>
                <td className="px-4 py-2.5">
                  <StatusBadge value={l.eventType} />
                </td>
                <td className="px-4 py-2.5 text-slate-300">{l.traceId ?? '-'}</td>
                <td className="px-4 py-2.5 text-slate-100">{l.message}</td>
                <td className="px-4 py-2.5 text-slate-300">
                  {l.responseTimeMs != null ? `${l.responseTimeMs} ms` : '-'}
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </div>
  );
};
