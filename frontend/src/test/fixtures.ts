import type { Task } from '../api/types';

export function makeTask(overrides: Partial<Task> = {}): Task {
  return {
    id: 1,
    title: 'Write tests',
    description: 'Cover the board',
    status: 'TODO',
    priority: 'HIGH',
    dueDate: '2099-01-15',
    overdue: false,
    assignee: { id: 7, name: 'Alex Teammate', email: 'alex@taskflow.dev' },
    projectId: 10,
    createdAt: '2026-01-01T00:00:00Z',
    updatedAt: '2026-01-01T00:00:00Z',
    ...overrides,
  };
}
