import React from 'react';
import {
  Activity,
  AlertTriangle,
  BarChart3,
  Cpu,
  FileText,
  LogOut,
  Server,
  ShieldCheck,
  Zap,
} from 'lucide-react';
import { UserSummary } from '../types/opspilot';

export type NavTab = 'overview' | 'services' | 'incidents' | 'logs' | 'analytics' | 'team';

interface DashboardLayoutProps {
  user: UserSummary;
  activeTab: NavTab;
  onSelectTab: (tab: NavTab) => void;
  onLogout: () => void;
  onSimulateFailure: () => void;
  simulating: boolean;
  children: React.ReactNode;
}

const NAV_ITEMS: { id: NavTab; label: string; icon: React.ReactNode }[] = [
  { id: 'overview', label: 'Overview', icon: <Activity className="h-4 w-4" /> },
  { id: 'services', label: 'Services', icon: <Server className="h-4 w-4" /> },
  { id: 'incidents', label: 'Incidents', icon: <AlertTriangle className="h-4 w-4" /> },
  { id: 'logs', label: 'Logs & Traces', icon: <FileText className="h-4 w-4" /> },
  { id: 'analytics', label: 'Analytics', icon: <BarChart3 className="h-4 w-4" /> },
  { id: 'team', label: 'Team & Audit', icon: <ShieldCheck className="h-4 w-4" /> },
];

export const DashboardLayout: React.FC<DashboardLayoutProps> = ({
  user,
  activeTab,
  onSelectTab,
  onLogout,
  onSimulateFailure,
  simulating,
  children,
}) => {
  return (
    <div className="flex min-h-screen bg-slatebg text-slate-100">
      <aside className="flex w-64 flex-col border-r border-panelBorder bg-panel">
        <div className="flex items-center gap-2.5 border-b border-panelBorder px-5 py-4">
          <div className="flex h-9 w-9 items-center justify-center rounded-lg bg-indigo-600/20 text-indigo-400">
            <Cpu className="h-5 w-5" />
          </div>
          <div>
            <div className="text-sm font-bold tracking-tight text-white">OpsPilot AI</div>
            <div className="text-[11px] text-slate-400">Incident Intelligence</div>
          </div>
        </div>

        <nav className="flex-1 space-y-1 p-3">
          {NAV_ITEMS.map((item) => {
            const active = activeTab === item.id;
            return (
              <button
                key={item.id}
                onClick={() => onSelectTab(item.id)}
                className={`flex w-full items-center gap-3 rounded-lg px-3 py-2.5 text-sm font-medium transition ${
                  active
                    ? 'bg-indigo-600/20 text-indigo-300 border border-indigo-500/30'
                    : 'text-slate-400 hover:bg-slate-800/60 hover:text-slate-200'
                }`}
              >
                {item.icon}
                {item.label}
              </button>
            );
          })}
        </nav>

        <div className="border-t border-panelBorder p-4">
          <div className="mb-3 rounded-lg bg-slate-900/70 p-3">
            <div className="text-xs font-semibold text-white">{user.name}</div>
            <div className="text-[11px] text-slate-400">{user.email}</div>
            <span className="mt-1.5 inline-block rounded bg-indigo-500/20 px-2 py-0.5 text-[10px] font-semibold text-indigo-300">
              {user.role}
            </span>
          </div>
          <button
            onClick={onLogout}
            className="flex w-full items-center justify-center gap-2 rounded-lg border border-panelBorder px-3 py-2 text-xs font-medium text-slate-300 hover:bg-slate-800"
          >
            <LogOut className="h-3.5 w-3.5" />
            Sign Out
          </button>
        </div>
      </aside>

      <div className="flex flex-1 flex-col">
        <header className="flex items-center justify-between border-b border-panelBorder bg-panel/70 px-6 py-3.5 backdrop-blur">
          <div>
            <h1 className="text-sm font-semibold text-white">
              {user.organizationName ?? 'OpsPilot Enterprise Workspace'}
            </h1>
            <p className="text-xs text-slate-400">
              AI-assisted incident detection, log correlation & root cause analysis
            </p>
          </div>
          {user.role !== 'VIEWER' && (
            <button
              onClick={onSimulateFailure}
              disabled={simulating}
              className="inline-flex items-center gap-2 rounded-lg bg-rose-600/90 px-3.5 py-2 text-xs font-semibold text-white hover:bg-rose-500 disabled:opacity-50"
            >
              <Zap className="h-3.5 w-3.5" />
              {simulating ? 'Sending Error Burst...' : 'Simulate Payment Failure'}
            </button>
          )}
        </header>
        <main className="flex-1 overflow-y-auto p-6">{children}</main>
      </div>
    </div>
  );
};
