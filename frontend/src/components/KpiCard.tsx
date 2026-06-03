import React from 'react';

interface KpiCardProps {
  label: string;
  value: string | number;
  sublabel?: string;
  accent?: 'default' | 'danger' | 'success' | 'warning';
}

const ACCENTS = {
  default: 'border-panelBorder',
  danger: 'border-rose-500/40',
  success: 'border-emerald-500/40',
  warning: 'border-amber-500/40',
};

export const KpiCard: React.FC<KpiCardProps> = ({ label, value, sublabel, accent = 'default' }) => (
  <div className={`rounded-xl border bg-panel p-4 shadow-sm ${ACCENTS[accent]}`}>
    <p className="text-xs font-medium uppercase tracking-wider text-slate-400">{label}</p>
    <p className="mt-2 text-2xl font-bold text-white">{value}</p>
    {sublabel && <p className="mt-1 text-xs text-slate-400">{sublabel}</p>}
  </div>
);
