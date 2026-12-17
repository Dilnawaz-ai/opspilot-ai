import React, { useEffect, useState } from 'react';
import { ArrowLeft, Brain, CheckCircle2, Download, MessageSquare, Sparkles } from 'lucide-react';
import { StatusBadge } from '../components/StatusBadge';
import { api } from '../services/api';
import { IncidentDetail, IncidentStatus, PostmortemReport, Role, UserSummary } from '../types/opspilot';

interface IncidentDetailPageProps {
  incidentId: string;
  role: Role;
  team: UserSummary[];
  onBack: () => void;
  onUpdated: () => void;
}

export const IncidentDetailPage: React.FC<IncidentDetailPageProps> = ({
  incidentId,
  role,
  team,
  onBack,
  onUpdated,
}) => {
  const [detail, setDetail] = useState<IncidentDetail | null>(null);
  const [postmortem, setPostmortem] = useState<PostmortemReport | null>(null);
  const [comment, setComment] = useState('');
  const [analyzing, setAnalyzing] = useState(false);
  const [error, setError] = useState<string | null>(null);

  const load = async () => {
    try {
      setError(null);
      const data = await api.getIncidentDetail(incidentId);
      setDetail(data);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load incident details.');
    }
  };

  useEffect(() => {
    void load();
  }, [incidentId]);

  if (!detail) {
    return error ? (
      <div className="rounded-lg border border-rose-500/40 bg-rose-500/10 p-4 text-xs text-rose-200">
        {error}
      </div>
    ) : (
      <div className="text-sm text-slate-400">Loading incident investigation...</div>
    );
  }

  const { incident, timeline, comments, latestAnalysis } = detail;

  const handleStatusChange = async (status: IncidentStatus) => {
    try {
      setError(null);
      await api.updateIncidentStatus(incident.id, status, `Updated via OpsPilot UI to ${status}`);
      await load();
      onUpdated();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to update incident status.');
    }
  };

  const handleAssign = async (userId: string) => {
    if (!userId) return;
    try {
      setError(null);
      await api.assignIncident(incident.id, userId);
      await load();
      onUpdated();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to assign engineer.');
    }
  };

  const handleAnalyze = async () => {
    setAnalyzing(true);
    setError(null);
    try {
      await api.triggerAiAnalysis(incident.id);
      await load();
      onUpdated();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to run AI analysis.');
    } finally {
      setAnalyzing(false);
    }
  };

  const handleComment = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!comment.trim()) return;
    try {
      setError(null);
      await api.addComment(incident.id, comment);
      setComment('');
      await load();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to post comment.');
    }
  };

  const handleVerifyRec = async (recId: string) => {
    try {
      setError(null);
      await api.updateRecommendation(recId, 'VERIFIED');
      await load();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to verify recommendation.');
    }
  };

  const handleExportPostmortem = async () => {
    try {
      setError(null);
      const report = await api.getPostmortem(incident.id);
      setPostmortem(report);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to export postmortem.');
    }
  };

  return (
    <div className="space-y-6">
      <button
        onClick={onBack}
        className="inline-flex items-center gap-2 text-xs font-medium text-slate-400 hover:text-white"
      >
        <ArrowLeft className="h-4 w-4" />
        Back to Incidents
      </button>

      {error && (
        <div className="rounded-lg border border-rose-500/40 bg-rose-500/10 px-4 py-2.5 text-xs text-rose-200">
          {error}
        </div>
      )}

      <div className="rounded-xl border border-panelBorder bg-panel p-6">
        <div className="flex flex-wrap items-start justify-between gap-4">
          <div>
            <div className="flex items-center gap-2.5">
              <span className="font-mono text-sm font-bold text-indigo-300">{incident.incidentKey}</span>
              <StatusBadge value={incident.severity} />
              <StatusBadge value={incident.status} />
            </div>
            <h2 className="mt-2 text-lg font-bold text-white">{incident.title}</h2>
            <p className="mt-1 text-sm text-slate-400">{incident.description}</p>
          </div>

          <div className="flex flex-wrap items-center gap-2">
            <button
              onClick={() => void handleExportPostmortem()}
              className="inline-flex items-center gap-1.5 rounded-lg border border-indigo-500/40 bg-indigo-500/15 px-3 py-1.5 text-xs font-semibold text-indigo-200 hover:bg-indigo-500/25"
            >
              <Download className="h-3.5 w-3.5" />
              Export Postmortem
            </button>
            {role !== 'VIEWER' && (
              <>
                <select
                  value={incident.assignedToId ?? ''}
                  onChange={(e) => void handleAssign(e.target.value)}
                  className="rounded-lg border border-panelBorder bg-slate-900 px-3 py-1.5 text-xs text-white"
                >
                  <option value="">Assign engineer...</option>
                  {team.map((m) => (
                    <option key={m.id} value={m.id}>
                      {m.name} ({m.role})
                    </option>
                  ))}
                </select>

                <button
                  onClick={() => void handleStatusChange('MITIGATED')}
                  disabled={incident.status === 'MITIGATED' || incident.status === 'RESOLVED' || incident.status === 'CLOSED'}
                  className="rounded-lg border border-amber-500/40 bg-amber-500/15 px-3 py-1.5 text-xs font-semibold text-amber-200 hover:bg-amber-500/25 disabled:opacity-40"
                >
                  Mark Mitigated
                </button>
                <button
                  onClick={() => void handleStatusChange('RESOLVED')}
                  disabled={incident.status === 'RESOLVED' || incident.status === 'CLOSED'}
                  className="rounded-lg bg-emerald-600 px-3 py-1.5 text-xs font-semibold text-white hover:bg-emerald-500 disabled:opacity-40"
                >
                  Resolve Incident
                </button>
              </>
            )}
          </div>
        </div>
      </div>

      {postmortem && (
        <div className="rounded-xl border border-indigo-500/40 bg-panel p-5">
          <div className="mb-2 flex items-center justify-between">
            <h3 className="text-sm font-semibold text-white">
              Postmortem Report — {postmortem.incidentKey}
            </h3>
            <button
              onClick={() => setPostmortem(null)}
              className="text-xs text-slate-400 hover:text-white"
            >
              Close
            </button>
          </div>
          <pre className="overflow-x-auto rounded-lg border border-panelBorder bg-slate-900/80 p-4 font-mono text-xs text-slate-200">
            {postmortem.markdownReport}
          </pre>
        </div>
      )}

      <div className="grid grid-cols-1 gap-6 lg:grid-cols-3">
        <div className="space-y-4 rounded-xl border border-indigo-500/30 bg-panel p-5 lg:col-span-2">
          <div className="flex items-center justify-between">
            <div className="flex items-center gap-2">
              <Brain className="h-5 w-5 text-indigo-400" />
              <h3 className="text-sm font-semibold text-white">AI Root Cause Analysis & Recommendations</h3>
            </div>
            {role !== 'VIEWER' && (
              <button
                onClick={() => void handleAnalyze()}
                disabled={analyzing}
                className="inline-flex items-center gap-1.5 rounded-lg bg-indigo-600 px-3 py-1.5 text-xs font-semibold text-white hover:bg-indigo-500 disabled:opacity-50"
              >
                <Sparkles className="h-3.5 w-3.5" />
                {analyzing ? 'Analyzing...' : 'Run AI Investigation'}
              </button>
            )}
          </div>

          {latestAnalysis ? (
            <div className="space-y-4">
              <div className="rounded-lg border border-panelBorder bg-slate-900/70 p-4">
                <div className="flex items-center justify-between">
                  <span className="text-xs font-semibold uppercase tracking-wide text-indigo-300">
                    Suspected Root Cause ({Math.round((latestAnalysis.confidence ?? 0) * 100)}% confidence)
                  </span>
                  <StatusBadge value={latestAnalysis.status} />
                </div>
                <p className="mt-1.5 text-base font-bold text-white">{latestAnalysis.rootCause}</p>
                <p className="mt-1 text-xs text-slate-300">{latestAnalysis.summary}</p>
                <p className="mt-2 text-[11px] text-amber-300/90">
                  AI recommendations are hypotheses; engineers must verify them before applying production changes.
                </p>
              </div>

              <div>
                <h4 className="mb-2 text-xs font-semibold uppercase tracking-wider text-slate-400">
                  Correlated Evidence
                </h4>
                <ul className="space-y-1.5 text-xs text-slate-300">
                  {latestAnalysis.evidence.map((item, idx) => (
                    <li key={idx} className="rounded border border-panelBorder bg-slate-900/40 px-3 py-2 font-mono">
                      • {item}
                    </li>
                  ))}
                </ul>
              </div>

              <div>
                <h4 className="mb-2 text-xs font-semibold uppercase tracking-wider text-slate-400">
                  Actionable Recommendations
                </h4>
                <div className="space-y-2.5">
                  {latestAnalysis.recommendations.map((rec) => (
                    <div
                      key={rec.id}
                      className="flex items-start justify-between gap-3 rounded-lg border border-panelBorder bg-slate-900/50 p-3"
                    >
                      <div>
                        <div className="flex items-center gap-2">
                          <span className="text-sm font-semibold text-white">{rec.title}</span>
                          <StatusBadge value={rec.priority} />
                          <StatusBadge value={rec.status} />
                        </div>
                        <p className="mt-1 text-xs text-slate-400">{rec.description}</p>
                      </div>
                      {role !== 'VIEWER' && rec.status !== 'VERIFIED' && (
                        <button
                          onClick={() => void handleVerifyRec(rec.id)}
                          className="inline-flex shrink-0 items-center gap-1 rounded border border-emerald-500/40 px-2.5 py-1 text-xs font-medium text-emerald-300 hover:bg-emerald-500/15"
                        >
                          <CheckCircle2 className="h-3.5 w-3.5" />
                          Verify
                        </button>
                      )}
                    </div>
                  ))}
                </div>
              </div>
            </div>
          ) : (
            <p className="text-xs text-slate-400">
              No AI investigation run yet. Click &ldquo;Run AI Investigation&rdquo; to correlate logs and metrics.
            </p>
          )}
        </div>

        <div className="space-y-6">
          <div className="rounded-xl border border-panelBorder bg-panel p-5">
            <h3 className="mb-3 text-sm font-semibold text-white">Activity Timeline</h3>
            <div className="space-y-3">
              {timeline.map((ev) => (
                <div key={ev.id} className="border-l-2 border-indigo-500/40 pl-3 text-xs">
                  <div className="font-semibold text-slate-200">{ev.eventType}</div>
                  <div className="text-slate-400">
                    {ev.actorName} • {new Date(ev.createdAt).toLocaleTimeString()}
                  </div>
                </div>
              ))}
            </div>
          </div>

          <div className="rounded-xl border border-panelBorder bg-panel p-5">
            <div className="mb-3 flex items-center gap-2">
              <MessageSquare className="h-4 w-4 text-slate-400" />
              <h3 className="text-sm font-semibold text-white">Engineer Notes</h3>
            </div>
            <div className="mb-4 space-y-2.5">
              {comments.map((c) => (
                <div key={c.id} className="rounded-lg bg-slate-900/70 p-3 text-xs">
                  <div className="font-semibold text-indigo-300">{c.authorName}</div>
                  <p className="mt-1 text-slate-200">{c.comment}</p>
                </div>
              ))}
            </div>
            {role !== 'VIEWER' && (
              <form onSubmit={handleComment} className="space-y-2">
                <textarea
                  value={comment}
                  onChange={(e) => setComment(e.target.value)}
                  placeholder="Add investigation finding..."
                  rows={2}
                  className="w-full rounded-lg border border-panelBorder bg-slate-900 p-2.5 text-xs text-white focus:border-indigo-500 focus:outline-none"
                />
                <button
                  type="submit"
                  className="w-full rounded-lg bg-slate-800 py-1.5 text-xs font-semibold text-white hover:bg-slate-700"
                >
                  Post Comment
                </button>
              </form>
            )}
          </div>
        </div>
      </div>
    </div>
  );
};
