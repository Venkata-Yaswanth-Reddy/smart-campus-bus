import { useCallback, useEffect, useRef, useState } from 'react';
import { getApiErrorMessage } from '../../api/client';
import { trackingApi } from './trackingApi';

const INCIDENT_OPTIONS = ['NONE', 'TRAFFIC_DELAY', 'BREAKDOWN', 'DIVERTED'];
const GPS_THROTTLE_MS = 10000;

function formatTimeShort(value) {
  if (!value) return '—';
  return String(value).slice(0, 5);
}

export default function DriverTransitPanel({ tripId }) {
  const [tracking, setTracking] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');
  const [busyAction, setBusyAction] = useState(false);

  // Live browser GPS state
  const [gpsActive, setGpsActive] = useState(false);
  const [gpsStatusText, setGpsStatusText] = useState('');
  const lastGpsSentRef = useRef(0);

  // Incident draft state (seeded once per trip so 5s polling does not overwrite edits)
  const [incidentFlag, setIncidentFlag] = useState('NONE');
  const [incidentNote, setIncidentNote] = useState('');
  const initializedTripIdRef = useRef(null);

  const loadTracking = useCallback(async () => {
    const res = await trackingApi.getDriverTripTracking(tripId);
    setTracking(res);
    if (initializedTripIdRef.current !== tripId) {
      setIncidentFlag(res.incidentFlag || 'NONE');
      setIncidentNote(res.incidentNote || '');
      initializedTripIdRef.current = tripId;
    }
  }, [tripId]);

  // Initial fetch + 5s poll
  useEffect(() => {
    let active = true;
    const run = () => {
      trackingApi
        .getDriverTripTracking(tripId)
        .then((res) => {
          if (!active) return;
          setTracking(res);
          if (initializedTripIdRef.current !== tripId) {
            setIncidentFlag(res.incidentFlag || 'NONE');
            setIncidentNote(res.incidentNote || '');
            initializedTripIdRef.current = tripId;
          }
          setError('');
        })
        .catch((err) => {
          if (active) setError(getApiErrorMessage(err, 'Failed to load trip tracking state.'));
        })
        .finally(() => {
          if (active) setLoading(false);
        });
    };

    run();
    const timer = setInterval(run, 5000);
    return () => {
      active = false;
      clearInterval(timer);
    };
  }, [tripId]);

  // Optional live browser GPS watchPosition (throttled to 1 ping every 10s)
  useEffect(() => {
    if (!gpsActive) {
      return undefined;
    }
    if (!navigator.geolocation) {
      return undefined;
    }

    const watchId = navigator.geolocation.watchPosition(
      (pos) => {
        const now = Date.now();
        if (now - lastGpsSentRef.current < GPS_THROTTLE_MS) {
          return;
        }
        lastGpsSentRef.current = now;
        const { latitude, longitude } = pos.coords;
        trackingApi
          .sendGpsPing(tripId, latitude, longitude)
          .then((res) => {
            setGpsStatusText(
              `Sent live fix (${latitude.toFixed(5)}, ${longitude.toFixed(5)})` +
                (res.autoReachedStopNames.length > 0
                  ? ` — Auto-reached: ${res.autoReachedStopNames.join(', ')}`
                  : '')
            );
            loadTracking().catch(() => {});
          })
          .catch((err) => {
            setGpsStatusText(`GPS ping error: ${getApiErrorMessage(err)}`);
          });
      },
      (geoErr) => {
        setGpsStatusText(`Browser GPS error: ${geoErr.message}`);
        setGpsActive(false);
      },
      { enableHighAccuracy: true, maximumAge: 5000, timeout: 15000 }
    );

    return () => {
      navigator.geolocation.clearWatch(watchId);
    };
  }, [gpsActive, tripId, loadTracking]);

  const handleToggleGps = () => {
    if (!gpsActive) {
      if (!navigator.geolocation) {
        setError('Geolocation is not supported in this browser. Use the Simulate GPS buttons below.');
        return;
      }
      setError('');
      setNotice('');
      lastGpsSentRef.current = 0;
      setGpsStatusText('Waiting for browser location fix...');
      setGpsActive(true);
    } else {
      setGpsActive(false);
      setGpsStatusText('Live GPS broadcast paused.');
    }
  };

  const handleSendPing = async (lat, lng, label) => {
    setError('');
    setNotice('');
    setBusyAction(true);
    try {
      const res = await trackingApi.sendGpsPing(tripId, lat, lng);
      const reachedMsg =
        res.autoReachedStopNames.length > 0
          ? ` Auto-reached stop(s): ${res.autoReachedStopNames.join(', ')}.`
          : '';
      setNotice(`GPS ping recorded (${label}: ${lat.toFixed(5)}, ${lng.toFixed(5)}).${reachedMsg}`);
      await loadTracking();
    } catch (err) {
      setError(getApiErrorMessage(err, 'Failed to send GPS ping.'));
    } finally {
      setBusyAction(false);
    }
  };

  const handleManualReach = async (stop) => {
    setError('');
    setNotice('');
    setBusyAction(true);
    try {
      const res = await trackingApi.markStopReached(tripId, stop.stopId);
      setNotice(
        `Stop #${res.stopOrder} (${res.stopName}) marked reached via ${res.source}. Delay: ${res.currentDelayMin} min.`
      );
      await loadTracking();
    } catch (err) {
      setError(getApiErrorMessage(err, 'Failed to mark stop reached.'));
    } finally {
      setBusyAction(false);
    }
  };

  const handleSaveIncident = async (e) => {
    e.preventDefault();
    setError('');
    setNotice('');
    setBusyAction(true);
    try {
      const res = await trackingApi.updateIncident(
        tripId,
        incidentFlag,
        incidentFlag === 'NONE' ? '' : incidentNote.trim()
      );
      setTracking(res);
      setIncidentFlag(res.incidentFlag);
      setIncidentNote(res.incidentNote || '');
      setNotice(
        res.incidentFlag === 'NONE'
          ? 'Incident cleared.'
          : `Incident updated to ${res.incidentFlag}.`
      );
    } catch (err) {
      setError(getApiErrorMessage(err, 'Failed to update incident status.'));
    } finally {
      setBusyAction(false);
    }
  };

  if (loading && !tracking) {
    return (
      <section className="rounded-xl border bg-white p-4 text-sm text-slate-600">
        Loading Transit Mode controls...
      </section>
    );
  }

  if (!tracking) {
    return (
      <section className="rounded-xl border border-red-200 bg-red-50 p-4 text-sm text-red-700">
        {error || 'Unable to load transit tracking.'}
      </section>
    );
  }

  const firstStop = tracking.stops[0] || null;
  const osmUrl =
    tracking.lastLat != null && tracking.lastLng != null
      ? `https://www.openstreetmap.org/?mlat=${tracking.lastLat}&mlon=${tracking.lastLng}#map=16/${tracking.lastLat}/${tracking.lastLng}`
      : null;

  return (
    <div className="space-y-4">
      {notice && (
        <div className="rounded-lg border border-emerald-200 bg-emerald-50 p-3 text-sm text-emerald-800">
          {notice}
        </div>
      )}
      {error && (
        <div className="rounded-lg border border-red-200 bg-red-50 p-3 text-sm text-red-700">
          {error}
        </div>
      )}

      {/* Live Telemetry & Browser GPS Control */}
      <section className="rounded-xl border border-indigo-200 bg-white p-4 space-y-3">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <div>
            <h3 className="font-semibold text-slate-900">Transit Mode — Live GPS Broadcast</h3>
            <p className="text-xs text-slate-600">
              Signal:{' '}
              <span
                className={`rounded px-1.5 py-0.5 font-semibold ${
                  tracking.signalStatus === 'SIGNAL_LOST'
                    ? 'bg-red-100 text-red-700'
                    : 'bg-emerald-100 text-emerald-800'
                }`}
              >
                {tracking.signalStatus}
              </span>{' '}
              · Delay: <b>{tracking.currentDelayMin} min</b> · Stops:{' '}
              <b>
                {tracking.lastReachedStopOrder} / {tracking.totalStops}
              </b>
            </p>
          </div>
          <button
            type="button"
            onClick={handleToggleGps}
            className={`rounded-lg px-3.5 py-2 text-xs font-semibold cursor-pointer ${
              gpsActive
                ? 'border border-red-300 bg-red-50 text-red-700 hover:bg-red-100'
                : 'bg-indigo-600 text-white hover:bg-indigo-700'
            }`}
          >
            {gpsActive ? 'Stop Live GPS' : 'Start Browser GPS'}
          </button>
        </div>

        <div className="flex flex-wrap items-center justify-between gap-2 rounded-lg bg-slate-50 px-3 py-2 text-xs text-slate-700">
          <div>
            {tracking.lastLat != null && tracking.lastLng != null ? (
              <>
                Last fix:{' '}
                <span className="font-mono font-semibold">
                  {tracking.lastLat.toFixed(5)}, {tracking.lastLng.toFixed(5)}
                </span>{' '}
                ({tracking.secondsSinceLastPing ?? 0}s ago)
              </>
            ) : (
              'No GPS ping recorded yet. Signal watchdog activates after the first ping.'
            )}
          </div>
          {osmUrl && (
            <a
              href={osmUrl}
              target="_blank"
              rel="noreferrer"
              className="font-semibold text-indigo-700 underline"
            >
              Open Map
            </a>
          )}
        </div>

        {gpsStatusText && <p className="text-xs text-slate-600">{gpsStatusText}</p>}

        {firstStop && (
          <div className="flex flex-wrap items-center gap-2">
            <button
              type="button"
              disabled={busyAction}
              onClick={() =>
                handleSendPing(
                  firstStop.latitude + 0.01,
                  firstStop.longitude + 0.01,
                  'Off-stop test'
                )
              }
              className="rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-xs font-medium hover:bg-slate-100 disabled:opacity-50 cursor-pointer"
            >
              Simulate Off-Stop Ping (Recover Signal)
            </button>
            <span className="text-[11px] text-slate-500">
              Sends a fix ~1.5 km from Stop #1 to test signal recovery without triggering geofence.
            </span>
          </div>
        )}
      </section>

      {/* Route Stops: Simulated GPS Geofence + 1-Tap Manual Reach */}
      <section className="rounded-xl border bg-white p-4 space-y-3">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <h3 className="font-semibold text-slate-900">Route Stops &amp; Arrival Controls</h3>
          <span className="text-xs text-slate-500">Auto-refreshes every 5s</span>
        </div>

        <ol className="space-y-2 text-sm">
          {tracking.stops.map((s) => (
            <li
              key={s.stopId}
              className={`rounded-lg border p-3 flex flex-wrap items-center justify-between gap-3 ${
                s.reached ? 'border-emerald-200 bg-emerald-50/70' : 'border-slate-200 bg-slate-50'
              }`}
            >
              <div className="space-y-0.5">
                <div className="font-semibold text-slate-900">
                  #{s.stopOrder} {s.stopName}{' '}
                  <span className="text-xs font-normal text-slate-600">
                    (Sched {formatTimeShort(s.scheduledArrivalTime)} · Geofence {s.geofenceRadiusM}m)
                  </span>
                </div>
                <div className="text-[11px] font-mono text-slate-500">
                  {s.latitude.toFixed(5)}, {s.longitude.toFixed(5)}
                  {s.reached && (
                    <span className="ml-2 font-sans font-semibold text-emerald-800">
                      REACHED ({s.source}) at{' '}
                      {new Date(s.reachedAt).toLocaleTimeString('en-IN', {
                        hour: '2-digit',
                        minute: '2-digit',
                        second: '2-digit',
                      })}
                    </span>
                  )}
                </div>
              </div>

              {!s.reached ? (
                <div className="flex flex-wrap gap-2">
                  <button
                    type="button"
                    disabled={busyAction}
                    onClick={() => handleSendPing(s.latitude, s.longitude, `Stop #${s.stopOrder}`)}
                    className="rounded-lg border border-indigo-300 bg-white px-2.5 py-1.5 text-xs font-semibold text-indigo-700 hover:bg-indigo-50 disabled:opacity-50 cursor-pointer"
                  >
                    Simulate GPS Here
                  </button>
                  <button
                    type="button"
                    disabled={busyAction}
                    onClick={() => handleManualReach(s)}
                    className="rounded-lg bg-emerald-600 px-3 py-1.5 text-xs font-semibold text-white hover:bg-emerald-700 disabled:opacity-50 cursor-pointer"
                  >
                    1-Tap Mark Reached
                  </button>
                </div>
              ) : (
                <span className="rounded bg-emerald-100 px-2 py-0.5 text-xs font-semibold text-emerald-800">
                  {s.source}
                </span>
              )}
            </li>
          ))}
        </ol>
      </section>

      {/* Incident Reporting */}
      <section className="rounded-xl border bg-white p-4 space-y-3">
        <div className="flex flex-wrap items-center justify-between gap-2">
          <h3 className="font-semibold text-slate-900">Incident Reporting</h3>
          <span
            className={`rounded px-2 py-0.5 text-xs font-semibold ${
              tracking.incidentFlag === 'NONE'
                ? 'bg-slate-100 text-slate-700'
                : 'bg-red-100 text-red-700'
            }`}
          >
            Current: {tracking.incidentFlag}
          </span>
        </div>

        <form onSubmit={handleSaveIncident} className="space-y-2.5">
          <div className="grid gap-2 sm:grid-cols-3">
            <select
              value={incidentFlag}
              onChange={(e) => setIncidentFlag(e.target.value)}
              className="rounded-lg border bg-white px-3 py-2 text-sm"
            >
              {INCIDENT_OPTIONS.map((flag) => (
                <option key={flag} value={flag}>
                  {flag}
                </option>
              ))}
            </select>
            <input
              maxLength={255}
              disabled={incidentFlag === 'NONE'}
              placeholder="Optional note (e.g. Heavy traffic near flyover)"
              value={incidentFlag === 'NONE' ? '' : incidentNote}
              onChange={(e) => setIncidentNote(e.target.value)}
              className="sm:col-span-2 rounded-lg border px-3 py-2 text-sm disabled:bg-slate-100"
            />
          </div>
          <button
            type="submit"
            disabled={busyAction}
            className="rounded-lg bg-slate-900 px-4 py-2 text-xs font-semibold text-white hover:bg-slate-800 disabled:opacity-50 cursor-pointer"
          >
            Save Incident Status
          </button>
        </form>
      </section>
    </div>
  );
}