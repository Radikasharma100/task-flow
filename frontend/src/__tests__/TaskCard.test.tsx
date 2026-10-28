import { render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { TaskCard } from '../components/TaskCard';
import { makeTask } from '../test/fixtures';

describe('TaskCard', () => {
  it('shows the task details', () => {
    render(<TaskCard task={makeTask()} onStatusChange={jest.fn()} onEdit={jest.fn()} />);

    expect(screen.getByRole('heading', { name: 'Write tests' })).toBeInTheDocument();
    expect(screen.getByText('Cover the board')).toBeInTheDocument();
    expect(screen.getByText('High')).toBeInTheDocument();
    expect(screen.getByText('Alex Teammate')).toBeInTheDocument();
    expect(screen.getByLabelText('Status')).toHaveValue('TODO');
    expect(screen.queryByText('Overdue')).not.toBeInTheDocument();
  });

  it('highlights overdue tasks', () => {
    render(
      <TaskCard
        task={makeTask({ overdue: true, dueDate: '2020-01-01', assignee: null })}
        onStatusChange={jest.fn()}
        onEdit={jest.fn()}
      />,
    );

    expect(screen.getByText('Overdue')).toBeInTheDocument();
    expect(screen.getByTestId('task-card-1')).toHaveClass('task-overdue');
    expect(screen.getByText('Unassigned')).toBeInTheDocument();
  });

  it('reports status changes and edit clicks', async () => {
    const user = userEvent.setup();
    const onStatusChange = jest.fn();
    const onEdit = jest.fn();
    const task = makeTask();
    render(<TaskCard task={task} onStatusChange={onStatusChange} onEdit={onEdit} />);

    await user.selectOptions(screen.getByLabelText('Status'), 'IN_PROGRESS');
    expect(onStatusChange).toHaveBeenCalledWith(task, 'IN_PROGRESS');

    await user.click(screen.getByRole('button', { name: 'Edit' }));
    expect(onEdit).toHaveBeenCalledWith(task);
  });

  it('disables the status dropdown while an update is in flight and shows errors', () => {
    render(<TaskCard task={makeTask()} onStatusChange={jest.fn()} onEdit={jest.fn()} statusUpdating error="Could not update" />);

    expect(screen.getByLabelText('Status')).toBeDisabled();
    expect(screen.getByRole('alert')).toHaveTextContent('Could not update');
  });
});
