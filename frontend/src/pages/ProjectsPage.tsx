import { useState } from 'react';
import { Link } from 'react-router-dom';
import { errorMessage } from '../api/errors';
import { Button } from '../components/Button';
import { Modal } from '../components/Modal';
import { ProjectForm } from '../components/ProjectForm';
import { EmptyState, ErrorState, LoadingState } from '../components/StateViews';
import { useCreateProject, useProjects } from '../hooks/useProjects';

export function ProjectsPage() {
  const projects = useProjects();
  const createProject = useCreateProject();
  const [creating, setCreating] = useState(false);

  return (
    <div className="page">
      <div className="page-header">
        <h1>Projects</h1>
        <Button onClick={() => setCreating(true)}>New project</Button>
      </div>

      {projects.isPending ? (
        <LoadingState label="Loading projects…" />
      ) : projects.isError ? (
        <ErrorState message={errorMessage(projects.error)} onRetry={() => projects.refetch()} />
      ) : projects.data.length === 0 ? (
        <EmptyState title="You have no projects yet.">
          <Button onClick={() => setCreating(true)}>Create your first project</Button>
        </EmptyState>
      ) : (
        <ul className="project-list">
          {projects.data.map((project) => (
            <li key={project.id}>
              <Link to={`/projects/${project.id}`} className="project-card">
                <h2>{project.name}</h2>
                {project.description ? <p>{project.description}</p> : <p className="muted">No description</p>}
              </Link>
            </li>
          ))}
        </ul>
      )}

      <Modal title="New project" open={creating} onClose={() => setCreating(false)}>
        <ProjectForm
          onCancel={() => setCreating(false)}
          onSubmit={async (input) => {
            await createProject.mutateAsync(input);
            setCreating(false);
          }}
        />
      </Modal>
    </div>
  );
}
