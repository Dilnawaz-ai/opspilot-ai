import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import { vi } from 'vitest';
import App from './App';

describe('OpsPilot AI Dashboard', () => {
  beforeEach(() => {
    localStorage.clear();
    vi.restoreAllMocks();
  });

  it('renders login screen and enters interactive demo workspace', async () => {
    render(<App />);
    expect(screen.getByText('OpsPilot AI')).toBeInTheDocument();

    fireEvent.click(screen.getByRole('button', { name: /Enter Interactive Demo Sandbox/i }));

    await waitFor(() => {
      expect(screen.getByText('Microservice Health Matrix')).toBeInTheDocument();
      expect(screen.getAllByText('payment-service').length).toBeGreaterThan(0);
      expect(screen.getByText('INC-101')).toBeInTheDocument();
    });

    fireEvent.click(screen.getByText('INC-101'));
    await waitFor(() => {
      expect(screen.getByRole('button', { name: /Export Postmortem/i })).toBeInTheDocument();
    });

    fireEvent.click(screen.getByRole('button', { name: /Export Postmortem/i }));
    await waitFor(() => {
      expect(screen.getByText(/Postmortem Report — INC-101/i)).toBeInTheDocument();
    });
  });

  it('recovers gracefully from corrupted localStorage user JSON', () => {
    localStorage.setItem('opspilot_user', '{corrupted-json');
    render(<App />);
    expect(screen.getByRole('button', { name: /Sign In to Workspace/i })).toBeInTheDocument();
    expect(localStorage.getItem('opspilot_user')).toBeNull();
  });

  it('surfaces login errors instead of silently entering demo mode when backend returns 401', async () => {
    vi.spyOn(globalThis, 'fetch').mockResolvedValueOnce(
      new Response(JSON.stringify({ message: 'Invalid email or password' }), {
        status: 401,
        headers: { 'Content-Type': 'application/json' },
      })
    );

    render(<App />);
    fireEvent.click(screen.getByRole('button', { name: /Sign In to Workspace/i }));

    await waitFor(() => {
      expect(screen.getByText('Invalid email or password')).toBeInTheDocument();
    });
    expect(localStorage.getItem('opspilot_token')).toBeNull();
  });

  it('allows VIEWER role to export postmortem while hiding write actions', async () => {
    localStorage.setItem('opspilot_token', 'opspilot-demo-sandbox-token');
    localStorage.setItem(
      'opspilot_user',
      JSON.stringify({
        id: 'u-view',
        name: 'Rohan Mehta',
        email: 'viewer@opspilot.ai',
        role: 'VIEWER',
        organizationId: 'org-1',
        organizationName: 'OpsPilot FinTech Prod',
      })
    );

    render(<App />);
    await waitFor(() => {
      expect(screen.getByText('INC-101')).toBeInTheDocument();
    });

    fireEvent.click(screen.getByText('INC-101'));
    await waitFor(() => {
      expect(screen.getByRole('button', { name: /Export Postmortem/i })).toBeInTheDocument();
    });

    expect(screen.queryByRole('button', { name: /Resolve Incident/i })).not.toBeInTheDocument();
  });
});
