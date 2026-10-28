import { useEffect, useMemo, useState } from 'react';
import { Link, useParams } from 'react-router-dom';
import { ApiError, errorMessage } from '../api/errors';
import type { Task, TaskQuery, TaskStatus, UserSummary } from '../api/types';
import { Button } from '../components/Button';
import { Modal } from '../components/Modal';
import { Pagination } from '../components/Pagination';
import { EmptyState, ErrorState, LoadingState } from '../components/StateViews';
import { SummaryBar } from '../components/SummaryBar';
import { TaskCard } from '../components/TaskCard';
import { TaskFilters, type TaskFilterValues } from '../components/TaskFilters';
import { TaskForm } from '../components/TaskForm';
import { useProjectSummary, useProjects } from '../hooks/useProjects';
import { useCreateTask, useDeleteTask, useTasks, useUpdateTask, useUpdateTaskStatus } from '../hooks/useTasks';
import { STATUSES, STATUS_LABELS } from '../utils/format';

const PAGE_SIZE = 50;

type ModalState = { mode: 'create' } | { mode: 'edit'; task: Task } | null;

export function ProjectBoardPage() {
  const params = useParams();
  const projectId = Number(params.projectId);

  if (!Number.isInteger(projectId) || projectId <= 0) {
    return (
      <div className="page">
        <ErrorState message="This project does not exist." />
        <Link to="/projects">Back to projects</Link>
      </div>
    );
  }
  return <ProjectBoard projectId={projectId} />;
}

function ProjectBoard({ projectId }: { projectId: number }) {
  const [filters, setFilters] = useState<TaskFilterValues>({ priority: '', assigneeId: '', direction: 'asc' });
  const [page, setPage] = useState(0);
  const [modal, setModal] = useState<ModalState>(null);
  const [statusErrors, setStatusErrors] = useState<Record<number, string>>({});

  const query: TaskQuery = {
    priority: filters.priority || undefined,
    assigneeId: filters.assigneeId ? Number(filters.assigneeId) : undefined,
    sort: 'dueDate',
    direction: filters.direction,
    page,
    size: PAGE_SIZE,
  };

  const projects = useProjects();
  const tasks = useTasks(projectId, query);
  // Unfiltered list used only to offer the project's assignees as filter options / form suggestions.
  const allTasks = useTasks(projectId, { size: 100 });
  const summary = useProjectSummary(projectId);

  const createTask = useCreateTask(projectId);
  const updateTask = useUpdateTask(projectId);
  const updateStatus = useUpdateTaskStatus(projectId);
  const deleteTask = useDeleteTask(projectId);

  const project = projects.data?.find((p) => p.id === projectId);

  const assignees = useMemo<UserSummary[]>(() => {
    const byId = new Map<number, UserSummary>();
    allTasks.data?.content.forEach((task) => {
      if (task.assignee) byId.set(task.assignee.id, task.assignee);
    });
    return [...byId.values()].sort((a, b) => a.name.localeCompare(b.name));
  }, [allTasks.data]);

  // If the current page no longer exists (e.g. its last task was deleted), step back to the last page.
  useEffect(() => {
    if (tasks.data && page > 0 && page >= tasks.data.totalPages) {
      setPage(Math.max(0, tasks.data.totalPages - 1));
    }
  }, [tasks.data, page]);

  const filtersActive = filters.priority !== '' || filters.assigneeId !== '';

  const changeFilters = (next: TaskFilterValues) => {
    setFilters(next);
    setPage(0);
  };

  const changeStatus = (task: Task, status: TaskStatus) => {
    setStatusErrors((prev) => {
      const next = { ...prev };
      delete next[task.id];
      return next;
    });
    updateStatus.mutate(
      { taskId: task.id, status },
      {
        onError: (error) => setStatusErrors((prev) => ({ ...prev, [task.id]: errorMessage(error) })),
      },
    );
  };

  // No access to (or no such) project: show one clear message instead of an unusable board.
  const accessError = [tasks.error, summary.error].find(
    (error) => error instanceof ApiError && (error.status === 403 || error.status === 404),
  );
  if (accessError) {
    return (
      <div className="page">
        <Link to="/projects" className="back-link">
          ← Projects
        </Link>
        <ErrorState message={errorMessage(accessError)} />
      </div>
    );
  }

  const pendingStatusTaskId = updateStatus.isPending ? updateStatus.variables?.taskId : undefined;

  return (
    <div className="page">
      <div className="page-header">
        <div>
          <Link to="/projects" className="back-link">
            ← Projects
          </Link>
          <h1>{project?.name ?? (projects.isPending ? 'Loading…' : `Project #${projectId}`)}</h1>
          {project?.description ? <p className="muted">{project.description}</p> : null}
        </div>
        <Button onClick={() => setModal({ mode: 'create' })}>New task</Button>
      </div>

      {summary.isPending ? (
        <LoadingState label="Loading summary…" />
      ) : summary.isError ? (
        <ErrorState message={errorMessage(summary.error)} onRetry={() => summary.refetch()} />
      ) : (
        <SummaryBar summary={summary.data} />
      )}

      <TaskFilters value={filters} assignees={assignees} onChange={changeFilters} />

      {tasks.isPending ? (
        <LoadingState label="Loading tasks…" />
      ) : tasks.isError ? (
        <ErrorState message={errorMessage(tasks.error)} onRetry={() => tasks.refetch()} />
      ) : tasks.data.totalElements === 0 ? (
        filtersActive ? (
          <EmptyState title="No tasks match these filters.">
            <Button variant="secondary" onClick={() => changeFilters({ ...filters, priority: '', assigneeId: '' })}>
              Clear filters
            </Button>
          </EmptyState>
        ) : (
          <EmptyState title="No tasks in this project yet.">
            <Button onClick={() => setModal({ mode: 'create' })}>Create the first task</Button>
          </EmptyState>
        )
      ) : (
        <>
          <div className={`board ${tasks.isFetching ? 'board-refreshing' : ''}`.trim()}>
            {STATUSES.map((status) => {
              const columnTasks = tasks.data.content.filter((task) => task.status === status);
              return (
                <section key={status} className="board-column" aria-label={STATUS_LABELS[status]}>
                  <h2 className="board-column-title">
                    {STATUS_LABELS[status]} <span className="count">{columnTasks.length}</span>
                  </h2>
                  {columnTasks.length === 0 ? (
                    <p className="column-empty">No tasks</p>
                  ) : (
                    columnTasks.map((task) => (
                      <TaskCard
                        key={task.id}
                        task={task}
                        statusUpdating={pendingStatusTaskId === task.id}
                        error={statusErrors[task.id]}
                        onStatusChange={changeStatus}
                        onEdit={(t) => setModal({ mode: 'edit', task: t })}
                      />
                    ))
                  )}
                </section>
              );
            })}
          </div>
          <Pagination page={tasks.data.page} totalPages={tasks.data.totalPages} onPageChange={setPage} />
        </>
      )}

      <Modal title={modal?.mode === 'edit' ? 'Edit task' : 'New task'} open={modal !== null} onClose={() => setModal(null)}>
        {modal ? (
          <TaskForm
            key={modal.mode === 'edit' ? modal.task.id : 'new'}
            task={modal.mode === 'edit' ? modal.task : undefined}
            assigneeSuggestions={assignees}
            onCancel={() => setModal(null)}
            onSubmit={async (input) => {
              if (modal.mode === 'edit') {
                await updateTask.mutateAsync({ taskId: modal.task.id, input: { ...input, status: modal.task.status } });
              } else {
                await createTask.mutateAsync(input);
              }
              setModal(null);
            }}
            onDelete={
              modal.mode === 'edit'
                ? async () => {
                    await deleteTask.mutateAsync(modal.task.id);
                    setModal(null);
                  }
                : undefined
            }
          />
        ) : null}
      </Modal>
    </div>
  );
}
