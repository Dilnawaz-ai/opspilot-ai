import React, { useEffect, useState } from 'react';
import { DashboardLayout, NavTab } from './layouts/DashboardLayout';
import { AnalyticsPage } from './pages/AnalyticsPage';
import { IncidentDetailPage } from './pages/IncidentDetailPage';
import { IncidentsPage } from './pages/IncidentsPage';
import { LoginPage } from './pages/LoginPage';
import { LogsPage } from './pages/LogsPage';
import { OverviewPage } from './pages/OverviewPage';
import { ServicesPage } from './pages/ServicesPage';
import { TeamAuditPage } from './pages/TeamAuditPage';
import { api, setUnauthorizedHandler } from './services/api';
import {
  AnalyticsOverview,
  AuthResponse,
  IncidentSummary,
  ServiceItem,
  UserSummary,
} from './types/opspilot';

function loadStoredUser(): UserSummary | null {
  try {
    const raw = localStorage.getItem('opspilot_user');
    return raw ? (JSON.parse(raw) as UserSummary) : null;
  } catch {
    localStorage.removeItem('opspilot_user');
    localStorage.removeItem('opspilot_token');
    return null;
  }
}

export function App() {
  const [user, setUser] = useState<UserSummary | null>(() => loadStoredUser());
  const [tab, setTab] = useState<NavTab>('overview');
  const [selectedIncidentId, setSelectedIncidentId] = useState<string | null>(null);
  const [services, setServices] = useState<ServiceItem[]>([]);
  const [incidents, setIncidents] = useState<IncidentSummary[]>([]);
  const [analytics, setAnalytics] = useState<AnalyticsOverview | null>(null);
  const [team, setTeam] = useState<UserSummary[]>([]);
  const [simulating, setSimulating] = useState(false);
  const [workspaceError, setWorkspaceError] = useState<string | null>(null);

  const handleLogout = () => {
    localStorage.removeItem('opspilot_token');
    localStorage.removeItem('opspilot_user');
    setUser(null);
    setSelectedIncidentId(null);
    setWorkspaceError(null);
  };

  useEffect(() => {
    setUnauthorizedHandler(handleLogout);
    return () => setUnauthorizedHandler(null);
  }, []);

  const loadWorkspace = async () => {
    try {
      setWorkspaceError(null);
      const [svcs, incs, ov, members] = await Promise.all([
        api.listServices(),
        api.listIncidents(),
        api.getAnalytics(),
        api.listTeam(),
      ]);
      setServices(svcs);
      setIncidents(incs);
      setAnalytics(ov);
      setTeam(members);
    } catch (err) {
      setWorkspaceError(err instanceof Error ? err.message : 'Failed to load workspace data.');
    }
  };

  useEffect(() => {
    if (user) {
      void loadWorkspace();
    }
  }, [user]);

  const handleAuthSuccess = (auth: AuthResponse) => {
    localStorage.setItem('opspilot_token', auth.token);
    localStorage.setItem('opspilot_user', JSON.stringify(auth.user));
    setWorkspaceError(null);
    setUser(auth.user);
  };

  const handleSimulateFailure = async () => {
    setSimulating(true);
    setWorkspaceError(null);
    try {
      await api.ingestSimulatedFailure();
      await loadWorkspace();
      setTab('logs');
    } catch (err) {
      setWorkspaceError(err instanceof Error ? err.message : 'Failed to simulate failure.');
    } finally {
      setSimulating(false);
    }
  };

  if (!user) {
    return <LoginPage onSuccess={handleAuthSuccess} />;
  }

  return (
    <DashboardLayout
      user={user}
      activeTab={tab}
      onSelectTab={(next) => {
        setTab(next);
        setSelectedIncidentId(null);
      }}
      onLogout={handleLogout}
      onSimulateFailure={() => void handleSimulateFailure()}
      simulating={simulating}
    >
      {workspaceError && (
        <div className="mb-4 rounded-lg border border-rose-500/40 bg-rose-500/10 px-4 py-2.5 text-xs text-rose-200">
          {workspaceError}
        </div>
      )}
      {selectedIncidentId ? (
        <IncidentDetailPage
          incidentId={selectedIncidentId}
          role={user.role}
          team={team}
          onBack={() => setSelectedIncidentId(null)}
          onUpdated={() => void loadWorkspace()}
        />
      ) : tab === 'overview' ? (
        <OverviewPage
          analytics={analytics}
          services={services}
          incidents={incidents}
          onOpenIncident={(id) => {
            setTab('incidents');
            setSelectedIncidentId(id);
          }}
        />
      ) : tab === 'services' ? (
        <ServicesPage services={services} role={user.role} onRefresh={() => void loadWorkspace()} />
      ) : tab === 'incidents' ? (
        <IncidentsPage incidents={incidents} onSelectIncident={(id) => setSelectedIncidentId(id)} />
      ) : tab === 'logs' ? (
        <LogsPage services={services} />
      ) : tab === 'analytics' ? (
        <AnalyticsPage analytics={analytics} />
      ) : (
        <TeamAuditPage team={team} />
      )}
    </DashboardLayout>
  );
}

export default App;
