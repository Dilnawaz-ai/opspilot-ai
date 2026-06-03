import React, { useEffect, useState } from 'react';
import { api } from '../services/api';
import { AuditLogItem, UserSummary } from '../types/opspilot';

interface TeamAuditPageProps {
  team: UserSummary[];
}

export const TeamAuditPage: React.FC<TeamAuditPageProps> = ({ team }) => {
  const [auditLogs, setAuditLogs] = useState<AuditLogItem[]>([]);

  useEffect(() => {
    void api.listAuditLogs().then(setAuditLogs);
  }, []);

  return (
    <div className="grid grid-cols-1 gap-6 lg:grid-cols-2">
      <div className="rounded-xl border border-panelBorder bg-panel p-5">
        <h2 className="mb-4 text-sm font-semibold text-white">Organization Members & RBAC</h2>
        <div className="space-y-3">
          {team.map((m) => (
            <div
              key={m.id}
              className="flex items-center justify-between rounded-lg border border-panelBorder bg-slate-900/50 px-4 py-3"
            >
              <div>
                <div className="text-sm font-semibold text-white">{m.name}</div>
                <div className="text-xs text-slate-400">{m.email}</div>
              </div>
              <span className="rounded-full border border-indigo-500/30 bg-indigo-500/15 px-3 py-0.5 text-xs font-semibold text-indigo-300">
                {m.role}
              </span>
            </div>
          ))}
        </div>
      </div>

      <div className="rounded-xl border border-panelBorder bg-panel p-5">
        <h2 className="mb-4 text-sm font-semibold text-white">Security & Change Audit Trail</h2>
        <div className="space-y-2.5">
          {auditLogs.map((log) => (
            <div key={log.id} className="rounded-lg border border-panelBorder bg-slate-900/50 p-3 text-xs">
              <div className="flex items-center justify-between">
                <span className="font-mono font-semibold text-indigo-300">{log.action}</span>
                <span className="text-slate-500">{new Date(log.createdAt).toLocaleString()}</span>
              </div>
              <div className="mt-1 text-slate-300">
                {log.resourceType} {log.resourceId ? `(${log.resourceId})` : ''} — {log.details}
              </div>
            </div>
          ))}
        </div>
      </div>
    </div>
  );
};
