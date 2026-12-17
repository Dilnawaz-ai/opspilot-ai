import React, { useState } from 'react';
import { Plus } from 'lucide-react';
import { StatusBadge } from '../components/StatusBadge';
import { api } from '../services/api';
import { Role, ServiceItem } from '../types/opspilot';

interface ServicesPageProps {
  services: ServiceItem[];
  role: Role;
  onRefresh: () => void;
}

export const ServicesPage: React.FC<ServicesPageProps> = ({ services, role, onRefresh }) => {
  const [name, setName] = useState('');
  const [environment, setEnvironment] = useState('production');
  const [description, setDescription] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const handleCreate = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!name.trim()) return;
    setSubmitting(true);
    setError(null);
    try {
      await api.registerService({ name, environment, description });
      setName('');
      setDescription('');
      onRefresh();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to register service.');
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="space-y-6">
      {error && (
        <div className="rounded-lg border border-rose-500/40 bg-rose-500/10 px-4 py-2.5 text-xs text-rose-200">
          {error}
        </div>
      )}
      {role !== 'VIEWER' && (
        <form
          onSubmit={handleCreate}
          className="grid grid-cols-1 gap-3 rounded-xl border border-panelBorder bg-panel p-4 md:grid-cols-4"
        >
          <input
            placeholder="Service name (e.g. billing-service)"
            value={name}
            onChange={(e) => setName(e.target.value)}
            className="rounded-lg border border-panelBorder bg-slate-900 px-3 py-2 text-sm text-white focus:border-indigo-500 focus:outline-none"
            required
          />
          <input
            placeholder="Environment (production)"
            value={environment}
            onChange={(e) => setEnvironment(e.target.value)}
            className="rounded-lg border border-panelBorder bg-slate-900 px-3 py-2 text-sm text-white focus:border-indigo-500 focus:outline-none"
            required
          />
          <input
            placeholder="Description"
            value={description}
            onChange={(e) => setDescription(e.target.value)}
            className="rounded-lg border border-panelBorder bg-slate-900 px-3 py-2 text-sm text-white focus:border-indigo-500 focus:outline-none"
          />
          <button
            type="submit"
            disabled={submitting}
            className="inline-flex items-center justify-center gap-2 rounded-lg bg-indigo-600 px-4 py-2 text-sm font-semibold text-white hover:bg-indigo-500 disabled:opacity-50"
          >
            <Plus className="h-4 w-4" />
            Register Service
          </button>
        </form>
      )}

      <div className="overflow-hidden rounded-xl border border-panelBorder bg-panel">
        <table className="w-full text-left text-sm">
          <thead className="border-b border-panelBorder bg-slate-900/70 text-xs uppercase text-slate-400">
            <tr>
              <th className="px-4 py-3">Service</th>
              <th className="px-4 py-3">Env</th>
              <th className="px-4 py-3">Health</th>
              <th className="px-4 py-3">Error Rate</th>
              <th className="px-4 py-3">Avg Latency</th>
              <th className="px-4 py-3">CPU / Memory</th>
            </tr>
          </thead>
          <tbody className="divide-y divide-panelBorder">
            {services.map((s) => (
              <tr key={s.id} className="hover:bg-slate-800/40">
                <td className="px-4 py-3">
                  <div className="font-semibold text-white">{s.name}</div>
                  <div className="text-xs text-slate-400">{s.description}</div>
                </td>
                <td className="px-4 py-3 text-slate-300">{s.environment}</td>
                <td className="px-4 py-3">
                  <StatusBadge value={s.healthStatus} />
                </td>
                <td className="px-4 py-3 font-mono text-slate-200">{s.errorRate}%</td>
                <td className="px-4 py-3 font-mono text-slate-200">{s.avgLatencyMs} ms</td>
                <td className="px-4 py-3 font-mono text-xs text-slate-300">
                  {s.cpuUsage}% / {s.memoryUsage}%
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </div>
  );
};
