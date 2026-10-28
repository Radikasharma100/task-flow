import type { ReactElement } from 'react';
import { render } from '@testing-library/react';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { AuthProvider } from '../auth/AuthContext';

interface Options {
  route?: string;
  path?: string;
  extraRoutes?: { path: string; element: ReactElement }[];
}

/** Renders a component inside the same providers the app uses (React Query, router, auth). */
export function renderWithProviders(ui: ReactElement, { route = '/', path = '/', extraRoutes = [] }: Options = {}) {
  const queryClient = new QueryClient({
    defaultOptions: { queries: { retry: false }, mutations: { retry: false } },
  });
  return render(
    <QueryClientProvider client={queryClient}>
      <MemoryRouter initialEntries={[route]}>
        <AuthProvider>
          <Routes>
            <Route path={path} element={ui} />
            {extraRoutes.map((r) => (
              <Route key={r.path} path={r.path} element={r.element} />
            ))}
          </Routes>
        </AuthProvider>
      </MemoryRouter>
    </QueryClientProvider>,
  );
}

/** Builds an unsigned JWT-shaped token whose `exp` is `secondsFromNow` in the future. */
export function fakeJwt(secondsFromNow = 3600): string {
  const encode = (value: object) => btoa(JSON.stringify(value)).replace(/=+$/, '');
  const exp = Math.floor(Date.now() / 1000) + secondsFromNow;
  return `${encode({ alg: 'HS256' })}.${encode({ sub: '1', email: 'demo@taskflow.dev', exp })}.signature`;
}
