import { useEffect, useState } from 'react';
import { getApiErrorMessage } from '../../api/client';
import { trackingApi } from './trackingApi';

function formatTimeShort(value) {
  if (!value) return '--';
  return String(value).slice(0, 5);
}

function directionBadge(direction) {
  return direction === 'OUTBOUND'
    ? 'bg-purple-100 text-purple-800'
    : 'bg-sky-100 text-sky-800';
}

export default function AdminLiveMonitorPage() {
  const [trips, setTrips] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  useEffect(() => {
    let active = true;
    const load = () => {
      trackingApi
        .getAdminLiveTrips()
        .then((res) => {
          if (!active) return;
          setTrips(res);
          setError('');
        })
        .catch((err) => {
          if (active) setError(getApiErrorMessage(err, 'Failed to load fleet monitor.'));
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
    return <p className="text-sm text-slate-600">Loading today&apos;s fleet telemetry...</p>;
  }

  const inTransitCount = trips.filter((t) => t.status === 'IN_TRANSIT').length;
  const signalLostCount = trips.filter(
    (t) => t.status === 'IN_TRANSIT' && t.signalStatus === 'SIGNAL_LOST'
  ).length;
  const incidentCount = trips.filter((t) => t.incidentFlag !== 'NONE').length;

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <h1 className="text-xl font-bold text-slate-900">Live Fleet Monitor (Today)</h1>
        <span className="text-xs text-slate-500">Auto-refreshes every 5s</span>
      </div>

      {error && (
        <div className="rounded-lg border border-red-200 bg-red-50 p-3 text-sm text-red-700">
          {error}
        </div>
      )}

      {/* Fleet Summary */}
      <div className="grid grid-cols-2 gap-3 sm:grid-cols-4">
        <div className="rounded-xl border bg-white p-3.5">
          <div className="text-xs text-slate-500">Trips Today</div>
          <div className="text-xl font-bold text-slate-900">{trips.length}</div>
        </div>
        <div className="rounded-xl border bg-white p-3.5">
          <div className="text-xs text-slate-500">In Transit</div>
          <div className="text-xl font-bold text-indigo-700">{inTransitCount}</div>
        </div>
        <div className="rounded-xl border bg-white p-3.5">
          <div className="text-xs text-slate-500">Signal Lost</div>
          <div
            className={`text-xl font-bold ${
              signalLostCount > 0 ? 'text-red-600' : 'text-emerald-700'
            }`}
          >
            {signalLostCount}
          </div>
        </div>
        <div className="rounded-xl border bg-white p-3.5">
          <div className="text-xs text-slate-500">Active Incidents</div>
          <div
            className={`text-xl font-bold ${
              incidentCount > 0 ? 'text-amber-600' : 'text-slate-900'
            }`}
          >
            {incidentCount}
          </div>
        </div>
      </div>

      {trips.length === 0 ? (
        <div className="rounded-xl border bg-white p-5 text-sm text-slate-600">
          No trips scheduled for today.
        </div>
      ) : (
        <div className="overflow-x-auto rounded-xl border bg-white">
          <table className="w-full text-left text-xs">
            <thead className="border-b bg-slate-50 uppercase text-slate-600">
              <tr>
                <th className="px-3 py-2.5">Trip / Route</th>
                <th className="px-3 py-2.5">Bus / Driver</th>
                <th className="px-3 py-2.5">Boarded</th>
                <th className="px-3 py-2.5">Status</th>
                <th className="px-3 py-2.5">Stops</th>
                <th className="px-3 py-2.5">Delay</th>
                <th className="px-3 py-2.5">GPS Signal</th>
                <th className="px-3 py-2.5">Incident</th>
              </tr>
            </thead>
            <tbody className="divide-y">
              {trips.map((t) => {
                const osmUrl =
                  t.lastLat != null && t.lastLng != null
                    ? `https://www.openstreetmap.org/?mlat=${t.lastLat}&mlon=${t.lastLng}#map=16/${t.lastLat}/${t.lastLng}`
                    : null;
                return (
                  <tr key={t.tripId} className="align-top">
                    <td className="px-3 py-2.5">
                      <div className="flex flex-wrap items-center gap-1 font-semibold text-slate-900">
                        <span>
                          #{t.tripId} · {t.routeCode}
                        </span>
                        <span
                          className={`rounded px-1.5 py-0.5 text-[10px] font-semibold ${directionBadge(
                            t.direction
                          )}`}
                        >
                          {t.direction}
                        </span>
                        {t.replacement && (
                          <span className="rounded bg-amber-100 px-1.5 py-0.5 text-[10px] font-bold text-amber-900">
                            REPLACEMENT
                          </span>
                        )}
                      </div>
                      <div className="text-slate-500">Start {formatTimeShort(t.scheduledStartTime)}</div>
                    </td>
                    <td className="px-3 py-2.5">
                      <div className="font-medium">{t.busNumber}</div>
                      <div className="text-slate-500">{t.driverName}</div>
                    </td>
                    <td className="px-3 py-2.5 font-semibold">
                      {t.boardedCount} / {t.busCapacity}
                    </td>
                    <td className="px-3 py-2.5 font-semibold">{t.status}</td>
                    <td className="px-3 py-2.5">
                      {t.stopsReachedCount} / {t.totalStops}
                    </td>
                    <td className="px-3 py-2.5">{t.currentDelayMin} min</td>
                    <td className="px-3 py-2.5">
                      <span
                        className={`rounded px-1.5 py-0.5 font-semibold ${
                          t.signalStatus === 'SIGNAL_LOST'
                            ? 'bg-red-100 text-red-700'
                            : 'bg-emerald-100 text-emerald-800'
                        }`}
                      >
                        {t.signalStatus}
                      </span>
                      <div className="mt-1 text-slate-500">
                        {t.lastPingAt ? (
                          <>
                            {t.secondsSinceLastPing ?? 0}s ago{' '}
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
                          'No ping yet'
                        )}
                      </div>
                    </td>
                    <td className="px-3 py-2.5">
                      {t.incidentFlag === 'NONE' ? (
                        <span className="text-slate-400">NONE</span>
                      ) : (
                        <div>
                          <span className="rounded bg-amber-100 px-1.5 py-0.5 font-semibold text-amber-800">
                            {t.incidentFlag}
                          </span>
                          {t.incidentNote && (
                            <div className="mt-1 text-slate-600">{t.incidentNote}</div>
                          )}
                        </div>
                      )}
                    </td>
                  </tr>
                );
              })}
            </tbody>
          </table>
        </div>
      )}
    </div>
  );
}