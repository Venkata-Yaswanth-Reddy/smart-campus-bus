import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { getApiErrorMessage } from '../../api/client';
import { trackingApi } from './trackingApi';

function formatTimeShort(value) {
  if (!value) return '—';
  return String(value).slice(0, 5);
}

export default function StudentTrackingPage() {
  const [data, setData] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  useEffect(() => {
    let active = true;
    const load = () => {
      trackingApi
        .getStudentLiveTracking()
        .then((res) => {
          if (!active) return;
          setData(res);
          setError('');
        })
        .catch((err) => {
          if (active) setError(getApiErrorMessage(err, 'Unable to load live tracking.'));
        })
        .finally(() => {
          if (active) setLoading(false);
        });
    };

    load();
    const timer = setInterval(load, 5000);
    return () => {
      active = false;
      clearInterval(timer);
    };
  }, []);

  if (loading) {
    return <p className="text-sm text-slate-600">Loading live bus status...</p>;
  }

  if (error) {
    return (
      <div className="space-y-3">
        <div className="rounded-lg border border-red-200 bg-red-50 p-4 text-sm text-red-700">
          {error}
        </div>
        <Link to="/student" className="text-xs font-semibold text-indigo-700 underline">
          Back to Student Home
        </Link>
      </div>
    );
  }

  const {
    hasRoute,
    assignedRouteCode,
    assignedRouteName,
    assignedStopName,
    assignedStopOrder,
    activeTrip,
    busPassedStudentStop,
    estimatedArrivalTime,
    estimatedMinutesToStudentStop,
  } = data;

  const osmUrl =
    activeTrip?.lastLat != null && activeTrip?.lastLng != null
      ? `https://www.openstreetmap.org/?mlat=${activeTrip.lastLat}&mlon=${activeTrip.lastLng}#map=16/${activeTrip.lastLat}/${activeTrip.lastLng}`
      : null;

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <div>
          <h1 className="text-xl font-bold text-slate-900">Live Bus Tracking</h1>
          <p className="text-xs text-slate-600">
            {hasRoute
              ? `${assignedRouteCode} (${assignedRouteName})` +
                (assignedStopName ? ` · Your stop: #${assignedStopOrder} ${assignedStopName}` : '')
              : 'No bus route assigned to your account.'}
          </p>
        </div>
        <Link
          to="/student"
          className="rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-xs font-medium hover:bg-slate-100"
        >
          Back to Home
        </Link>
      </div>

      {!hasRoute ? (
        <div className="rounded-xl border bg-white p-5 text-sm text-slate-600">
          Ask your transport admin to assign you to a route and boarding stop.
        </div>
      ) : !activeTrip ? (
        <div className="rounded-xl border bg-white p-5 text-sm text-slate-600">
          No trip scheduled on route <b>{assignedRouteCode}</b> for today.
        </div>
      ) : (
        <>
          {/* Alerts */}
          {activeTrip.signalStatus === 'SIGNAL_LOST' && activeTrip.status === 'IN_TRANSIT' && (
            <div className="rounded-lg border border-red-300 bg-red-50 p-3.5 text-sm text-red-800">
              <b>GPS Signal Lost:</b> No location update received in the last{' '}
              {activeTrip.secondsSinceLastPing ?? 90} seconds. Showing last known stop progress.
            </div>
          )}

          {activeTrip.incidentFlag !== 'NONE' && (
            <div className="rounded-lg border border-amber-300 bg-amber-50 p-3.5 text-sm text-amber-900">
              <b>Service Alert ({activeTrip.incidentFlag}):</b>{' '}
              {activeTrip.incidentNote || 'No additional note provided by driver.'}
            </div>
          )}

          {/* Status & ETA Summary */}
          <section className="grid gap-3 sm:grid-cols-3">
            <div className="rounded-xl border bg-white p-4">
              <div className="text-xs text-slate-500">Trip Status</div>
              <div className="mt-1 text-lg font-bold text-slate-900">{activeTrip.status}</div>
              <div className="text-xs text-slate-600">
                Bus {activeTrip.busNumber} · {activeTrip.driverName}
              </div>
            </div>

            <div className="rounded-xl border bg-white p-4">
              <div className="text-xs text-slate-500">ETA to Your Stop</div>
              {busPassedStudentStop ? (
                <div className="mt-1 text-sm font-bold text-emerald-700">Bus passed your stop</div>
              ) : estimatedArrivalTime ? (
                <>
                  <div className="mt-1 text-lg font-bold text-indigo-700">
                    {formatTimeShort(estimatedArrivalTime)}
                  </div>
                  <div className="text-xs text-slate-600">
                    ~{estimatedMinutesToStudentStop} min away (Delay: {activeTrip.currentDelayMin}{' '}
                    min)
                  </div>
                </>
              ) : (
                <div className="mt-1 text-sm text-slate-600">No assigned stop</div>
              )}
            </div>

            <div className="rounded-xl border bg-white p-4">
              <div className="text-xs text-slate-500">GPS Signal</div>
              <div
                className={`mt-1 text-lg font-bold ${
                  activeTrip.signalStatus === 'SIGNAL_LOST' ? 'text-red-600' : 'text-emerald-700'
                }`}
              >
                {activeTrip.signalStatus}
              </div>
              <div className="text-xs text-slate-600">
                {activeTrip.lastLat != null && activeTrip.lastLng != null ? (
                  <>
                    {activeTrip.lastLat.toFixed(4)}, {activeTrip.lastLng.toFixed(4)} (
                    {activeTrip.secondsSinceLastPing ?? 0}s ago){' '}
                    {osmUrl && (
                      <a
                        href={osmUrl}
                        target="_blank"
                        rel="noreferrer"
                        className="font-semibold text-indigo-700 underline"
                      >
                        Map
                      </a>
                    )}
                  </>
                ) : (
                  'Awaiting first GPS ping'
                )}
              </div>
            </div>
          </section>

          {/* Stop Timeline */}
          <section className="rounded-xl border bg-white p-4 space-y-2.5">
            <div className="flex items-center justify-between">
              <h2 className="font-semibold text-slate-900">
                Stop Timeline ({activeTrip.lastReachedStopOrder} / {activeTrip.totalStops} reached)
              </h2>
              <span className="text-xs text-slate-500">Auto-refreshes every 5s</span>
            </div>

            <ol className="space-y-2 text-sm">
              {activeTrip.stops.map((s) => (
                <li
                  key={s.stopId}
                  className={`rounded-lg border px-3.5 py-2.5 flex flex-wrap items-center justify-between gap-2 ${
                    s.studentStop
                      ? 'border-indigo-300 bg-indigo-50/70'
                      : s.reached
                        ? 'border-emerald-200 bg-emerald-50/50'
                        : 'border-slate-200 bg-slate-50'
                  }`}
                >
                  <div>
                    <div className="font-semibold text-slate-900">
                      #{s.stopOrder} {s.stopName}
                      {s.studentStop && (
                        <span className="ml-2 rounded bg-indigo-600 px-1.5 py-0.5 text-[10px] font-semibold text-white">
                          YOUR STOP
                        </span>
                      )}
                    </div>
                    <div className="text-xs text-slate-600">
                      Scheduled: {formatTimeShort(s.scheduledArrivalTime)}
                      {s.reached && (
                        <>
                          {' '}
                          · Reached at{' '}
                          {new Date(s.reachedAt).toLocaleTimeString('en-IN', {
                            hour: '2-digit',
                            minute: '2-digit',
                            second: '2-digit',
                          })}
                        </>
                      )}
                    </div>
                  </div>
                  <span
                    className={`rounded px-2 py-0.5 text-xs font-semibold ${
                      s.reached
                        ? 'bg-emerald-100 text-emerald-800'
                        : 'bg-slate-200 text-slate-600'
                    }`}
                  >
                    {s.reached ? `REACHED (${s.source})` : 'UPCOMING'}
                  </span>
                </li>
              ))}
            </ol>
          </section>
        </>
      )}
    </div>
  );
}