import type { TaskPriority, UserSummary } from '../api/types';
import { PRIORITIES, PRIORITY_LABELS } from '../utils/format';

export interface TaskFilterValues {
  priority: TaskPriority | '';
  assigneeId: string;
  direction: 'asc' | 'desc';
}

interface TaskFiltersProps {
  value: TaskFilterValues;
  assignees: UserSummary[];
  onChange: (value: TaskFilterValues) => void;
}

export function TaskFilters({ value, assignees, onChange }: TaskFiltersProps) {
  return (
    <div className="filters" role="group" aria-label="Filter and sort tasks">
      <label>
        <span>Priority</span>
        <select value={value.priority} onChange={(e) => onChange({ ...value, priority: e.target.value as TaskPriority | '' })}>
          <option value="">All priorities</option>
          {PRIORITIES.map((priority) => (
            <option key={priority} value={priority}>
              {PRIORITY_LABELS[priority]}
            </option>
          ))}
        </select>
      </label>
      <label>
        <span>Assignee</span>
        <select value={value.assigneeId} onChange={(e) => onChange({ ...value, assigneeId: e.target.value })}>
          <option value="">All assignees</option>
          {assignees.map((user) => (
            <option key={user.id} value={String(user.id)}>
              {user.name}
            </option>
          ))}
        </select>
      </label>
      <label>
        <span>Sort by due date</span>
        <select value={value.direction} onChange={(e) => onChange({ ...value, direction: e.target.value as 'asc' | 'desc' })}>
          <option value="asc">Earliest first</option>
          <option value="desc">Latest first</option>
        </select>
      </label>
    </div>
  );
}
