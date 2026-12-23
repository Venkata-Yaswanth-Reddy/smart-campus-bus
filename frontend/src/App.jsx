import { useEffect, useState } from 'react';
import apiClient from './api/client';

export default function App() {
  const [health, setHealth] = useState(null);
  const [error, setError] = useState('');

  useEffect(() => {
    apiClient
      .get('/api/health')
      .then((res) => setHealth(res.data))
      .catch((err) => setError(err.message || 'Failed to reach backend'));
  }, []);

  return (
    <div className="min-h-screen bg-slate-950 text-slate-100 flex items-center justify-center p-6">
      <div className="w-full max-w-md rounded-xl border border-slate-800 bg-slate-900 p-6 shadow-lg">
        <h1 className="text-xl font-bold tracking-tight">Smart Campus Bus</h1>
        <p className="mt-1 text-sm text-slate-400">Phase 0 — Full-Stack Connectivity Check</p>

        <div className="mt-5 rounded-lg bg-slate-950 p-4 font-mono text-sm">
          {error && <p className="text-red-400">Error: {error}</p>}
          {!error && !health && <p className="text-slate-400">Connecting to backend...</p>}
          {health && (
            <div className="space-y-1 text-emerald-400">
              <p>Backend Status: {health.status}</p>
              <p>Database: {health.database}</p>
              <p>Routes Seeded: {health.routesSeeded}</p>
              <p>Users Seeded: {health.usersSeeded}</p>
            </div>
          )}
        </div>
      </div>
    </div>
  );
}