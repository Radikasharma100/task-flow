import type { ProjectSummary } from '../api/types';
import { STATUSES, STATUS_LABELS } from '../utils/format';

export function SummaryBar({ summary }: { summary: ProjectSummary }) {
  return (
    <section className="summary-bar" aria-label="Project summary">
      {STATUSES.map((status) => (
        <div key={status} className="summary-item">
          <span className="summary-value">{summary.byStatus[status] ?? 0}</span>
          <span className="summary-label">{STATUS_LABELS[status]}</span>
        </div>
      ))}
      <div className={`summary-item ${summary.overdue > 0 ? 'summary-overdue' : ''}`.trim()}>
        <span className="summary-value">{summary.overdue}</span>
        <span className="summary-label">Overdue</span>
      </div>
    </section>
  );
}
