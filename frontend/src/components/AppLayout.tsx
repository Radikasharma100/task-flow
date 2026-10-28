import { Link, Outlet } from 'react-router-dom';
import { useAuth } from '../auth/AuthContext';
import { Button } from './Button';

export function AppLayout() {
  const { user, logout } = useAuth();
  return (
    <div className="app">
      <header className="app-header">
        <Link to="/projects" className="brand">
          TaskFlow
        </Link>
        <div className="app-header-user">
          {user ? <span className="user-name">{user.name}</span> : null}
          <Button variant="ghost" onClick={() => logout()}>
            Log out
          </Button>
        </div>
      </header>
      <main className="app-main">
        <Outlet />
      </main>
    </div>
  );
}
