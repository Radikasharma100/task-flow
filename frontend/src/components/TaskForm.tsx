import { useState, type FormEvent } from 'react';
import { toApiError } from '../api/errors';
import type { Task, TaskInput, TaskPriority, UserSummary } from '../api/types';
import { isValidEmail, PRIORITIES, PRIORITY_LABELS, todayIso } from '../utils/format';
import { Button } from './Button';
import { SelectField, TextAreaField, TextField } from './FormField';
import { Alert } from './StateViews';

export const TITLE_MAX = 120;

interface TaskFormProps {
  /** Present when editing an existing task. */
  task?: Task;
  /** Known users offered as suggestions for the assignee email. */
  assigneeSuggestions?: UserSummary[];
  onSubmit: (input: TaskInput) => Promise<unknown>;
  onCancel: () => void;
  onDelete?: () => Promise<unknown>;
}

type Errors = Partial<Record<keyof TaskInput, string>>;

export function validateTask(values: TaskInput, isCreate: boolean, today: string = todayIso()): Errors {
  const errors: Errors = {};
  const title = values.title.trim();
  if (!title) errors.title = 'Title is required';
  else if (title.length > TITLE_MAX) errors.title = `Title must be at most ${TITLE_MAX} characters`;
  if (values.description && values.description.length > 2000) errors.description = 'Description must be at most 2000 characters';
  if (isCreate && values.dueDate && values.dueDate < today) errors.dueDate = 'Due date must not be in the past';
  if (values.assigneeEmail && !isValidEmail(values.assigneeEmail)) errors.assigneeEmail = 'Enter a valid email address';
  return errors;
}

export function TaskForm({ task, assigneeSuggestions = [], onSubmit, onCancel, onDelete }: TaskFormProps) {
  const isCreate = !task;
  const [values, setValues] = useState<TaskInput>({
    title: task?.title ?? '',
    description: task?.description ?? '',
    priority: task?.priority ?? 'MEDIUM',
    dueDate: task?.dueDate ?? '',
    assigneeEmail: task?.assignee?.email ?? '',
  });
  const [errors, setErrors] = useState<Errors>({});
  const [formError, setFormError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);
  const [confirmDelete, setConfirmDelete] = useState(false);
  const [deleting, setDeleting] = useState(false);

  const set = <K extends keyof TaskInput>(key: K, value: TaskInput[K]) => {
    setValues((prev) => ({ ...prev, [key]: value }));
    setErrors((prev) => ({ ...prev, [key]: undefined }));
  };

  const handleSubmit = async (event: FormEvent) => {
    event.preventDefault();
    setFormError(null);
    const clientErrors = validateTask(values, isCreate);
    setErrors(clientErrors);
    if (Object.keys(clientErrors).length > 0) return;

    setSubmitting(true);
    try {
      await onSubmit({
        title: values.title.trim(),
        description: values.description?.trim() ? values.description.trim() : null,
        priority: values.priority,
        dueDate: values.dueDate ? values.dueDate : null,
        assigneeEmail: values.assigneeEmail?.trim() ? values.assigneeEmail.trim() : null,
      });
    } catch (error) {
      const apiError = toApiError(error);
      setErrors(apiError.fieldErrors as Errors);
      setFormError(Object.keys(apiError.fieldErrors).length > 0 ? null : apiError.message);
    } finally {
      setSubmitting(false);
    }
  };

  const handleDelete = async () => {
    if (!onDelete) return;
    if (!confirmDelete) {
      setConfirmDelete(true);
      return;
    }
    setDeleting(true);
    setFormError(null);
    try {
      await onDelete();
    } catch (error) {
      setFormError(toApiError(error).message);
      setDeleting(false);
      setConfirmDelete(false);
    }
  };

  const listId = 'assignee-suggestions';

  return (
    <form className="form" onSubmit={handleSubmit} noValidate>
      {formError ? <Alert message={formError} /> : null}
      <TextField
        label="Title"
        value={values.title}
        maxLength={TITLE_MAX + 50}
        onChange={(e) => set('title', e.target.value)}
        error={errors.title}
        autoFocus
      />
      <TextAreaField
        label="Description"
        rows={3}
        value={values.description ?? ''}
        onChange={(e) => set('description', e.target.value)}
        error={errors.description}
      />
      <div className="form-row">
        <SelectField
          label="Priority"
          value={values.priority}
          onChange={(e) => set('priority', e.target.value as TaskPriority)}
          error={errors.priority}
        >
          {PRIORITIES.map((priority) => (
            <option key={priority} value={priority}>
              {PRIORITY_LABELS[priority]}
            </option>
          ))}
        </SelectField>
        <TextField
          label="Due date"
          type="date"
          min={isCreate ? todayIso() : undefined}
          value={values.dueDate ?? ''}
          onChange={(e) => set('dueDate', e.target.value)}
          error={errors.dueDate}
        />
      </div>
      <TextField
        label="Assignee email"
        type="email"
        placeholder="Leave empty for unassigned"
        list={assigneeSuggestions.length > 0 ? listId : undefined}
        value={values.assigneeEmail ?? ''}
        onChange={(e) => set('assigneeEmail', e.target.value)}
        error={errors.assigneeEmail}
      />
      {assigneeSuggestions.length > 0 ? (
        <datalist id={listId}>
          {assigneeSuggestions.map((user) => (
            <option key={user.id} value={user.email}>
              {user.name}
            </option>
          ))}
        </datalist>
      ) : null}

      <div className="form-actions">
        {onDelete ? (
          <Button variant="danger" className="form-actions-left" loading={deleting} onClick={handleDelete}>
            {confirmDelete ? 'Confirm delete' : 'Delete'}
          </Button>
        ) : null}
        <Button variant="secondary" onClick={onCancel} disabled={submitting || deleting}>
          Cancel
        </Button>
        <Button type="submit" loading={submitting} disabled={deleting}>
          {isCreate ? 'Create task' : 'Save changes'}
        </Button>
      </div>
    </form>
  );
}
