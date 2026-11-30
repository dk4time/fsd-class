/** Works with the API's PageResponse: { page, totalPages, totalElements, first, last }. */
export default function Pagination({ page, onChange }) {
  if (!page || page.totalPages <= 1) {
    return page ? <div className="pagination muted">{page.totalElements} result(s)</div> : null;
  }
  return (
    <div className="pagination">
      <button className="btn btn-ghost" disabled={page.first} onClick={() => onChange(page.page - 1)}>← Previous</button>
      <span>Page {page.page + 1} of {page.totalPages} · {page.totalElements} result(s)</span>
      <button className="btn btn-ghost" disabled={page.last} onClick={() => onChange(page.page + 1)}>Next →</button>
    </div>
  );
}
