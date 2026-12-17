import {
  AiAnalysis,
  AnalyticsOverview,
  AuditLogItem,
  AuthResponse,
  IncidentDetail,
  IncidentSeverity,
  IncidentStatus,
  IncidentSummary,
  RecommendationItem,
  RecommendationStatus,
  PostmortemReport,
  ServiceItem,
  TelemetryLog,
  UserSummary,
} from '../types/opspilot';

const API_BASE = import.meta.env.VITE_API_BASE_URL ?? '';
const DEMO_TOKEN = 'opspilot-demo-sandbox-token';

const DEMO_USERS: UserSummary[] = [
  {
    id: 'u-admin',
    name: 'Aarav Sharma',
    email: 'admin@opspilot.ai',
    role: 'ADMIN',
    organizationId: 'org-1',
    organizationName: 'OpsPilot FinTech Prod',
  },
  {
    id: 'u-eng',
    name: 'Priya Nair',
    email: 'engineer@opspilot.ai',
    role: 'ENGINEER',
    organizationId: 'org-1',
    organizationName: 'OpsPilot FinTech Prod',
  },
  {
    id: 'u-view',
    name: 'Rohan Mehta',
    email: 'viewer@opspilot.ai',
    role: 'VIEWER',
    organizationId: 'org-1',
    organizationName: 'OpsPilot FinTech Prod',
  },
];

let demoServices: ServiceItem[] = [
  {
    id: 'svc-user',
    name: 'user-service',
    environment: 'production',
    description: 'Identity and customer profile microservice',
    healthStatus: 'HEALTHY',
    errorRate: 0.2,
    avgLatencyMs: 64,
    cpuUsage: 22,
    memoryUsage: 41,
    lastHeartbeatAt: new Date().toISOString(),
    createdAt: new Date().toISOString(),
  },
  {
    id: 'svc-pay',
    name: 'payment-service',
    environment: 'production',
    description: 'Card & UPI checkout orchestration microservice',
    healthStatus: 'CRITICAL',
    errorRate: 42.8,
    avgLatencyMs: 5200,
    cpuUsage: 78.4,
    memoryUsage: 84.2,
    lastHeartbeatAt: new Date().toISOString(),
    createdAt: new Date().toISOString(),
  },
  {
    id: 'svc-order',
    name: 'order-service',
    environment: 'production',
    description: 'Order lifecycle and fulfillment state machine',
    healthStatus: 'DEGRADED',
    errorRate: 8.4,
    avgLatencyMs: 1420,
    cpuUsage: 51,
    memoryUsage: 63,
    lastHeartbeatAt: new Date().toISOString(),
    createdAt: new Date().toISOString(),
  },
  {
    id: 'svc-notif',
    name: 'notification-service',
    environment: 'production',
    description: 'Async email, SMS, and webhook dispatch worker',
    healthStatus: 'HEALTHY',
    errorRate: 0.1,
    avgLatencyMs: 48,
    cpuUsage: 14,
    memoryUsage: 29,
    lastHeartbeatAt: new Date().toISOString(),
    createdAt: new Date().toISOString(),
  },
  {
    id: 'svc-inv',
    name: 'inventory-service',
    environment: 'production',
    description: 'Stock reservation and warehouse lock API',
    healthStatus: 'HEALTHY',
    errorRate: 0.3,
    avgLatencyMs: 95,
    cpuUsage: 26,
    memoryUsage: 46,
    lastHeartbeatAt: new Date().toISOString(),
    createdAt: new Date().toISOString(),
  },
];

let demoIncidents: IncidentSummary[] = [
  {
    id: 'inc-101',
    incidentKey: 'INC-101',
    serviceId: 'svc-pay',
    serviceName: 'payment-service',
    title: 'payment-service: Elevated API failure burst (42.8% error rate)',
    description: 'Payment checkout APIs returning HTTP 503 due to database connection timeout.',
    severity: 'CRITICAL',
    status: 'INVESTIGATING',
    triggerMetric: 'ERROR_RATE',
    errorRate: 42.8,
    avgLatencyMs: 5200,
    assignedToName: 'Priya Nair',
    assignedToId: 'u-eng',
    detectedAt: new Date(Date.now() - 12 * 60_000).toISOString(),
    acknowledgedAt: new Date(Date.now() - 9 * 60_000).toISOString(),
    resolvedAt: null,
    updatedAt: new Date(Date.now() - 3 * 60_000).toISOString(),
  },
  {
    id: 'inc-100',
    incidentKey: 'INC-100',
    serviceId: 'svc-order',
    serviceName: 'order-service',
    title: 'order-service: Elevated downstream retry queue depth',
    description: 'Kafka consumer lag spike after transient broker restart.',
    severity: 'HIGH',
    status: 'RESOLVED',
    triggerMetric: 'LATENCY_MS',
    errorRate: 9.1,
    avgLatencyMs: 1850,
    assignedToName: 'Aarav Sharma',
    assignedToId: 'u-admin',
    detectedAt: new Date(Date.now() - 48 * 3600_000).toISOString(),
    acknowledgedAt: new Date(Date.now() - 48 * 3600_000 + 4 * 60_000).toISOString(),
    resolvedAt: new Date(Date.now() - 48 * 3600_000 + 24 * 60_000).toISOString(),
    updatedAt: new Date(Date.now() - 48 * 3600_000 + 24 * 60_000).toISOString(),
  },
];

const demoDetails: Record<string, IncidentDetail> = {
  'inc-101': {
    incident: demoIncidents[0],
    timeline: [
      {
        id: 'ev-1',
        eventType: 'INCIDENT_DETECTED',
        actorName: 'OpsPilot Engine',
        payloadJson: '{"triggerMetric":"ERROR_RATE","errorRate":42.8}',
        createdAt: demoIncidents[0].detectedAt,
      },
      {
        id: 'ev-2',
        eventType: 'ENGINEER_ASSIGNED',
        actorName: 'Aarav Sharma',
        payloadJson: '{"assigneeName":"Priya Nair"}',
        createdAt: demoIncidents[0].acknowledgedAt!,
      },
    ],
    comments: [
      {
        id: 'cmt-1',
        userId: 'u-eng',
        authorName: 'Priya Nair',
        comment: 'Observed active PostgreSQL connections pinned at max_pool_size=20 during flash sale traffic.',
        createdAt: new Date(Date.now() - 6 * 60_000).toISOString(),
      },
    ],
    latestAnalysis: {
      id: 'ana-101',
      incidentId: 'inc-101',
      status: 'COMPLETED',
      summary: 'Payment service degradation driven by database connection pool exhaustion and cascading latency to order-service.',
      rootCause: 'Database connection pool exhaustion',
      confidence: 0.91,
      modelUsed: 'opspilot-deterministic-correlator-v1',
      evidence: [
        'HikariPool-1 connection acquisition timeout (5000ms)',
        'Error rate spiked to 42.8% with avg latency 5200ms',
        'Correlated trace-pay-8891 delay in order-service',
      ],
      recommendations: [
        {
          id: 'rec-1',
          title: 'Inspect active database locks & slow queries',
          description: 'Run pg_stat_activity to identify long-running transactions holding payment connections.',
          category: 'DATABASE',
          priority: 'CRITICAL',
          status: 'SUGGESTED',
          updatedAt: new Date().toISOString(),
        },
        {
          id: 'rec-2',
          title: 'Tune HikariCP pool bounds & statement timeout',
          description: 'Verify maximum-pool-size and add leak-detection-threshold=2000ms before scaling replicas.',
          category: 'CONFIGURATION',
          priority: 'HIGH',
          status: 'APPLIED',
          updatedAt: new Date().toISOString(),
        },
      ],
      createdAt: new Date(Date.now() - 7 * 60_000).toISOString(),
    },
  },
};

let demoLogs: TelemetryLog[] = [
  {
    id: 'log-1',
    eventId: 'evt-pay-1001',
    serviceId: 'svc-pay',
    serviceName: 'payment-service',
    eventType: 'ERROR',
    traceId: 'trace-pay-8891',
    requestId: 'req-4101',
    message: 'HikariPool-1 - Connection is not available, request timed out after 5000ms',
    httpStatus: 503,
    responseTimeMs: 5210,
    occurredAt: new Date(Date.now() - 12 * 60_000).toISOString(),
    processed: true,
  },
  {
    id: 'log-2',
    eventId: 'evt-pay-1002',
    serviceId: 'svc-pay',
    serviceName: 'payment-service',
    eventType: 'ERROR',
    traceId: 'trace-pay-8892',
    requestId: 'req-4102',
    message: 'Database connection timeout while acquiring JDBC connection (pool usage 98%)',
    httpStatus: 503,
    responseTimeMs: 5180,
    occurredAt: new Date(Date.now() - 9 * 60_000).toISOString(),
    processed: true,
  },
  {
    id: 'log-3',
    eventId: 'evt-ord-2001',
    serviceId: 'svc-order',
    serviceName: 'order-service',
    eventType: 'WARN',
    traceId: 'trace-pay-8891',
    requestId: 'req-4105',
    message: 'Upstream call to payment-service exceeded 3000ms SLA',
    httpStatus: 504,
    responseTimeMs: 3420,
    occurredAt: new Date(Date.now() - 8 * 60_000).toISOString(),
    processed: true,
  },
  {
    id: 'log-4',
    eventId: 'evt-usr-3001',
    serviceId: 'svc-user',
    serviceName: 'user-service',
    eventType: 'INFO',
    traceId: 'trace-usr-104',
    requestId: 'req-2011',
    message: 'JWT session validated cleanly',
    httpStatus: 200,
    responseTimeMs: 52,
    occurredAt: new Date(Date.now() - 5 * 60_000).toISOString(),
    processed: true,
  },
];

let demoAudit: AuditLogItem[] = [
  {
    id: 'aud-1',
    action: 'INCIDENT_AUTO_CREATED',
    resourceType: 'INCIDENT',
    resourceId: 'INC-101',
    details: 'payment-service: Elevated API failure burst (42.8% error rate)',
    createdAt: new Date(Date.now() - 12 * 60_000).toISOString(),
  },
  {
    id: 'aud-2',
    action: 'AI_ANALYSIS_TRIGGERED',
    resourceType: 'INCIDENT',
    resourceId: 'INC-101',
    details: 'Status=COMPLETED (confidence=0.91)',
    createdAt: new Date(Date.now() - 7 * 60_000).toISOString(),
  },
];

function isDemoMode(): boolean {
  return localStorage.getItem('opspilot_token') === DEMO_TOKEN;
}

let onUnauthorized: (() => void) | null = null;

export function setUnauthorizedHandler(handler: (() => void) | null): void {
  onUnauthorized = handler;
}

async function request<T>(path: string, init: RequestInit = {}): Promise<T> {
  const token = localStorage.getItem('opspilot_token');
  const headers: Record<string, string> = {
    'Content-Type': 'application/json',
    ...(init.headers as Record<string, string> | undefined),
  };
  if (token) {
    headers.Authorization = `Bearer ${token}`;
  }
  const res = await fetch(`${API_BASE}${path}`, { ...init, headers });
  if (!res.ok) {
    if (res.status === 401 && path !== '/api/v1/auth/login') {
      onUnauthorized?.();
    }
    const errText = await res.text();
    let parsedMessage = errText;
    try {
      const json = JSON.parse(errText) as { message?: string };
      if (json.message) parsedMessage = json.message;
    } catch {
      // keep raw text
    }
    throw new Error(parsedMessage || `Request failed with status ${res.status}`);
  }
  return res.json() as Promise<T>;
}

export const api = {
  async login(email: string, password: string): Promise<AuthResponse> {
    return request<AuthResponse>('/api/v1/auth/login', {
      method: 'POST',
      body: JSON.stringify({ email, password }),
    });
  },

  async loginDemo(): Promise<AuthResponse> {
    return { token: DEMO_TOKEN, user: DEMO_USERS[0] };
  },

  async listServices(): Promise<ServiceItem[]> {
    if (isDemoMode()) return [...demoServices];
    return request<ServiceItem[]>('/api/v1/services');
  },

  async registerService(payload: { name: string; environment: string; description: string }): Promise<ServiceItem> {
    if (isDemoMode()) {
      const created: ServiceItem = {
        id: `svc-${Date.now()}`,
        name: payload.name.toLowerCase(),
        environment: payload.environment.toLowerCase(),
        description: payload.description,
        healthStatus: 'HEALTHY',
        errorRate: 0,
        avgLatencyMs: 75,
        cpuUsage: 18,
        memoryUsage: 32,
        lastHeartbeatAt: new Date().toISOString(),
        createdAt: new Date().toISOString(),
      };
      demoServices = [...demoServices, created];
      return created;
    }
    return request<ServiceItem>('/api/v1/services', { method: 'POST', body: JSON.stringify(payload) });
  },

  async listIncidents(status?: IncidentStatus): Promise<IncidentSummary[]> {
    if (isDemoMode()) {
      return status ? demoIncidents.filter((i) => i.status === status) : [...demoIncidents];
    }
    const qs = status ? `?status=${status}` : '';
    return request<IncidentSummary[]>(`/api/v1/incidents${qs}`);
  },

  async createIncident(payload: {
    serviceId: string;
    title: string;
    description: string;
    severity: IncidentSeverity;
  }): Promise<IncidentSummary> {
    if (isDemoMode()) {
      const svc = demoServices.find((s) => s.id === payload.serviceId) ?? demoServices[0];
      const maxNum = demoIncidents.reduce((max, i) => {
        const num = Number.parseInt(i.incidentKey.replace('INC-', ''), 10);
        return Number.isFinite(num) && num > max ? num : max;
      }, 100);
      const inc: IncidentSummary = {
        id: `inc-${Date.now()}`,
        incidentKey: `INC-${maxNum + 1}`,
        serviceId: svc.id,
        serviceName: svc.name,
        title: payload.title,
        description: payload.description,
        severity: payload.severity,
        status: 'OPEN',
        triggerMetric: 'MANUAL',
        errorRate: svc.errorRate,
        avgLatencyMs: svc.avgLatencyMs,
        detectedAt: new Date().toISOString(),
        updatedAt: new Date().toISOString(),
      };
      demoIncidents = [inc, ...demoIncidents];
      return inc;
    }
    return request<IncidentSummary>('/api/v1/incidents', { method: 'POST', body: JSON.stringify(payload) });
  },

  async getIncidentDetail(id: string): Promise<IncidentDetail> {
    if (isDemoMode()) {
      const found = demoDetails[id];
      if (found) return found;
      const summary = demoIncidents.find((i) => i.id === id) ?? demoIncidents[0];
      return {
        incident: summary,
        timeline: [
          {
            id: `ev-${Date.now()}`,
            eventType: 'INCIDENT_CREATED',
            actorName: 'OpsPilot Engine',
            createdAt: summary.detectedAt,
          },
        ],
        comments: [],
        latestAnalysis: null,
      };
    }
    return request<IncidentDetail>(`/api/v1/incidents/${id}`);
  },

  async updateIncidentStatus(id: string, status: IncidentStatus, note?: string): Promise<IncidentSummary> {
    if (isDemoMode()) {
      demoIncidents = demoIncidents.map((inc) => {
        if (inc.id !== id) return inc;
        const updated: IncidentSummary = {
          ...inc,
          status,
          updatedAt: new Date().toISOString(),
          acknowledgedAt:
            status === 'INVESTIGATING' && !inc.acknowledgedAt ? new Date().toISOString() : inc.acknowledgedAt,
          resolvedAt:
            status === 'RESOLVED' || status === 'CLOSED'
              ? inc.resolvedAt ?? new Date().toISOString()
              : null,
        };
        if (demoDetails[id]) {
          demoDetails[id].incident = updated;
          demoDetails[id].timeline.push({
            id: `ev-${Date.now()}`,
            eventType: 'STATUS_CHANGED',
            actorName: 'Aarav Sharma',
            payloadJson: JSON.stringify({ to: status, note }),
            createdAt: new Date().toISOString(),
          });
        }
        return updated;
      });
      const target = demoIncidents.find((i) => i.id === id);
      if (target && (status === 'RESOLVED' || status === 'CLOSED')) {
        const hasOtherActive = demoIncidents.some(
          (i) => i.id !== id && i.serviceId === target.serviceId && i.status !== 'RESOLVED' && i.status !== 'CLOSED'
        );
        if (!hasOtherActive) {
          demoServices = demoServices.map((s) =>
            s.id === target.serviceId ? { ...s, healthStatus: 'HEALTHY', errorRate: 0, avgLatencyMs: 0 } : s
          );
        }
      }
      return target!;
    }
    return request<IncidentSummary>(`/api/v1/incidents/${id}/status`, {
      method: 'PATCH',
      body: JSON.stringify({ status, note }),
    });
  },

  async assignIncident(id: string, assigneeUserId: string): Promise<IncidentSummary> {
    if (isDemoMode()) {
      const assignee = DEMO_USERS.find((u) => u.id === assigneeUserId) ?? DEMO_USERS[1];
      demoIncidents = demoIncidents.map((inc) =>
        inc.id === id ? { ...inc, assignedToId: assignee.id, assignedToName: assignee.name, status: 'INVESTIGATING' } : inc
      );
      if (demoDetails[id]) {
        demoDetails[id].incident = demoIncidents.find((i) => i.id === id)!;
      }
      return demoIncidents.find((i) => i.id === id)!;
    }
    return request<IncidentSummary>(`/api/v1/incidents/${id}/assign`, {
      method: 'POST',
      body: JSON.stringify({ assigneeUserId }),
    });
  },

  async addComment(id: string, comment: string): Promise<void> {
    if (isDemoMode()) {
      if (demoDetails[id]) {
        demoDetails[id].comments.push({
          id: `cmt-${Date.now()}`,
          userId: 'u-admin',
          authorName: 'Aarav Sharma',
          comment,
          createdAt: new Date().toISOString(),
        });
      }
      return;
    }
    await request(`/api/v1/incidents/${id}/comments`, {
      method: 'POST',
      body: JSON.stringify({ comment }),
    });
  },

  async triggerAiAnalysis(id: string): Promise<AiAnalysis> {
    if (isDemoMode()) {
      if (!demoDetails[id]) {
        demoDetails[id] = await this.getIncidentDetail(id);
      }
      const inc = demoDetails[id].incident;
      const analysis: AiAnalysis =
        id === 'inc-101' && demoDetails['inc-101'].latestAnalysis
          ? demoDetails['inc-101'].latestAnalysis
          : {
              id: `ana-${Date.now()}`,
              incidentId: inc.id,
              status: 'COMPLETED',
              summary: `${inc.serviceName} is experiencing degradation (${inc.errorRate ?? 0}% error rate, ${inc.avgLatencyMs ?? 0} ms avg latency).`,
              rootCause: inc.description || `Elevated failure signals in ${inc.serviceName}`,
              confidence: 0.84,
              modelUsed: 'opspilot-deterministic-correlator-v1',
              evidence: [
                `Incident ${inc.incidentKey} triggered on ${inc.triggerMetric ?? 'ERROR_RATE'}`,
                `Observed error rate at ${inc.errorRate ?? 0}%`,
              ],
              recommendations: [
                {
                  id: `rec-${Date.now()}`,
                  title: `Inspect recent logs and dependencies for ${inc.serviceName}`,
                  description: 'Verify upstream timeouts, pool limits, and recent deployments.',
                  category: 'INVESTIGATION',
                  priority: 'HIGH',
                  status: 'SUGGESTED',
                  updatedAt: new Date().toISOString(),
                },
              ],
              createdAt: new Date().toISOString(),
            };
      demoDetails[id].latestAnalysis = analysis;
      return analysis;
    }
    return request<AiAnalysis>(`/api/v1/incidents/${id}/analyze`, { method: 'POST' });
  },

  async updateRecommendation(id: string, status: RecommendationStatus): Promise<RecommendationItem> {
    if (isDemoMode()) {
      for (const detail of Object.values(demoDetails)) {
        if (!detail.latestAnalysis) continue;
        const target = detail.latestAnalysis.recommendations.find((r) => r.id === id);
        if (target) {
          target.status = status;
          target.updatedAt = new Date().toISOString();
          return { ...target };
        }
      }
      throw new Error('Recommendation not found');
    }
    return request<RecommendationItem>(`/api/v1/recommendations/${id}`, {
      method: 'PATCH',
      body: JSON.stringify({ status }),
    });
  },

  async searchLogs(query?: string, serviceId?: string): Promise<TelemetryLog[]> {
    if (isDemoMode()) {
      return demoLogs.filter((l) => {
        const svcMatch = !serviceId || l.serviceId === serviceId;
        const q = (query ?? '').trim().toLowerCase();
        const qMatch =
          !q ||
          l.message.toLowerCase().includes(q) ||
          (l.traceId ?? '').toLowerCase().includes(q) ||
          l.eventId.toLowerCase().includes(q) ||
          l.serviceName.toLowerCase().includes(q);
        return svcMatch && qMatch;
      });
    }
    const params = new URLSearchParams();
    if (query) params.set('query', query);
    if (serviceId) params.set('serviceId', serviceId);
    return request<TelemetryLog[]>(`/api/v1/telemetry/logs?${params.toString()}`);
  },

  async ingestSimulatedFailure(): Promise<void> {
    if (isDemoMode()) {
      const ts = new Date().toISOString();
      demoLogs = [
        {
          id: `log-${Date.now()}`,
          eventId: `evt-sim-${Date.now()}`,
          serviceId: 'svc-pay',
          serviceName: 'payment-service',
          eventType: 'ERROR',
          traceId: 'trace-pay-9940',
          requestId: `req-${Math.floor(Math.random() * 9000)}`,
          message: 'Simulated HikariPool-1 connection timeout during burst checkout load',
          httpStatus: 503,
          responseTimeMs: 5340,
          occurredAt: ts,
          processed: true,
        },
        ...demoLogs,
      ];
      demoAudit = [
        {
          id: `aud-${Date.now()}`,
          action: 'TELEMETRY_SIMULATED',
          resourceType: 'SERVICE',
          resourceId: 'payment-service',
          details: 'Simulated production database timeout event ingested',
          createdAt: ts,
        },
        ...demoAudit,
      ];
      return;
    }
    const ts = Date.now();
    for (let i = 1; i <= 3; i += 1) {
      await request('/api/v1/telemetry/events', {
        method: 'POST',
        body: JSON.stringify({
          eventId: `evt-sim-${ts}-${i}`,
          serviceName: 'payment-service',
          eventType: 'ERROR',
          traceId: `trace-sim-${ts}`,
          requestId: `req-${ts}-${i}`,
          message: 'Simulated HikariPool-1 - Database connection timeout',
          metadata: { environment: 'production', httpStatus: 503, responseTimeMs: 5250 },
        }),
      });
    }
  },

  async getAnalytics(): Promise<AnalyticsOverview> {
    if (isDemoMode()) {
      const active = demoIncidents.filter((i) => i.status !== 'RESOLVED' && i.status !== 'CLOSED').length;
      const critical = demoIncidents.filter(
        (i) => i.severity === 'CRITICAL' && i.status !== 'RESOLVED' && i.status !== 'CLOSED'
      ).length;
      const resolved = demoIncidents.filter((i) => i.status === 'RESOLVED' || i.status === 'CLOSED').length;
      const healthy = demoServices.filter((s) => s.healthStatus === 'HEALTHY').length;

      const ackDurations = demoIncidents
        .filter((i) => i.acknowledgedAt)
        .map((i) => (Date.parse(i.acknowledgedAt!) - Date.parse(i.detectedAt)) / 60_000);
      const resDurations = demoIncidents
        .filter((i) => (i.status === 'RESOLVED' || i.status === 'CLOSED') && i.resolvedAt)
        .map((i) => (Date.parse(i.resolvedAt!) - Date.parse(i.detectedAt)) / 60_000);
      const mtta = ackDurations.length
        ? Math.round((ackDurations.reduce((a, b) => a + b, 0) / ackDurations.length) * 10) / 10
        : 0;
      const mttr = resDurations.length
        ? Math.round((resDurations.reduce((a, b) => a + b, 0) / resDurations.length) * 10) / 10
        : 0;
      const analyzedCount = demoIncidents.filter((i) => demoDetails[i.id]?.latestAnalysis).length;
      const aiCompletion = demoIncidents.length
        ? Math.round((analyzedCount / demoIncidents.length) * 1000) / 10
        : 100;

      return {
        totalIncidents: demoIncidents.length,
        activeIncidents: active,
        criticalIncidents: critical,
        resolvedIncidents: resolved,
        mttaMinutes: mtta,
        mttrMinutes: mttr,
        serviceAvailabilityPct: Math.round((healthy / demoServices.length) * 1000) / 10,
        aiAnalysisCompletionRatePct: aiCompletion,
        problematicServices: demoServices.map((s) => ({
          serviceName: s.name,
          incidentCount: demoIncidents.filter((i) => i.serviceId === s.id).length,
          errorRate: s.errorRate,
        })),
        dailyTrends: [
          { date: new Date(Date.now() - 48 * 3600_000).toISOString().slice(0, 10), incidents: 1, resolved: 1 },
          { date: new Date().toISOString().slice(0, 10), incidents: 1, resolved: 0 },
        ],
      };
    }
    return request<AnalyticsOverview>('/api/v1/analytics/overview');
  },

  async listTeam(): Promise<UserSummary[]> {
    if (isDemoMode()) return DEMO_USERS;
    return request<UserSummary[]>('/api/v1/team/members');
  },

  async listAuditLogs(): Promise<AuditLogItem[]> {
    if (isDemoMode()) return [...demoAudit];
    return request<AuditLogItem[]>('/api/v1/audit');
  },

  async getPostmortem(id: string): Promise<PostmortemReport> {
    if (isDemoMode()) {
      const detail = await this.getIncidentDetail(id);
      const inc = detail.incident;
      const ai = detail.latestAnalysis;
      const ttaSeconds = inc.acknowledgedAt
        ? Math.max(0, Math.round((Date.parse(inc.acknowledgedAt) - Date.parse(inc.detectedAt)) / 1000))
        : null;
      const ttrSeconds = inc.resolvedAt
        ? Math.max(0, Math.round((Date.parse(inc.resolvedAt) - Date.parse(inc.detectedAt)) / 1000))
        : null;
      const rootCause = ai?.rootCause ?? 'Pending investigation';
      const recs = ai?.recommendations.map((r) => `[${r.status}] ${r.title}`) ?? [];
      const markdownReport = [
        `# Incident Postmortem: ${inc.incidentKey}`,
        `- **Service:** ${inc.serviceName}`,
        `- **Title:** ${inc.title}`,
        `- **Severity / Status:** ${inc.severity} / ${inc.status}`,
        `- **Detected At (UTC):** ${inc.detectedAt}`,
        `- **Time to Acknowledge:** ${ttaSeconds != null ? `${ttaSeconds}s` : 'N/A'}`,
        `- **Time to Resolve:** ${ttrSeconds != null ? `${ttrSeconds}s` : 'Open'}`,
        '',
        '## Suspected Root Cause',
        rootCause,
        '',
        '## Action Items',
        ...(recs.length ? recs.map((r) => `- ${r}`) : ['- No recommendations recorded.']),
      ].join('\n');
      return {
        incidentKey: inc.incidentKey,
        serviceName: inc.serviceName,
        title: inc.title,
        severity: inc.severity,
        status: inc.status,
        timeToAcknowledgeSeconds: ttaSeconds,
        timeToResolveSeconds: ttrSeconds,
        rootCause,
        confidence: ai?.confidence ?? null,
        recommendations: recs,
        markdownReport,
        generatedAt: new Date().toISOString(),
      };
    }
    return request<PostmortemReport>(`/api/v1/incidents/${id}/postmortem`);
  },
};
