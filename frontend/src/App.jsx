import { BrowserRouter, NavLink, Navigate, Outlet, Route, Routes } from 'react-router-dom';
import AdminDashboardPage from './features/admin/AdminDashboardPage';
import StudentHomePage from './features/admin/StudentHomePage';
import AppLayout from './features/auth/AppLayout';
import { AuthProvider, getHomePathForRole, useAuth } from './features/auth/AuthContext';
import ForgotPasswordPage from './features/auth/ForgotPasswordPage';
import LoginPage from './features/auth/LoginPage';
import ProfilePage from './features/auth/ProfilePage';
import ProtectedRoute from './features/auth/ProtectedRoute';
import DriverBoardingPage from './features/boarding/DriverBoardingPage';
import StudentQrScanPage from './features/boarding/StudentQrScanPage';
import AdminLiveMonitorPage from './features/tracking/AdminLiveMonitorPage';
import StudentTrackingPage from './features/tracking/StudentTrackingPage';

function RootRedirect() {
  const { isAuthenticated, user, loading } = useAuth();
  if (loading) {
    return (
      <div className="min-h-screen bg-slate-50 flex items-center justify-center p-6">
        <p className="text-sm font-medium text-slate-600">Loading...</p>
      </div>
    );
  }
  return <Navigate to={isAuthenticated ? getHomePathForRole(user.role) : '/login'} replace />;
}

function AdminRouteLayout() {
  const linkClass = ({ isActive }) =>
    `rounded-lg border px-3 py-1.5 text-xs font-semibold ${
      isActive
        ? 'border-indigo-600 bg-indigo-600 text-white'
        : 'border-slate-300 bg-white text-slate-700 hover:bg-slate-100'
    }`;

  return (
    <div className="space-y-4">
      <nav className="flex flex-wrap gap-2">
        <NavLink to="/admin" end className={linkClass}>
          Admin Console
        </NavLink>
        <NavLink to="/admin/live" className={linkClass}>
          Live Fleet Monitor
        </NavLink>
      </nav>
      <Outlet />
    </div>
  );
}

export default function App() {
  return (
    <BrowserRouter>
      <AuthProvider>
        <Routes>
          {/* Public Auth Routes */}
          <Route path="/login" element={<LoginPage />} />
          <Route path="/forgot-password" element={<ForgotPasswordPage />} />

          {/* Authenticated Shared Routes */}
          <Route element={<ProtectedRoute />}>
            <Route element={<AppLayout />}>
              <Route path="/profile" element={<ProfilePage />} />
            </Route>
          </Route>

          {/* Student Routes */}
          <Route element={<ProtectedRoute allowedRoles={['STUDENT']} />}>
            <Route element={<AppLayout />}>
              <Route path="/student" element={<StudentHomePage />} />
              <Route path="/student/scan" element={<StudentQrScanPage />} />
              <Route path="/student/track" element={<StudentTrackingPage />} />
              <Route path="/student/*" element={<Navigate to="/student" replace />} />
            </Route>
          </Route>

          {/* Driver Routes */}
          <Route element={<ProtectedRoute allowedRoles={['DRIVER']} />}>
            <Route element={<AppLayout />}>
              <Route path="/driver/*" element={<DriverBoardingPage />} />
            </Route>
          </Route>

          {/* Admin Routes */}
          <Route element={<ProtectedRoute allowedRoles={['ADMIN']} />}>
            <Route element={<AppLayout />}>
              <Route element={<AdminRouteLayout />}>
                <Route path="/admin" element={<AdminDashboardPage />} />
                <Route path="/admin/live" element={<AdminLiveMonitorPage />} />
                <Route path="/admin/*" element={<Navigate to="/admin" replace />} />
              </Route>
            </Route>
          </Route>

          {/* Fallback */}
          <Route path="/" element={<RootRedirect />} />
          <Route path="*" element={<RootRedirect />} />
        </Routes>
      </AuthProvider>
    </BrowserRouter>
  );
}