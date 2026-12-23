import { useEffect, useState } from 'react';
import { ArrowLeft, Bus, KeyRound, Lock, MailCheck, User } from 'lucide-react';
import { Link, Navigate, useNavigate } from 'react-router-dom';
import { getApiErrorMessage } from '../../api/client';
import { authApi } from './authApi';
import { getHomePathForRole, useAuth } from './AuthContext';

export default function LoginPage() {
  const { isAuthenticated, user, loginSuccess } = useAuth();
  const navigate = useNavigate();

  const [step, setStep] = useState('CREDENTIALS'); // CREDENTIALS | OTP
  const [loginId, setLoginId] = useState('');
  const [password, setPassword] = useState('');
  const [otp, setOtp] = useState('');
  const [infoMessage, setInfoMessage] = useState('');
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

  if (isAuthenticated) {
    return <Navigate to={getHomePathForRole(user.role)} replace />;
  }

  const handleInitiate = async (e) => {
    e.preventDefault();
    setError('');
    setInfoMessage('');

    if (!loginId.trim() || !password) {
      setError('Enter both your Login ID and password.');
      return;
    }

    setSubmitting(true);
    try {
      const res = await authApi.initiateLogin(loginId.trim(), password);
      setInfoMessage(res.message || 'Verification OTP sent to your email.');
      setOtp('');
      setCooldown(60);
      setStep('OTP');
    } catch (err) {
      setError(getApiErrorMessage(err, 'Unable to verify credentials.'));
    } finally {
      setSubmitting(false);
    }
  };

  const handleResendOtp = async () => {
    if (cooldown > 0 || submitting) return;
    setError('');
    setSubmitting(true);
    try {
      const res = await authApi.initiateLogin(loginId.trim(), password);
      setInfoMessage(res.message || 'A new OTP has been sent to your email.');
      setCooldown(60);
    } catch (err) {
      setError(getApiErrorMessage(err, 'Unable to resend OTP right now.'));
    } finally {
      setSubmitting(false);
    }
  };

  const handleVerifyOtp = async (e) => {
    e.preventDefault();
    setError('');

    if (!/^\d{6}$/.test(otp.trim())) {
      setError('Enter the 6-digit numeric OTP sent to your email.');
      return;
    }

    setSubmitting(true);
    try {
      const { token, user: profile } = await authApi.verifyLoginOtp(loginId.trim(), otp.trim());
      loginSuccess(token, profile);
      navigate(getHomePathForRole(profile.role), { replace: true });
    } catch (err) {
      setError(getApiErrorMessage(err, 'OTP verification failed.'));
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="min-h-screen bg-slate-100 flex items-center justify-center px-4 py-10">
      <div className="w-full max-w-md rounded-2xl border border-slate-200 bg-white p-6 sm:p-8 shadow-sm">
        <div className="flex flex-col items-center text-center">
          <div className="flex h-12 w-12 items-center justify-center rounded-xl bg-indigo-600 text-white shadow-sm">
            <Bus className="h-6 w-6" />
          </div>
          <h1 className="mt-4 text-2xl font-bold tracking-tight text-slate-900">
            Smart Campus Bus
          </h1>
          <p className="mt-1 text-sm text-slate-500">
            {step === 'CREDENTIALS'
              ? 'Sign in with your Reg No, Driver ID, or Admin ID'
              : 'Enter the 6-digit verification code sent to your email'}
          </p>
        </div>

        {infoMessage && (
          <div className="mt-5 flex items-start gap-2 rounded-lg border border-emerald-200 bg-emerald-50 p-3 text-sm text-emerald-800">
            <MailCheck className="mt-0.5 h-4 w-4 shrink-0" />
            <span>{infoMessage}</span>
          </div>
        )}

        {error && (
          <div className="mt-5 rounded-lg border border-red-200 bg-red-50 p-3 text-sm text-red-700">
            {error}
          </div>
        )}

        {step === 'CREDENTIALS' ? (
          <form onSubmit={handleInitiate} className="mt-6 space-y-4">
            <div>
              <label htmlFor="loginId" className="block text-sm font-medium text-slate-700">
                Login ID
              </label>
              <div className="relative mt-1">
                <User className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-slate-400" />
                <input
                  id="loginId"
                  type="text"
                  autoComplete="username"
                  value={loginId}
                  onChange={(e) => setLoginId(e.target.value)}
                  placeholder="e.g. 23BCE0001 / DRV001 / ADM001"
                  className="w-full rounded-lg border border-slate-300 py-2.5 pl-10 pr-3 text-sm text-slate-900 focus:border-indigo-500 focus:outline-none focus:ring-2 focus:ring-indigo-500/20"
                  required
                />
              </div>
            </div>

            <div>
              <div className="flex items-center justify-between">
                <label htmlFor="password" className="block text-sm font-medium text-slate-700">
                  Password
                </label>
                <Link
                  to="/forgot-password"
                  className="text-xs font-medium text-indigo-600 hover:text-indigo-500"
                >
                  Forgot password?
                </Link>
              </div>
              <div className="relative mt-1">
                <Lock className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-slate-400" />
                <input
                  id="password"
                  type="password"
                  autoComplete="current-password"
                  value={password}
                  onChange={(e) => setPassword(e.target.value)}
                  placeholder="Enter your password"
                  className="w-full rounded-lg border border-slate-300 py-2.5 pl-10 pr-3 text-sm text-slate-900 focus:border-indigo-500 focus:outline-none focus:ring-2 focus:ring-indigo-500/20"
                  required
                />
              </div>
            </div>

            <button
              type="submit"
              disabled={submitting}
              className="w-full rounded-lg bg-indigo-600 py-2.5 text-sm font-semibold text-white hover:bg-indigo-700 disabled:opacity-60 cursor-pointer"
            >
              {submitting ? 'Sending OTP...' : 'Continue'}
            </button>
          </form>
        ) : (
          <form onSubmit={handleVerifyOtp} className="mt-6 space-y-4">
            <div>
              <label htmlFor="otp" className="block text-sm font-medium text-slate-700">
                6-Digit OTP for <span className="font-semibold text-slate-900">{loginId}</span>
              </label>
              <div className="relative mt-1">
                <KeyRound className="pointer-events-none absolute left-3 top-1/2 h-4 w-4 -translate-y-1/2 text-slate-400" />
                <input
                  id="otp"
                  type="text"
                  inputMode="numeric"
                  maxLength={6}
                  autoComplete="one-time-code"
                  value={otp}
                  onChange={(e) => setOtp(e.target.value.replace(/\D/g, '').slice(0, 6))}
                  placeholder="000000"
                  className="w-full rounded-lg border border-slate-300 py-2.5 pl-10 pr-3 text-center font-mono text-lg tracking-[0.35em] text-slate-900 focus:border-indigo-500 focus:outline-none focus:ring-2 focus:ring-indigo-500/20"
                  required
                />
              </div>
              <p className="mt-1.5 text-xs text-slate-500">
                Code expires in 5 minutes (max 3 attempts).
              </p>
            </div>

            <button
              type="submit"
              disabled={submitting || otp.length !== 6}
              className="w-full rounded-lg bg-indigo-600 py-2.5 text-sm font-semibold text-white hover:bg-indigo-700 disabled:opacity-60 cursor-pointer"
            >
              {submitting ? 'Verifying...' : 'Verify & Sign In'}
            </button>

            <div className="flex items-center justify-between pt-1 text-sm">
              <button
                type="button"
                onClick={() => {
                  setStep('CREDENTIALS');
                  setOtp('');
                  setError('');
                  setInfoMessage('');
                }}
                className="inline-flex items-center gap-1 font-medium text-slate-600 hover:text-slate-900 cursor-pointer"
              >
                <ArrowLeft className="h-4 w-4" />
                Back
              </button>

              <button
                type="button"
                onClick={handleResendOtp}
                disabled={cooldown > 0 || submitting}
                className="font-medium text-indigo-600 hover:text-indigo-500 disabled:text-slate-400 cursor-pointer"
              >
                {cooldown > 0 ? `Resend OTP in ${cooldown}s` : 'Resend OTP'}
              </button>
            </div>
          </form>
        )}
      </div>
    </div>
  );
}