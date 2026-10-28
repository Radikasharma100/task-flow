import { useState, type FormEvent } from 'react';
import { toApiError } from '../api/errors';
import type { ProjectInput } from '../api/types';
import { Button } from './Button';
import { TextAreaField, TextField } from './FormField';
import { Alert } from './StateViews';

interface ProjectFormProps {
  onSubmit: (input: ProjectInput) => Promise<unknown>;
  onCancel: () => void;
}

type Errors = Partial<Record<keyof ProjectInput, string>>;

export function ProjectForm({ onSubmit, onCancel }: ProjectFormProps) {
  const [name, setName] = useState('');
  const [description, setDescription] = useState('');
  const [errors, setErrors] = useState<Errors>({});
  const [formError, setFormError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);

  const handleSubmit = async (event: FormEvent) => {
    event.preventDefault();
    setFormError(null);
    const clientErrors: Errors = {};
    if (!name.trim()) clientErrors.name = 'Name is required';
    else if (name.trim().length > 100) clientErrors.name = 'Name must be at most 100 characters';
    if (description.length > 1000) clientErrors.description = 'Description must be at most 1000 characters';
    setErrors(clientErrors);
    if (Object.keys(clientErrors).length > 0) return;

    setSubmitting(true);
    try {
      await onSubmit({ name: name.trim(), description: description.trim() || undefined });
    } catch (error) {
      const apiError = toApiError(error);
      setErrors(apiError.fieldErrors as Errors);
      setFormError(Object.keys(apiError.fieldErrors).length > 0 ? null : apiError.message);
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <form className="form" onSubmit={handleSubmit} noValidate>
      {formError ? <Alert message={formError} /> : null}
      <TextField label="Name" value={name} onChange={(e) => setName(e.target.value)} error={errors.name} autoFocus />
      <TextAreaField
        label="Description"
        rows={3}
        value={description}
        onChange={(e) => setDescription(e.target.value)}
        error={errors.description}
      />
      <div className="form-actions">
        <Button variant="secondary" onClick={onCancel} disabled={submitting}>
          Cancel
        </Button>
        <Button type="submit" loading={submitting}>
          Create project
        </Button>
      </div>
    </form>
  );
}
