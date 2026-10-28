import { useState, type FormEvent } from 'react';
import { Link, Navigate, useLocation, useNavigate } from 'react-router-dom';
import { toApiError } from '../api/errors';
import { useAuth } from '../auth/AuthContext';
import { Button } from '../components/Button';
import { TextField } from '../components/FormField';
import { Alert } from '../components/StateViews';
import { isValidEmail } from '../utils/format';

type Errors = { email?: string; password?: string };

export function LoginPage() {
  const { login, isAuthenticated, notice, clearNotice } = useAuth();
  const navigate = useNavigate();
  const location = useLocation();
  const from = (location.state as { from?: string } | null)?.from ?? '/projects';

  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [errors, setErrors] = useState<Errors>({});
  const [formError, setFormError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  if (isAuthenticated) return <Navigate to={from} replace />;

  const handleSubmit = async (event: FormEvent) => {
    event.preventDefault();
    setFormError(null);
    const clientErrors: Errors = {};
    if (!email.trim()) clientErrors.email = 'Email is required';
    else if (!isValidEmail(email)) clientErrors.email = 'Enter a valid email address';
    if (!password) clientErrors.password = 'Password is required';
    setErrors(clientErrors);
    if (Object.keys(clientErrors).length > 0) return;

    setSubmitting(true);
    try {
      await login(email.trim(), password);
      clearNotice();
      navigate(from, { replace: true });
    } catch (error) {
      const apiError = toApiError(error);
      setErrors(apiError.fieldErrors);
      setFormError(Object.keys(apiError.fieldErrors).length > 0 ? null : apiError.message);
      setSubmitting(false);
    }
  };

  return (
    <div className="auth-page">
      <div className="auth-card">
        <h1 className="brand">TaskFlow</h1>
        <h2>Log in</h2>
        {notice ? <Alert tone="info" message={notice} /> : null}
        {formError ? <Alert message={formError} /> : null}
        <form className="form" onSubmit={handleSubmit} noValidate>
          <TextField label="Email" type="email" autoComplete="email" value={email} onChange={(e) => setEmail(e.target.value)} error={errors.email} />
          <TextField
            label="Password"
            type="password"
            autoComplete="current-password"
            value={password}
            onChange={(e) => setPassword(e.target.value)}
            error={errors.password}
          />
          <Button type="submit" loading={submitting} className="btn-block">
            Log in
          </Button>
        </form>
        <p className="auth-switch">
          No account? <Link to="/register">Create one</Link>
        </p>
      </div>
    </div>
  );
}
