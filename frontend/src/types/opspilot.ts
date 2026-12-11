export type Role = 'ADMIN' | 'ENGINEER' | 'VIEWER';

export type ServiceHealthStatus = 'HEALTHY' | 'DEGRADED' | 'CRITICAL' | 'UNKNOWN';
export type IncidentSeverity = 'LOW' | 'MEDIUM' | 'HIGH' | 'CRITICAL';
export type IncidentStatus = 'OPEN' | 'INVESTIGATING' | 'MITIGATED' | 'RESOLVED' | 'CLOSED';
export type RecommendationStatus = 'SUGGESTED' | 'APPLIED' | 'VERIFIED' | 'DISMISSED';

export interface UserSummary {
  id: string;
  name: string;
  email: string;
  role: Role;
  organizationId: string;
  organizationName?: string | null;
}

export interface AuthResponse {
  token: string;
  user: UserSummary;
}

export interface ServiceItem {
  id: string;
  name: string;
  environment: string;
  description?: string;
  healthStatus: ServiceHealthStatus;
  errorRate: number;
  avgLatencyMs: number;
  cpuUsage: number;
  memoryUsage: number;
  lastHeartbeatAt: string;
  createdAt: string;
}

export interface IncidentSummary {
  id: string;
  incidentKey: string;
  serviceId: string;
  serviceName: string;
  title: string;
  description?: string;
  severity: IncidentSeverity;
  status: IncidentStatus;
  triggerMetric?: string;
  errorRate?: number;
  avgLatencyMs?: number;
  assignedToName?: string | null;
  assignedToId?: string | null;
  detectedAt: string;
  acknowledgedAt?: string | null;
  resolvedAt?: string | null;
  updatedAt: string;
}

export interface TimelineEvent {
  id: string;
  eventType: string;
  actorName: string;
  payloadJson?: string;
  createdAt: string;
}

export interface IncidentComment {
  id: string;
  userId: string;
  authorName: string;
  comment: string;
  createdAt: string;
}

export interface RecommendationItem {
  id: string;
  title: string;
  description: string;
  category: string;
  priority: string;
  status: RecommendationStatus;
  feedbackNote?: string | null;
  updatedAt: string;
}

export interface AiAnalysis {
  id: string;
  incidentId: string;
  status: 'PENDING' | 'COMPLETED' | 'FAILED_FALLBACK';
  summary: string;
  rootCause: string;
  confidence: number;
  modelUsed: string;
  evidence: string[];
  recommendations: RecommendationItem[];
  createdAt: string;
}

export interface IncidentDetail {
  incident: IncidentSummary;
  timeline: TimelineEvent[];
  comments: IncidentComment[];
  latestAnalysis: AiAnalysis | null;
}

export interface PostmortemReport {
  incidentKey: string;
  serviceName: string;
  title: string;
  severity: IncidentSeverity;
  status: IncidentStatus;
  timeToAcknowledgeSeconds?: number | null;
  timeToResolveSeconds?: number | null;
  rootCause: string;
  confidence?: number | null;
  recommendations: string[];
  markdownReport: string;
  generatedAt: string;
}

export interface TelemetryLog {
  id: string;
  eventId: string;
  serviceId: string;
  serviceName: string;
  eventType: 'INFO' | 'WARN' | 'ERROR' | 'METRIC' | 'TRACE';
  traceId?: string;
  requestId?: string;
  message: string;
  httpStatus?: number;
  responseTimeMs?: number;
  occurredAt: string;
  processed: boolean;
}

export interface AnalyticsOverview {
  totalIncidents: number;
  activeIncidents: number;
  criticalIncidents: number;
  resolvedIncidents: number;
  mttaMinutes: number;
  mttrMinutes: number;
  serviceAvailabilityPct: number;
  aiAnalysisCompletionRatePct: number;
  problematicServices: { serviceName: string; incidentCount: number; errorRate: number }[];
  dailyTrends: { date: string; incidents: number; resolved: number }[];
}

export interface AuditLogItem {
  id: string;
  action: string;
  resourceType: string;
  resourceId?: string;
  details?: string;
  createdAt: string;
}
