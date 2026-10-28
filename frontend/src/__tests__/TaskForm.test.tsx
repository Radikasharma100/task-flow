import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { ApiError } from '../api/errors';
import { TaskForm, validateTask } from '../components/TaskForm';
import { makeTask } from '../test/fixtures';

describe('TaskForm', () => {
  it('shows field-level validation errors and does not submit invalid input', async () => {
    const user = userEvent.setup();
    const onSubmit = jest.fn();
    render(<TaskForm onSubmit={onSubmit} onCancel={jest.fn()} />);

    await user.click(screen.getByRole('button', { name: 'Create task' }));
    expect(screen.getByText('Title is required')).toBeInTheDocument();

    await user.type(screen.getByLabelText('Title'), 'x'.repeat(121));
    await user.type(screen.getByLabelText('Assignee email'), 'not-an-email');
    await user.click(screen.getByRole('button', { name: 'Create task' }));

    expect(screen.getByText('Title must be at most 120 characters')).toBeInTheDocument();
    expect(screen.getByText('Enter a valid email address')).toBeInTheDocument();
    expect(onSubmit).not.toHaveBeenCalled();
  });

  it('rejects a past due date only when creating', () => {
    const values = { title: 'T', description: null, priority: 'LOW' as const, dueDate: '2026-01-01', assigneeEmail: null };
    expect(validateTask(values, true, '2026-02-01').dueDate).toBe('Due date must not be in the past');
    expect(validateTask(values, false, '2026-02-01').dueDate).toBeUndefined();
  });

  it('submits a trimmed payload', async () => {
    const user = userEvent.setup();
    const onSubmit = jest.fn().mockResolvedValue(undefined);
    render(<TaskForm onSubmit={onSubmit} onCancel={jest.fn()} />);

    await user.type(screen.getByLabelText('Title'), '  Plan sprint  ');
    await user.selectOptions(screen.getByLabelText('Priority'), 'HIGH');
    await user.type(screen.getByLabelText('Assignee email'), 'alex@taskflow.dev');
    await user.click(screen.getByRole('button', { name: 'Create task' }));

    expect(onSubmit).toHaveBeenCalledWith({
      title: 'Plan sprint',
      description: null,
      priority: 'HIGH',
      dueDate: null,
      assigneeEmail: 'alex@taskflow.dev',
    });
  });

  it('shows server-side field errors returned by the API', async () => {
    const user = userEvent.setup();
    const onSubmit = jest
      .fn()
      .mockRejectedValue(new ApiError('Validation failed', 400, { assigneeEmail: "No registered user with email 'x@y.com'" }));
    render(<TaskForm onSubmit={onSubmit} onCancel={jest.fn()} />);

    await user.type(screen.getByLabelText('Title'), 'Task');
    await user.type(screen.getByLabelText('Assignee email'), 'x@y.com');
    await user.click(screen.getByRole('button', { name: 'Create task' }));

    expect(await screen.findByText("No registered user with email 'x@y.com'")).toBeInTheDocument();
    // The field message is enough; the generic banner is not repeated.
    expect(screen.queryByText('Validation failed')).not.toBeInTheDocument();
  });

  it('pre-fills values when editing and asks for confirmation before deleting', async () => {
    const user = userEvent.setup();
    const onDelete = jest.fn().mockResolvedValue(undefined);
    render(<TaskForm task={makeTask()} onSubmit={jest.fn()} onCancel={jest.fn()} onDelete={onDelete} />);

    expect(screen.getByLabelText('Title')).toHaveValue('Write tests');
    expect(screen.getByLabelText('Priority')).toHaveValue('HIGH');
    expect(screen.getByLabelText('Due date')).toHaveValue('2099-01-15');
    expect(screen.getByLabelText('Assignee email')).toHaveValue('alex@taskflow.dev');

    await user.click(screen.getByRole('button', { name: 'Delete' }));
    expect(onDelete).not.toHaveBeenCalled();
    await user.click(screen.getByRole('button', { name: 'Confirm delete' }));
    expect(onDelete).toHaveBeenCalledTimes(1);
  });
});
