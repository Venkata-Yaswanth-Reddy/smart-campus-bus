import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { getApiErrorMessage } from '../../api/client';
import { adminApi } from './adminApi';

function formatTimeShort(value) {
  if (!value) return '--';
  return String(value).slice(0, 5);
}

function passBadge(used, refunded) {
  if (used) return { text: 'USED', cls: 'bg-slate-200 text-slate-700' };
  if (refunded) return { text: 'REFUNDED - READY', cls: 'bg-emerald-100 text-emerald-800' };
  return { text: 'AVAILABLE', cls: 'bg-indigo-100 text-indigo-800' };
}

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
    return <p className="text-sm text-slate-600">Loading your buses and notices...</p>;
  }

  if (error) {
    return (
      <div className="rounded-lg border border-red-200 bg-red-50 p-4 text-sm text-red-700">
        {error}
      </div>
    );
  }

  const { student, assignedStop, dailyPass, eligibleRoutes, todayTrips, announcements } = data;
  const inPass = passBadge(dailyPass.inboundUsed, dailyPass.inboundRefunded);
  const outPass = passBadge(dailyPass.outboundUsed, dailyPass.outboundRefunded);

  return (
    <div className="space-y-5">
      {/* Header Summary */}
      <section className="rounded-xl border bg-white p-5 space-y-3">
        <div className="flex flex-wrap items-start justify-between gap-3">
          <div>
            <h1 className="text-xl font-bold text-slate-900">Welcome, {student.fullName}</h1>
            <p className="mt-1 text-sm text-slate-600">
              ID: <span className="font-mono">{student.loginId}</span> · Assigned Stop:{' '}
              <b>{assignedStop ? assignedStop.stopName : 'Not assigned yet'}</b>
            </p>
          </div>
          <div className="flex flex-wrap gap-2">
            <Link
              to="/student/track"
              className="rounded-lg border border-indigo-300 bg-white px-3 py-1.5 text-xs font-semibold text-indigo-700 hover:bg-indigo-50"
            >
              Live Tracking &amp; Search
            </Link>
            <Link
              to="/student/scan"
              className="rounded-lg bg-indigo-600 px-3 py-1.5 text-xs font-semibold text-white hover:bg-indigo-700"
            >
              Scan Boarding QR
            </Link>
          </div>
        </div>

        {/* Daily Boarding Pass Status */}
        <div className="grid gap-2 sm:grid-cols-2">
          <div className="flex items-center justify-between rounded-lg border bg-slate-50 px-3 py-2 text-xs">
            <span className="font-semibold text-slate-700">Today&apos;s INBOUND Pass</span>
            <span className={`rounded px-2 py-0.5 font-semibold ${inPass.cls}`}>{inPass.text}</span>
          </div>
          <div className="flex items-center justify-between rounded-lg border bg-slate-50 px-3 py-2 text-xs">
            <span className="font-semibold text-slate-700">Today&apos;s OUTBOUND Pass</span>
            <span className={`rounded px-2 py-0.5 font-semibold ${outPass.cls}`}>{outPass.text}</span>
          </div>
        </div>

        {(dailyPass.inboundRefunded || dailyPass.outboundRefunded) && (
          <div className="rounded-lg border border-emerald-200 bg-emerald-50 p-3 text-xs text-emerald-900">
            A trip you boarded earlier today was cancelled. Your boarding pass has been refunded — you
            can board any eligible bus or replacement bus serving <b>{assignedStop?.stopName}</b>.
          </div>
        )}
      </section>

      {/* Today's Eligible Buses */}
      <section className="rounded-xl border bg-white p-5 space-y-3">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <h2 className="font-semibold text-slate-900">
            Today&apos;s Buses Serving {assignedStop ? assignedStop.stopName : 'Your Stop'}
          </h2>
          <span className="text-xs text-slate-500">{todayTrips.length} bus(es) scheduled</span>
        </div>

        {!assignedStop ? (
          <p className="text-sm text-slate-500">
            Ask your transport admin to assign your boarding stop.
          </p>
        ) : todayTrips.length === 0 ? (
          <p className="text-sm text-slate-500">
            No trips scheduled today on routes passing {assignedStop.stopName}.
          </p>
        ) : (
          <div className="grid gap-2.5 sm:grid-cols-2">
            {todayTrips.map((t) => (
              <div key={t.id} className="rounded-lg border bg-slate-50 p-3.5 text-sm space-y-1.5">
                <div className="flex flex-wrap items-center justify-between gap-1.5">
                  <div className="flex flex-wrap items-center gap-1.5">
                    <span className="font-mono font-bold text-slate-900">{t.routeCode}</span>
                    <span
                      className={`rounded px-1.5 py-0.5 text-[10px] font-semibold ${
                        t.direction === 'OUTBOUND'
                          ? 'bg-purple-100 text-purple-800'
                          : 'bg-sky-100 text-sky-800'
                      }`}
                    >
                      {t.direction}
                    </span>
                    {t.replacement && (
                      <span className="rounded bg-amber-100 px-1.5 py-0.5 text-[10px] font-bold text-amber-900">
                        REPLACEMENT
                      </span>
                    )}
                  </div>
                  <span className="rounded bg-slate-200 px-2 py-0.5 text-[11px] font-semibold text-slate-800">
                    {t.status}
                  </span>
                </div>

                <div className="text-xs text-slate-600">
                  Trip <b>#{t.id}</b> · Bus <b>{t.busNumber}</b> · Start{' '}
                  <b>{formatTimeShort(t.scheduledStartTime)}</b> · Delay <b>{t.currentDelayMin}m</b>
                </div>

                <div className="text-xs">
                  {t.showOccupancy && t.boardedCount != null ? (
                    <span className="font-semibold text-indigo-800">
                      Live Count: {t.boardedCount} / {t.busCapacity}
                    </span>
                  ) : t.direction === 'OUTBOUND' && t.status === 'IN_TRANSIT' ? (
                    <span className="text-slate-500">Departed campus (live count hidden)</span>
                  ) : (
                    <span className="text-slate-500">Capacity: {t.busCapacity}</span>
                  )}
                </div>

                {t.incidentFlag !== 'NONE' && (
                  <div className="text-xs font-medium text-red-700">
                    Alert: {t.incidentFlag}
                    {t.incidentNote ? ` - ${t.incidentNote}` : ''}
                  </div>
                )}
              </div>
            ))}
          </div>
        )}
      </section>

      {/* Eligible Routes Serving Student's Stop */}
      {eligibleRoutes.length > 0 && (
        <section className="rounded-xl border bg-white p-5 space-y-3">
          <h2 className="font-semibold text-slate-900">Routes Passing {assignedStop?.stopName}</h2>
          <div className="space-y-3">
            {eligibleRoutes.map((route) => (
              <div key={route.id} className="rounded-lg border p-3.5 space-y-2">
                <div className="flex flex-wrap items-center gap-2 text-sm">
                  <span className="font-mono font-bold">{route.routeCode}</span>
                  <span
                    className={`rounded px-1.5 py-0.5 text-[10px] font-semibold ${
                      route.direction === 'OUTBOUND'
                        ? 'bg-purple-100 text-purple-800'
                        : 'bg-sky-100 text-sky-800'
                    }`}
                  >
                    {route.direction}
                  </span>
                  <span className="text-slate-700">{route.routeName}</span>
                </div>
                <ol className="flex flex-wrap gap-1.5 text-xs">
                  {route.stops.map((s) => {
                    const isMine = assignedStop && s.stopId === assignedStop.id;
                    return (
                      <li
                        key={s.id}
                        className={`rounded px-2 py-1 ${
                          isMine
                            ? 'bg-indigo-600 font-semibold text-white'
                            : 'bg-slate-100 text-slate-700'
                        }`}
                      >
                        #{s.stopOrder} {s.stopName} (+{s.scheduledOffsetMin}m)
                      </li>
                    );
                  })}
                </ol>
              </div>
            ))}
          </div>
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