import { ChevronLeft, ChevronRight } from "lucide-react";

/** page is zero-based (as in the API). */
export default function Pagination({ page, size, totalElements, totalPages, onChange }) {
  if (!totalElements) return null;
  const from = page * size + 1;
  const to = Math.min((page + 1) * size, totalElements);
  return (
    <nav className="fn-pagination" aria-label="Pagination">
      <span>Showing {from}-{to} of {totalElements}</span>
      <span className="d-flex align-items-center gap-2">
        <button type="button" className="btn btn-outline-secondary btn-sm" disabled={page <= 0} onClick={() => onChange(page - 1)} aria-label="Previous page">
          <ChevronLeft size={16} />
        </button>
        <span>Page {page + 1} of {Math.max(totalPages, 1)}</span>
        <button type="button" className="btn btn-outline-secondary btn-sm" disabled={page + 1 >= totalPages} onClick={() => onChange(page + 1)} aria-label="Next page">
          <ChevronRight size={16} />
        </button>
      </span>
    </nav>
  );
}
