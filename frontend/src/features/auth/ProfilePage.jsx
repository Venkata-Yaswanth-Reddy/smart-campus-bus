import { useEffect, useState } from 'react';
import { CheckCircle2, KeyRound, Mail, MapPin, Route as RouteIcon, ShieldCheck, User } from 'lucide-react';
import { getApiErrorMessage } from '../../api/client';
import { authApi } from './authApi';
import { useAuth } from './AuthContext';

export default function ProfilePage() {
  const { user } = useAuth();

  const [otpRequested, setOtpRequested] = useState(false);
  const [otp, setOtp] = useState('');
  const [newPassword, setNewPassword] = useState('');
  const [confirmPassword, setConfirmPassword] = useState('');
  const [statusMessage, setStatusMessage] = useState('');
  const [error, setError] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [cooldown, setCooldown] = useState(0);

  useEffect(() => {
    if (cooldown <= 0) return undefined;
    const timer = setInterval(() => {
      setCooldown((prev) => (prev > 1 ? prev - 1 : 0));
    }, 1000);
    return () => clearInterval(timer);
  }, [cooldown]);

  const handleRequestOtp = async () => {
    setError('');
    setStatusMessage('');
    setSubmitting(true);
    try {
      const res = await authApi.requestPasswordChange();
      setStatusMessage(res.message || 'Verification OTP sent to your email.');
      setOtpRequested(true);
      setCooldown(60);
    } catch (err) {
      setError(getApiErrorMessage(err, 'Could not request password change OTP.'));
    } finally {
      setSubmitting(false);
    }
  };

  const handleConfirmChange = async (e) => {
    e.preventDefault();
    setError('');
    setStatusMessage('');

    if (!/^\d{6}$/.test(otp.trim())) {
      setError('Enter the 6-digit OTP sent to your email.');
      return;
    }
    if (newPassword.length < 8) {
      setError('New password must be at least 8 characters.');
      return;
    }
    if (newPassword !== confirmPassword) {
      setError('Passwords do not match.');
      return;
    }

    setSubmitting(true);
    try {
      const res = await authApi.confirmPasswordChange(otp.trim(), newPassword);
      setStatusMessage(res.message || 'Password updated successfully.');
      setOtp('');
      setNewPassword('');
      setConfirmPassword('');
      setOtpRequested(false);
    } catch (err) {
      setError(getApiErrorMessage(err, 'Could not update password.'));
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="mx-auto max-w-2xl space-y-6">
      {/* Account Details Card */}
      <section className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
        <div className="flex items-center justify-between gap-4">
          <div>
            <h1 className="text-xl font-bold text-slate-900">Account Profile</h1>
            <p className="text-sm text-slate-500">Your campus transport identity and assignment</p>
          </div>
          <span className="rounded-full bg-indigo-50 px-3 py-1 text-xs font-semibold text-indigo-700 border border-indigo-200">
            {user?.role}
          </span>
        </div>

        <dl className="mt-5 grid grid-cols-1 gap-4 sm:grid-cols-2">
          <div className="rounded-xl bg-slate-50 p-3.5">
            <dt className="flex items-center gap-1.5 text-xs font-medium text-slate-500">
              <User className="h-3.5 w-3.5" /> Full Name
            </dt>
            <dd className="mt-1 text-sm font-semibold text-slate-900">{user?.fullName}</dd>
          </div>

          <div className="rounded-xl bg-slate-50 p-3.5">
            <dt className="flex items-center gap-1.5 text-xs font-medium text-slate-500">
              <ShieldCheck className="h-3.5 w-3.5" /> Login ID
            </dt>
            <dd className="mt-1 font-mono text-sm font-semibold text-slate-900">{user?.loginId}</dd>
          </div>

          <div className="rounded-xl bg-slate-50 p-3.5 sm:col-span-2">
            <dt className="flex items-center gap-1.5 text-xs font-medium text-slate-500">
              <Mail className="h-3.5 w-3.5" /> Registered Email
            </dt>
            <dd className="mt-1 text-sm font-semibold text-slate-900">{user?.email}</dd>
          </div>

          {user?.assignedRoute && (
            <div className="rounded-xl bg-slate-50 p-3.5">
              <dt className="flex items-center gap-1.5 text-xs font-medium text-slate-500">
                <RouteIcon className="h-3.5 w-3.5" /> Assigned Route
              </dt>
              <dd className="mt-1 text-sm font-semibold text-slate-900">
                {user.assignedRoute.routeCode} — {user.assignedRoute.routeName}
              </dd>
            </div>
          )}

          {user?.assignedStop && (
            <div className="rounded-xl bg-slate-50 p-3.5">
              <dt className="flex items-center gap-1.5 text-xs font-medium text-slate-500">
                <MapPin className="h-3.5 w-3.5" /> Assigned Stop
              </dt>
              <dd className="mt-1 text-sm font-semibold text-slate-900">
                #{user.assignedStop.stopOrder} {user.assignedStop.stopName}
              </dd>
            </div>
          )}
        </dl>
      </section>

      {/* Change Password Card */}
      <section className="rounded-2xl border border-slate-200 bg-white p-6 shadow-sm">
        <div className="flex items-center gap-2">
          <KeyRound className="h-5 w-5 text-indigo-600" />
          <h2 className="text-lg font-bold text-slate-900">Change Password</h2>
        </div>
        <p className="mt-1 text-sm text-slate-500">
          For security, changing your password requires a 6-digit OTP sent to {user?.email}.
        </p>

        {statusMessage && (
          <div className="mt-4 flex items-start gap-2 rounded-lg border border-emerald-200 bg-emerald-50 p-3 text-sm text-emerald-800">
            <CheckCircle2 className="mt-0.5 h-4 w-4 shrink-0" />
            <span>{statusMessage}</span>
          </div>
        )}

        {error && (
          <div className="mt-4 rounded-lg border border-red-200 bg-red-50 p-3 text-sm text-red-700">
            {error}
          </div>
        )}

        {!otpRequested ? (
          <button
            type="button"
            onClick={handleRequestOtp}
            disabled={submitting || cooldown > 0}
            className="mt-5 rounded-lg bg-indigo-600 px-4 py-2.5 text-sm font-semibold text-white hover:bg-indigo-700 disabled:opacity-60 cursor-pointer"
          >
            {submitting
              ? 'Sending OTP...'
              : cooldown > 0
                ? `Wait ${cooldown}s to Request OTP`
                : 'Send Password Change OTP'}
          </button>
        ) : (
          <form onSubmit={handleConfirmChange} className="mt-5 space-y-4">
            <div>
              <label htmlFor="changeOtp" className="block text-sm font-medium text-slate-700">
                6-Digit Email OTP
              </label>
              <input
                id="changeOtp"
                type="text"
                inputMode="numeric"
                maxLength={6}
                value={otp}
                onChange={(e) => setOtp(e.target.value.replace(/\D/g, '').slice(0, 6))}
                placeholder="000000"
                className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2.5 text-center font-mono text-lg tracking-[0.35em] focus:border-indigo-500 focus:outline-none focus:ring-2 focus:ring-indigo-500/20"
                required
              />
            </div>

            <div className="grid grid-cols-1 gap-4 sm:grid-cols-2">
              <div>
                <label htmlFor="changeNewPwd" className="block text-sm font-medium text-slate-700">
                  New Password
                </label>
                <input
                  id="changeNewPwd"
                  type="password"
                  value={newPassword}
                  onChange={(e) => setNewPassword(e.target.value)}
                  placeholder="Min 8 characters"
                  className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2.5 text-sm focus:border-indigo-500 focus:outline-none focus:ring-2 focus:ring-indigo-500/20"
                  required
                />
              </div>

              <div>
                <label htmlFor="changeConfirmPwd" className="block text-sm font-medium text-slate-700">
                  Confirm New Password
                </label>
                <input
                  id="changeConfirmPwd"
                  type="password"
                  value={confirmPassword}
                  onChange={(e) => setConfirmPassword(e.target.value)}
                  placeholder="Re-enter password"
                  className="mt-1 w-full rounded-lg border border-slate-300 px-3 py-2.5 text-sm focus:border-indigo-500 focus:outline-none focus:ring-2 focus:ring-indigo-500/20"
                  required
                />
              </div>
            </div>

            <div className="flex flex-wrap items-center justify-between gap-3 pt-1">
              <button
                type="submit"
                disabled={submitting}
                className="rounded-lg bg-indigo-600 px-5 py-2.5 text-sm font-semibold text-white hover:bg-indigo-700 disabled:opacity-60 cursor-pointer"
              >
                {submitting ? 'Updating...' : 'Update Password'}
              </button>

              <button
                type="button"
                onClick={handleRequestOtp}
                disabled={cooldown > 0 || submitting}
                className="text-sm font-medium text-indigo-600 hover:text-indigo-500 disabled:text-slate-400 cursor-pointer"
              >
                {cooldown > 0 ? `Resend OTP in ${cooldown}s` : 'Resend OTP'}
              </button>
            </div>
          </form>
        )}
      </section>
    </div>
  );
}