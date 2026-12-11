import { fireEvent, render, screen, waitFor } from '@testing-library/react';
import App from './App';

describe('OpsPilot AI Dashboard', () => {
  beforeEach(() => {
    localStorage.clear();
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
});
