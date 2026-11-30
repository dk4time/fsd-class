import { Navigate, useLocation } from 'react-router-dom';
import { useAuth } from './AuthContext.jsx';
import Spinner from '../components/Spinner.jsx';

/** Not logged in -> login page. Wrong role -> a friendly message (the API would refuse anyway). */
export default function RequireAuth({ roles, children }) {
  const { user, loading } = useAuth();
  const location = useLocation();

  if (loading) return <Spinner label="Checking your session…" />;
  if (!user) return <Navigate to="/login" replace state={{ from: location.pathname }} />;
  if (roles && !roles.includes(user.role)) {
    return (
      <div className="card empty">
        <h2>Not available for your role</h2>
        <p>This page is for {roles.join(' / ')} only.</p>
      </div>
    );
  }
  return children;
}
