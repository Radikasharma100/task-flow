import type { Task, TaskStatus } from '../api/types';
import { formatDate, PRIORITY_LABELS, STATUSES, STATUS_LABELS } from '../utils/format';

interface TaskCardProps {
  task: Task;
  onStatusChange: (task: Task, status: TaskStatus) => void;
  onEdit: (task: Task) => void;
  statusUpdating?: boolean;
  error?: string | null;
}

export function TaskCard({ task, onStatusChange, onEdit, statusUpdating = false, error }: TaskCardProps) {
  const selectId = `task-${task.id}-status`;
  return (
    <article
      className={`task-card priority-${task.priority.toLowerCase()} ${task.overdue ? 'task-overdue' : ''}`.trim()}
      data-testid={`task-card-${task.id}`}
      aria-label={task.title}
    >
      <div className="task-card-header">
        <h3 className="task-title">{task.title}</h3>
        <span className={`badge badge-priority-${task.priority.toLowerCase()}`}>{PRIORITY_LABELS[task.priority]}</span>
      </div>

      {task.description ? <p className="task-description">{task.description}</p> : null}

      <dl className="task-meta">
        <div>
          <dt>Due</dt>
          <dd className={task.overdue ? 'text-overdue' : undefined}>
            {formatDate(task.dueDate)}
            {task.overdue ? <span className="badge badge-overdue">Overdue</span> : null}
          </dd>
        </div>
        <div>
          <dt>Assignee</dt>
          <dd>{task.assignee ? task.assignee.name : 'Unassigned'}</dd>
        </div>
      </dl>

      <div className="task-card-actions">
        <label className="sr-only" htmlFor={selectId}>
          Status
        </label>
        <select
          id={selectId}
          value={task.status}
          disabled={statusUpdating}
          onChange={(event) => onStatusChange(task, event.target.value as TaskStatus)}
        >
          {STATUSES.map((status) => (
            <option key={status} value={status}>
              {STATUS_LABELS[status]}
            </option>
          ))}
        </select>
        <button type="button" className="btn btn-ghost" onClick={() => onEdit(task)}>
          Edit
        </button>
      </div>
      {error ? (
        <p className="field-error" role="alert">
          {error}
        </p>
      ) : null}
    </article>
  );
}
