import { Link } from 'react-router-dom';

export default function NotFoundPage() {
  return (
    <div className="card empty">
      <h2>Page not found</h2>
      <p><Link to="/">Back to the dashboard</Link></p>
    </div>
  );
}
