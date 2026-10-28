import { screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { authApi } from '../api/authApi';
import { ApiError } from '../api/errors';
import { LoginPage } from '../pages/LoginPage';
import { fakeJwt, renderWithProviders } from '../test/renderWithProviders';

jest.mock('../api/authApi');
const mockedAuthApi = authApi as jest.Mocked<typeof authApi>;

describe('LoginPage', () => {
  beforeEach(() => {
    localStorage.clear();
    jest.resetAllMocks();
  });

  it('validates the form before calling the API', async () => {
    const user = userEvent.setup();
    renderWithProviders(<LoginPage />, { route: '/login', path: '/login' });

    await user.click(screen.getByRole('button', { name: 'Log in' }));

    expect(screen.getByText('Email is required')).toBeInTheDocument();
    expect(screen.getByText('Password is required')).toBeInTheDocument();
    expect(mockedAuthApi.login).not.toHaveBeenCalled();
  });

  it('stores the JWT and redirects to projects on success', async () => {
    const user = userEvent.setup();
    const token = fakeJwt();
    mockedAuthApi.login.mockResolvedValue({
      token,
      tokenType: 'Bearer',
      expiresAt: new Date(Date.now() + 3600_000).toISOString(),
      user: { id: 1, name: 'Demo', email: 'demo@taskflow.dev', createdAt: '2026-01-01T00:00:00Z' },
    });
    renderWithProviders(<LoginPage />, {
      route: '/login',
      path: '/login',
      extraRoutes: [{ path: '/projects', element: <h1>Projects page</h1> }],
    });

    await user.type(screen.getByLabelText('Email'), 'demo@taskflow.dev');
    await user.type(screen.getByLabelText('Password'), 'Password123!');
    await user.click(screen.getByRole('button', { name: 'Log in' }));

    expect(await screen.findByRole('heading', { name: 'Projects page' })).toBeInTheDocument();
    expect(mockedAuthApi.login).toHaveBeenCalledWith({ email: 'demo@taskflow.dev', password: 'Password123!' });
    expect(localStorage.getItem('taskflow.token')).toBe(token);
  });

  it('shows the API error for bad credentials', async () => {
    const user = userEvent.setup();
    mockedAuthApi.login.mockRejectedValue(new ApiError('Invalid email or password', 401));
    renderWithProviders(<LoginPage />, { route: '/login', path: '/login' });

    await user.type(screen.getByLabelText('Email'), 'demo@taskflow.dev');
    await user.type(screen.getByLabelText('Password'), 'wrong');
    await user.click(screen.getByRole('button', { name: 'Log in' }));

    expect(await screen.findByText('Invalid email or password')).toBeInTheDocument();
    expect(localStorage.getItem('taskflow.token')).toBeNull();
  });
});
