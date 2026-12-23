import { Bus, LogOut, UserCircle } from 'lucide-react';
import { Link, Outlet, useNavigate } from 'react-router-dom';
import { getHomePathForRole, useAuth } from './AuthContext';

const ROLE_STYLES = {
  ADMIN: 'bg-purple-100 text-purple-800 border-purple-200',
  DRIVER: 'bg-amber-100 text-amber-800 border-amber-200',
  STUDENT: 'bg-emerald-100 text-emerald-800 border-emerald-200',
};

export default function AppLayout() {
  const { user, logout } = useAuth();
  const navigate = useNavigate();

  const handleLogout = () => {
    logout();
    navigate('/login', { replace: true });
  };

  return (
    <div className="min-h-screen bg-slate-50 text-slate-900 flex flex-col">
      <header className="sticky top-0 z-20 border-b border-slate-200 bg-white">
        <div className="mx-auto flex max-w-5xl items-center justify-between px-4 py-3">
          <Link
            to={getHomePathForRole(user?.role)}
            className="flex items-center gap-2 font-bold text-slate-900"
          >
            <span className="flex h-9 w-9 items-center justify-center rounded-lg bg-indigo-600 text-white">
              <Bus className="h-5 w-5" />
            </span>
            <span className="text-base sm:text-lg">Smart Campus Bus</span>
          </Link>

          <div className="flex items-center gap-2 sm:gap-3">
            {user?.role && (
              <span
                className={`hidden sm:inline-flex items-center rounded-full border px-2.5 py-0.5 text-xs font-semibold ${
                  ROLE_STYLES[user.role] || 'bg-slate-100 text-slate-700 border-slate-200'
                }`}
              >
                {user.role}
              </span>
            )}

            <Link
              to="/profile"
              className="inline-flex items-center gap-1.5 rounded-lg border border-slate-200 px-3 py-1.5 text-sm font-medium text-slate-700 hover:bg-slate-100"
            >
              <UserCircle className="h-4 w-4" />
              <span className="hidden sm:inline">{user?.fullName || 'Profile'}</span>
            </Link>

            <button
              type="button"
              onClick={handleLogout}
              className="inline-flex items-center gap-1.5 rounded-lg bg-slate-900 px-3 py-1.5 text-sm font-medium text-white hover:bg-slate-800 cursor-pointer"
            >
              <LogOut className="h-4 w-4" />
              <span className="hidden sm:inline">Logout</span>
            </button>
          </div>
        </div>
      </header>

      <main className="mx-auto w-full max-w-5xl flex-1 px-4 py-6">
        <Outlet />
      </main>
    </div>
  );
}