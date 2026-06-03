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
import { api } from './services/api';
import {
  AnalyticsOverview,
  AuthResponse,
  IncidentSummary,
  ServiceItem,
  UserSummary,
} from './types/opspilot';

export function App() {
  const [user, setUser] = useState<UserSummary | null>(() => {
    const raw = localStorage.getItem('opspilot_user');
    return raw ? (JSON.parse(raw) as UserSummary) : null;
  });
  const [tab, setTab] = useState<NavTab>('overview');
  const [selectedIncidentId, setSelectedIncidentId] = useState<string | null>(null);
  const [services, setServices] = useState<ServiceItem[]>([]);
  const [incidents, setIncidents] = useState<IncidentSummary[]>([]);
  const [analytics, setAnalytics] = useState<AnalyticsOverview | null>(null);
  const [team, setTeam] = useState<UserSummary[]>([]);
  const [simulating, setSimulating] = useState(false);

  const loadWorkspace = async () => {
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
  };

  useEffect(() => {
    if (user) {
      void loadWorkspace();
    }
  }, [user]);

  const handleAuthSuccess = (auth: AuthResponse) => {
    localStorage.setItem('opspilot_token', auth.token);
    localStorage.setItem('opspilot_user', JSON.stringify(auth.user));
    setUser(auth.user);
  };

  const handleLogout = () => {
    localStorage.removeItem('opspilot_token');
    localStorage.removeItem('opspilot_user');
    setUser(null);
    setSelectedIncidentId(null);
  };

  const handleSimulateFailure = async () => {
    setSimulating(true);
    try {
      await api.ingestSimulatedFailure();
      await loadWorkspace();
      setTab('logs');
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
