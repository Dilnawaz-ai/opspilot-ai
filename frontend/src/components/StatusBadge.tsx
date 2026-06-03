import React from 'react';

interface Props {
  value: string;
}

const STYLES: Record<string, string> = {
  HEALTHY: 'bg-emerald-500/15 text-emerald-300 border-emerald-500/30',
  RESOLVED: 'bg-emerald-500/15 text-emerald-300 border-emerald-500/30',
  VERIFIED: 'bg-emerald-500/15 text-emerald-300 border-emerald-500/30',
  COMPLETED: 'bg-emerald-500/15 text-emerald-300 border-emerald-500/30',
  DEGRADED: 'bg-amber-500/15 text-amber-300 border-amber-500/30',
  HIGH: 'bg-amber-500/15 text-amber-300 border-amber-500/30',
  INVESTIGATING: 'bg-sky-500/15 text-sky-300 border-sky-500/30',
  APPLIED: 'bg-sky-500/15 text-sky-300 border-sky-500/30',
  CRITICAL: 'bg-rose-500/15 text-rose-300 border-rose-500/30',
  OPEN: 'bg-rose-500/15 text-rose-300 border-rose-500/30',
  ERROR: 'bg-rose-500/15 text-rose-300 border-rose-500/30',
  WARN: 'bg-amber-500/15 text-amber-300 border-amber-500/30',
  INFO: 'bg-slate-500/15 text-slate-300 border-slate-500/30',
};

export const StatusBadge: React.FC<Props> = ({ value }) => {
  const cls = STYLES[value] ?? 'bg-slate-700/40 text-slate-300 border-slate-600/40';
  return (
    <span className={`inline-flex items-center rounded-full border px-2.5 py-0.5 text-xs font-semibold ${cls}`}>
      {value}
    </span>
  );
};
