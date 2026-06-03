import React, { useState } from 'react';
import { Cpu, ShieldAlert } from 'lucide-react';
import { api } from '../services/api';
import { AuthResponse } from '../types/opspilot';

interface LoginPageProps {
  onSuccess: (auth: AuthResponse) => void;
}

export const LoginPage: React.FC<LoginPageProps> = ({ onSuccess }) => {
  const [email, setEmail] = useState('admin@opspilot.ai');
  const [password, setPassword] = useState('OpsPilot@123');
  const [error, setError] = useState<string | null>(null);
  const [loading, setLoading] = useState(false);

  const handleSubmit = async (e: React.FormEvent) => {
    e.preventDefault();
    setError(null);
    setLoading(true);
    try {
      const auth = await api.login(email, password);
      onSuccess(auth);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Login failed');
    } finally {
      setLoading(false);
    }
  };

  const handleDemo = async () => {
    setLoading(true);
    try {
      const auth = await api.loginDemo();
      onSuccess(auth);
    } finally {
      setLoading(false);
    }
  };

  return (
    <div className="flex min-h-screen items-center justify-center bg-slatebg px-4">
      <div className="w-full max-w-md rounded-2xl border border-panelBorder bg-panel p-8 shadow-2xl">
        <div className="mb-6 flex items-center gap-3">
          <div className="flex h-11 w-11 items-center justify-center rounded-xl bg-indigo-600/20 text-indigo-400">
            <Cpu className="h-6 w-6" />
          </div>
          <div>
            <h1 className="text-xl font-bold text-white">OpsPilot AI</h1>
            <p className="text-xs text-slate-400">Enterprise Incident Detection & AI RCA</p>
          </div>
        </div>

        {error && (
          <div className="mb-4 flex items-center gap-2 rounded-lg border border-rose-500/40 bg-rose-500/10 p-3 text-xs text-rose-200">
            <ShieldAlert className="h-4 w-4 shrink-0" />
            <span>{error}</span>
          </div>
        )}

        <form onSubmit={handleSubmit} className="space-y-4">
          <div>
            <label className="mb-1 block text-xs font-medium text-slate-300">Work Email</label>
            <input
              type="email"
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              className="w-full rounded-lg border border-panelBorder bg-slate-900 px-3 py-2 text-sm text-white focus:border-indigo-500 focus:outline-none"
              required
            />
          </div>
          <div>
            <label className="mb-1 block text-xs font-medium text-slate-300">Password</label>
            <input
              type="password"
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              className="w-full rounded-lg border border-panelBorder bg-slate-900 px-3 py-2 text-sm text-white focus:border-indigo-500 focus:outline-none"
              required
            />
          </div>
          <button
            type="submit"
            disabled={loading}
            className="w-full rounded-lg bg-indigo-600 py-2.5 text-sm font-semibold text-white hover:bg-indigo-500 disabled:opacity-50"
          >
            {loading ? 'Signing in...' : 'Sign In to Workspace'}
          </button>
        </form>

        <div className="mt-4 border-t border-panelBorder pt-4">
          <button
            type="button"
            onClick={handleDemo}
            disabled={loading}
            className="w-full rounded-lg border border-slate-700 bg-slate-900/60 py-2 text-xs font-medium text-slate-200 hover:bg-slate-800"
          >
            Enter Interactive Demo Sandbox
          </button>
          <p className="mt-2 text-center text-[11px] text-slate-500">
            Seeded credentials: admin@opspilot.ai / OpsPilot@123
          </p>
        </div>
      </div>
    </div>
  );
};
