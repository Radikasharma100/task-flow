import { useState, type FormEvent } from 'react';
import { Link, Navigate, useNavigate } from 'react-router-dom';
import { toApiError } from '../api/errors';
import { useAuth } from '../auth/AuthContext';
import { Button } from '../components/Button';
import { TextField } from '../components/FormField';
import { Alert } from '../components/StateViews';
import { isValidEmail } from '../utils/format';

type Errors = { name?: string; email?: string; password?: string; confirmPassword?: string };

export function RegisterPage() {
  const { register, isAuthenticated } = useAuth();
  const navigate = useNavigate();
  const [name, setName] = useState('');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [errors, setErrors] = useState<Errors>({});
  const [formError, setFormError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  if (isAuthenticated) return <Navigate to="/projects" replace />;

  const handleSubmit = async (event: FormEvent) => {
    event.preventDefault();
    setFormError(null);
    const clientErrors: Errors = {};
    if (!name.trim()) clientErrors.name = 'Name is required';
    else if (name.trim().length > 100) clientErrors.name = 'Name must be at most 100 characters';
    if (!email.trim()) clientErrors.email = 'Email is required';
    else if (!isValidEmail(email)) clientErrors.email = 'Enter a valid email address';
    if (password.length < 8 || password.length > 100) clientErrors.password = 'Password must be between 8 and 100 characters';
    if (confirmPassword !== password) clientErrors.confirmPassword = 'Passwords do not match';
    setErrors(clientErrors);
    if (Object.keys(clientErrors).length > 0) return;

    setSubmitting(true);
    try {
      await register(name.trim(), email.trim(), password);
      navigate('/projects', { replace: true });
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
        <h2>Create your account</h2>
        {formError ? <Alert message={formError} /> : null}
        <form className="form" onSubmit={handleSubmit} noValidate>
          <TextField label="Name" autoComplete="name" value={name} onChange={(e) => setName(e.target.value)} error={errors.name} />
          <TextField label="Email" type="email" autoComplete="email" value={email} onChange={(e) => setEmail(e.target.value)} error={errors.email} />
          <TextField
            label="Password"
            type="password"
            autoComplete="new-password"
            value={password}
            onChange={(e) => setPassword(e.target.value)}
            error={errors.password}
          />
          <TextField
            label="Confirm password"
            type="password"
            autoComplete="new-password"
            value={confirmPassword}
            onChange={(e) => setConfirmPassword(e.target.value)}
            error={errors.confirmPassword}
          />
          <Button type="submit" loading={submitting} className="btn-block">
            Create account
          </Button>
        </form>
        <p className="auth-switch">
          Already registered? <Link to="/login">Log in</Link>
        </p>
      </div>
    </div>
  );
}
