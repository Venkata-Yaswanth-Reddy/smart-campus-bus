import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom';
import AppLayout from './features/auth/AppLayout';
import { AuthProvider, getHomePathForRole, useAuth } from './features/auth/AuthContext';
import ForgotPasswordPage from './features/auth/ForgotPasswordPage';
import LoginPage from './features/auth/LoginPage';
import ProfilePage from './features/auth/ProfilePage';
import ProtectedRoute from './features/auth/ProtectedRoute';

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

function RolePlaceholder({ title, description }) {
  const { user } = useAuth();
  return (
    <div className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
      <h1 className="text-2xl font-bold text-slate-900">{title}</h1>
      <p className="mt-1 text-sm text-slate-500">{description}</p>
      <div className="mt-4 rounded-xl bg-slate-50 p-4 text-sm text-slate-700">
        Signed in as <span className="font-semibold">{user?.fullName}</span> (
        <span className="font-mono">{user?.loginId}</span>) — Role:{' '}
        <span className="font-semibold">{user?.role}</span>.
      </div>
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
              <Route
                path="/student/*"
                element={
                  <RolePlaceholder
                    title="Student Portal"
                    description="Notices, QR boarding scanner, and live bus tracking will load here in Phase 2."
                  />
                }
              />
            </Route>
          </Route>

          {/* Driver Routes */}
          <Route element={<ProtectedRoute allowedRoles={['DRIVER']} />}>
            <Route element={<AppLayout />}>
              <Route
                path="/driver/*"
                element={
                  <RolePlaceholder
                    title="Driver Console"
                    description="Today's trips, rotating QR Boarding Mode, and GPS Transit Mode will load here in Phase 2."
                  />
                }
              />
            </Route>
          </Route>

          {/* Admin Routes */}
          <Route element={<ProtectedRoute allowedRoles={['ADMIN']} />}>
            <Route element={<AppLayout />}>
              <Route
                path="/admin/*"
                element={
                  <RolePlaceholder
                    title="Transport Admin Dashboard"
                    description="Roster CSV import, fleet/routes/trips, notices, and boarding audit logs will load here in Phase 2."
                  />
                }
              />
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