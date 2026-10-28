import { screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { ApiError } from '../api/errors';
import { projectsApi } from '../api/projectsApi';
import { tasksApi } from '../api/tasksApi';
import type { Page, Task } from '../api/types';
import { ProjectBoardPage } from '../pages/ProjectBoardPage';
import { makeTask } from '../test/fixtures';
import { fakeJwt, renderWithProviders } from '../test/renderWithProviders';

jest.mock('../api/projectsApi');
jest.mock('../api/tasksApi');
const mockedProjects = projectsApi as jest.Mocked<typeof projectsApi>;
const mockedTasks = tasksApi as jest.Mocked<typeof tasksApi>;

const page = (content: Task[]): Page<Task> => ({ content, page: 0, size: 50, totalElements: content.length, totalPages: 1 });

function renderBoard() {
  return renderWithProviders(<ProjectBoardPage />, { route: '/projects/10', path: '/projects/:projectId' });
}

describe('ProjectBoardPage', () => {
  beforeEach(() => {
    jest.resetAllMocks();
    localStorage.setItem('taskflow.token', fakeJwt());
    mockedProjects.list.mockResolvedValue([
      { id: 10, name: 'Website Relaunch', description: 'Relaunch', owner: { id: 1, name: 'Demo', email: 'd@x.com' }, createdAt: '' },
    ]);
    mockedProjects.summary.mockResolvedValue({ projectId: 10, total: 3, byStatus: { TODO: 1, IN_PROGRESS: 1, DONE: 1 }, overdue: 1 });
  });

  it('shows tasks in To Do / In Progress / Done columns with the summary bar', async () => {
    mockedTasks.list.mockResolvedValue(
      page([
        makeTask({ id: 1, title: 'Todo task', status: 'TODO' }),
        makeTask({ id: 2, title: 'Doing task', status: 'IN_PROGRESS', overdue: true }),
        makeTask({ id: 3, title: 'Done task', status: 'DONE' }),
      ]),
    );
    renderBoard();

    expect(await screen.findByRole('heading', { name: 'Website Relaunch' })).toBeInTheDocument();
    const todo = await screen.findByRole('region', { name: 'To Do' });
    expect(within(todo).getByText('Todo task')).toBeInTheDocument();
    expect(within(screen.getByRole('region', { name: 'In Progress' })).getByText('Doing task')).toBeInTheDocument();
    expect(within(screen.getByRole('region', { name: 'Done' })).getByText('Done task')).toBeInTheDocument();

    const summary = await screen.findByRole('region', { name: 'Project summary' });
    expect(within(summary).getByText('Overdue')).toBeInTheDocument();
  });

  it('moves a task to another column through the API', async () => {
    const user = userEvent.setup();
    mockedTasks.list.mockResolvedValue(page([makeTask({ id: 1, title: 'Todo task', status: 'TODO' })]));
    mockedTasks.updateStatus.mockResolvedValue(makeTask({ id: 1, status: 'DONE' }));
    renderBoard();

    const card = await screen.findByTestId('task-card-1');
    await user.selectOptions(within(card).getByLabelText('Status'), 'DONE');

    await waitFor(() => expect(mockedTasks.updateStatus).toHaveBeenCalledWith(1, 'DONE'));
    // The board and summary are refreshed after the change.
    await waitFor(() => expect(mockedProjects.summary.mock.calls.length).toBeGreaterThan(1));
  });

  it('passes priority filters and due-date sorting to the API', async () => {
    const user = userEvent.setup();
    mockedTasks.list.mockResolvedValue(page([makeTask()]));
    renderBoard();
    await screen.findByTestId('task-card-1');

    await user.selectOptions(screen.getByLabelText('Priority'), 'HIGH');
    await user.selectOptions(screen.getByLabelText('Sort by due date'), 'desc');

    await waitFor(() =>
      expect(mockedTasks.list).toHaveBeenLastCalledWith(
        10,
        expect.objectContaining({ priority: 'HIGH', sort: 'dueDate', direction: 'desc', page: 0 }),
      ),
    );
  });

  it('shows an empty state when the project has no tasks', async () => {
    mockedTasks.list.mockResolvedValue(page([]));
    renderBoard();
    expect(await screen.findByText('No tasks in this project yet.')).toBeInTheDocument();
  });

  it('shows a single access-denied message for a project the user does not own', async () => {
    mockedTasks.list.mockRejectedValue(new ApiError('You do not have access to project 10', 403));
    renderBoard();
    expect(await screen.findByText('You do not have access to project 10')).toBeInTheDocument();
    expect(screen.queryByRole('button', { name: 'New task' })).not.toBeInTheDocument();
  });

  it('shows an error state with retry when loading tasks fails for other reasons', async () => {
    mockedTasks.list.mockRejectedValue(new ApiError('Unable to reach the server. Please check your connection and try again.', 0));
    renderBoard();
    expect(await screen.findByText('Unable to reach the server. Please check your connection and try again.')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Try again' })).toBeInTheDocument();
  });
});
