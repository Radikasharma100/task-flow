import { render, screen } from '@testing-library/react';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { AuthProvider } from '../auth/AuthContext';
import { ProtectedRoute } from '../auth/ProtectedRoute';
import { LoginPage } from '../pages/LoginPage';
import { fakeJwt } from '../test/renderWithProviders';

function renderApp() {
  return render(
    <QueryClientProvider client={new QueryClient()}>
      <MemoryRouter initialEntries={['/projects']}>
        <AuthProvider>
          <Routes>
            <Route path="/login" element={<LoginPage />} />
            <Route element={<ProtectedRoute />}>
              <Route path="/projects" element={<h1>Secret projects</h1>} />
            </Route>
          </Routes>
        </AuthProvider>
      </MemoryRouter>
    </QueryClientProvider>,
  );
}

describe('ProtectedRoute', () => {
  beforeEach(() => localStorage.clear());

  it('redirects logged-out users to the login page', () => {
    renderApp();
    expect(screen.getByRole('heading', { name: 'Log in' })).toBeInTheDocument();
    expect(screen.queryByText('Secret projects')).not.toBeInTheDocument();
  });

  it('renders the page for a user with a valid token', () => {
    localStorage.setItem('taskflow.token', fakeJwt(3600));
    renderApp();
    expect(screen.getByRole('heading', { name: 'Secret projects' })).toBeInTheDocument();
  });

  it('treats an expired token as logged out and explains why', () => {
    localStorage.setItem('taskflow.token', fakeJwt(-60));
    renderApp();
    expect(screen.getByRole('heading', { name: 'Log in' })).toBeInTheDocument();
    expect(screen.getByText('Your session has expired. Please log in again.')).toBeInTheDocument();
    expect(localStorage.getItem('taskflow.token')).toBeNull();
  });
});
