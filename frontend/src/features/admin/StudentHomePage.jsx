import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { getApiErrorMessage } from '../../api/client';
import { adminApi } from './adminApi';

export default function StudentHomePage() {
  const [data, setData] = useState(null);
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(true);

  useEffect(() => {
    let active = true;
    adminApi
      .getStudentHome()
      .then((res) => {
        if (active) setData(res);
      })
      .catch((err) => {
        if (active) setError(getApiErrorMessage(err, 'Unable to load student home.'));
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
    };
  }, []);

  if (loading) {
    return <p className="text-sm text-slate-600">Loading your route and notices...</p>;
  }

  if (error) {
    return (
      <div className="rounded-lg border border-red-200 bg-red-50 p-4 text-sm text-red-700">
        {error}
      </div>
    );
  }

  const { student, assignedRoute, assignedStop, activeTrip, todayTrips, announcements } = data;

  return (
    <div className="space-y-5">
      {/* Header Summary */}
      <section className="rounded-xl border bg-white p-5">
        <h1 className="text-xl font-bold text-slate-900">Welcome, {student.fullName}</h1>
        <p className="mt-1 text-sm text-slate-600">
          ID: <span className="font-mono">{student.loginId}</span>
          {assignedRoute
            ? ` · Route: ${assignedRoute.routeCode} (${assignedRoute.routeName})`
            : ' · No route assigned yet'}
          {assignedStop ? ` · Boarding Stop: #${assignedStop.stopOrder} ${assignedStop.stopName}` : ''}
        </p>
      </section>

      {/* Today's Trip Summary */}
      <section className="rounded-xl border bg-white p-5 space-y-2">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <h2 className="font-semibold text-slate-900">Today&apos;s Bus Trip</h2>
          <div className="flex flex-wrap gap-2">
            <Link
              to="/student/track"
              className="rounded-lg border border-indigo-300 bg-white px-3 py-1.5 text-xs font-semibold text-indigo-700 hover:bg-indigo-50"
            >
              Live Tracking
            </Link>
            <Link
              to="/student/scan"
              className="rounded-lg bg-indigo-600 px-3 py-1.5 text-xs font-semibold text-white hover:bg-indigo-700"
            >
              Scan Boarding QR
            </Link>
          </div>
        </div>
        {!activeTrip ? (
          <p className="text-sm text-slate-500">No trip scheduled for your route today.</p>
        ) : (
          <div className="rounded-lg bg-slate-50 p-3.5 text-sm space-y-1">
            <div>
              Trip <b>#{activeTrip.id}</b> · Status: <b>{activeTrip.status}</b> · Start:{' '}
              <b>{activeTrip.scheduledStartTime}</b>
            </div>
            <div className="text-slate-600">
              Bus: <b>{activeTrip.busNumber}</b> · Driver: <b>{activeTrip.driverName}</b> · Delay:{' '}
              <b>{activeTrip.currentDelayMin} min</b> · Signal: <b>{activeTrip.signalStatus}</b>
            </div>
            {activeTrip.incidentFlag !== 'NONE' && (
              <div className="text-red-700 font-medium">
                Incident: {activeTrip.incidentFlag} {activeTrip.incidentNote ? `— ${activeTrip.incidentNote}` : ''}
              </div>
            )}
            <p className="pt-1 text-xs text-slate-500">
              Total trips scheduled today: {todayTrips.length}. Open Live Tracking for stop timeline &amp; ETA.
            </p>
          </div>
        )}
      </section>

      {/* Assigned Route Stops */}
      {assignedRoute && (
        <section className="rounded-xl border bg-white p-5">
          <h2 className="font-semibold text-slate-900">Route Stops ({assignedRoute.routeCode})</h2>
          <ol className="mt-2 space-y-1.5 text-sm">
            {assignedRoute.stops.map((s) => {
              const isMine = assignedStop && assignedStop.id === s.id;
              return (
                <li
                  key={s.id}
                  className={`rounded px-3 py-1.5 ${
                    isMine ? 'bg-indigo-50 font-semibold text-indigo-900 border border-indigo-200' : 'bg-slate-50'
                  }`}
                >
                  #{s.stopOrder} {s.stopName} (+{s.scheduledOffsetMin} min){isMine ? ' ← Your Stop' : ''}
                </li>
              );
            })}
          </ol>
        </section>
      )}

      {/* Active Announcements */}
      <section className="rounded-xl border bg-white p-5 space-y-2">
        <h2 className="font-semibold text-slate-900">Transport Announcements</h2>
        {announcements.length === 0 ? (
          <p className="text-sm text-slate-500">No active notices right now.</p>
        ) : (
          <div className="space-y-2">
            {announcements.map((a) => (
              <div key={a.id} className="rounded-lg border p-3 text-sm">
                <div className="flex items-center gap-2">
                  <span
                    className={`rounded px-1.5 py-0.5 text-xs font-semibold ${
                      a.priority === 'URGENT' ? 'bg-red-100 text-red-700' : 'bg-slate-100 text-slate-700'
                    }`}
                  >
                    {a.priority}
                  </span>
                  <span className="font-semibold">{a.title}</span>
                  <span className="text-xs text-slate-500">({a.routeCode || 'ALL ROUTES'})</span>
                </div>
                <p className="mt-1 text-slate-600">{a.body}</p>
              </div>
            ))}
          </div>
        )}
      </section>
    </div>
  );
}