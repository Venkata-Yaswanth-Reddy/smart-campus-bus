import { QRCodeSVG } from 'qrcode.react';
import { useEffect, useState } from 'react';
import { getApiErrorMessage } from '../../api/client';
import { boardingApi } from './boardingApi';

export default function DriverBoardingPage() {
  const [trips, setTrips] = useState([]);
  const [selectedTripId, setSelectedTripId] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');

  // Rotating QR state
  const [qrData, setQrData] = useState(null);
  const [qrSecondsLeft, setQrSecondsLeft] = useState(0);
  const [copied, setCopied] = useState(false);

  // Live boarding feed state
  const [feed, setFeed] = useState(null);

  // 2-step manual fallback state
  const [regNoInput, setRegNoInput] = useState('');
  const [lookupResult, setLookupResult] = useState(null);
  const [overrideReason, setOverrideReason] = useState('Phone battery dead');
  const [submitting, setSubmitting] = useState(false);

  const selectedTrip = trips.find((t) => t.id === selectedTripId) || null;
  const selectedTripStatus = selectedTrip?.status || null;

  // Initial load of today's trips
  useEffect(() => {
    let active = true;
    boardingApi
      .getDriverTodayTrips()
      .then((list) => {
        if (!active) return;
        setTrips(list);
        if (list.length > 0) {
          const activeOne =
            list.find((t) => t.status === 'BOARDING' || t.status === 'IN_TRANSIT') || list[0];
          setSelectedTripId(activeOne.id);
        }
      })
      .catch((err) => {
        if (active) setError(getApiErrorMessage(err, 'Failed to load today trips.'));
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
    };
  }, []);

  // Poll rotating QR token only while trip is in BOARDING status
  useEffect(() => {
    if (!selectedTripId || selectedTripStatus !== 'BOARDING') {
      return undefined;
    }

    let active = true;
    let inFlight = false;
    let expiresAtMs = 0;

    const fetchQr = () => {
      if (inFlight) return;
      inFlight = true;
      boardingApi
        .getQrToken(selectedTripId)
        .then((res) => {
          if (!active) return;
          expiresAtMs = Date.now() + res.expiresInSeconds * 1000;
          setQrData(res);
          setQrSecondsLeft(res.expiresInSeconds);
        })
        .catch((err) => {
          if (active) setError(getApiErrorMessage(err, 'Failed to fetch rotating QR token.'));
        })
        .finally(() => {
          inFlight = false;
        });
    };

    fetchQr();
    const timer = setInterval(() => {
      if (!active || expiresAtMs === 0) return;
      const left = Math.max(0, Math.ceil((expiresAtMs - Date.now()) / 1000));
      setQrSecondsLeft(left);
      if (left <= 0) {
        fetchQr();
      }
    }, 1000);

    return () => {
      active = false;
      clearInterval(timer);
    };
  }, [selectedTripId, selectedTripStatus]);

  // Poll boarding feed (every 4s in BOARDING mode, 15s otherwise)
  useEffect(() => {
    if (!selectedTripId) {
      return undefined;
    }

    let active = true;
    const loadFeed = () => {
      boardingApi
        .getBoardingFeed(selectedTripId)
        .then((res) => {
          if (active) setFeed(res);
        })
        .catch(() => {
          // Ignore transient poll errors
        });
    };

    loadFeed();
    const intervalMs = selectedTripStatus === 'BOARDING' ? 4000 : 15000;
    const timer = setInterval(loadFeed, intervalMs);

    return () => {
      active = false;
      clearInterval(timer);
    };
  }, [selectedTripId, selectedTripStatus]);

  const refreshTrips = async () => {
    const list = await boardingApi.getDriverTodayTrips();
    setTrips(list);
  };

  const handleSelectTrip = (tripId) => {
    setSelectedTripId(tripId);
    setLookupResult(null);
    setRegNoInput('');
    setError('');
    setNotice('');
  };

  const handleStateChange = async (targetStatus) => {
    if (!selectedTrip) return;
    setError('');
    setNotice('');
    setSubmitting(true);
    try {
      const updated = await boardingApi.updateTripState(selectedTrip.id, targetStatus);
      setTrips((prev) => prev.map((t) => (t.id === updated.id ? updated : t)));
      setLookupResult(null);
      setNotice(`Trip #${updated.id} moved to ${updated.status}.`);
      const freshFeed = await boardingApi.getBoardingFeed(updated.id);
      setFeed(freshFeed);
    } catch (err) {
      setError(getApiErrorMessage(err, 'Failed to update trip state.'));
    } finally {
      setSubmitting(false);
    }
  };

  const handleCopyQr = async () => {
    if (!activeQr?.payload) return;
    try {
      await navigator.clipboard.writeText(activeQr.payload);
      setCopied(true);
      setTimeout(() => setCopied(false), 1500);
    } catch {
      setError('Clipboard copy failed—select and copy the payload manually.');
    }
  };

  const handleLookup = async (e) => {
    e.preventDefault();
    if (!selectedTrip || !regNoInput.trim()) return;
    setError('');
    setNotice('');
    setLookupResult(null);
    setSubmitting(true);
    try {
      const res = await boardingApi.lookupStudent(selectedTrip.id, regNoInput.trim());
      setLookupResult(res);
    } catch (err) {
      setError(getApiErrorMessage(err, 'Student lookup failed.'));
    } finally {
      setSubmitting(false);
    }
  };

  const handleManualBoard = async (e) => {
    e.preventDefault();
    if (!selectedTrip || !lookupResult?.eligible) return;
    setError('');
    setNotice('');
    setSubmitting(true);
    try {
      const res = await boardingApi.manualBoard(
        selectedTrip.id,
        lookupResult.studentId,
        overrideReason.trim()
      );
      setNotice(res.message);
      setLookupResult(null);
      setRegNoInput('');
      const [freshFeed] = await Promise.all([
        boardingApi.getBoardingFeed(selectedTrip.id),
        refreshTrips(),
      ]);
      setFeed(freshFeed);
    } catch (err) {
      setError(getApiErrorMessage(err, 'Manual boarding failed.'));
    } finally {
      setSubmitting(false);
    }
  };

  const activeQr =
    selectedTripStatus === 'BOARDING' && qrData?.tripId === selectedTripId ? qrData : null;
  const activeFeed = feed?.tripId === selectedTripId ? feed : null;

  if (loading) {
    return <p className="text-sm text-slate-600">Loading today&apos;s driver trips...</p>;
  }

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <h1 className="text-xl font-bold text-slate-900">Driver Boarding Console</h1>
        <button
          type="button"
          onClick={() => refreshTrips().catch((e) => setError(getApiErrorMessage(e)))}
          className="rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-xs font-medium hover:bg-slate-100 cursor-pointer"
        >
          Refresh Trips
        </button>
      </div>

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

      {trips.length === 0 ? (
        <div className="rounded-xl border bg-white p-5 text-sm text-slate-600">
          No trips assigned to you for today. Schedule a trip for today&apos;s date in the Admin console first.
        </div>
      ) : (
        <>
          {/* Today's Trip Selector */}
          <div className="flex flex-wrap gap-2">
            {trips.map((t) => (
              <button
                key={t.id}
                type="button"
                onClick={() => handleSelectTrip(t.id)}
                className={`rounded-xl border px-3.5 py-2 text-left text-sm cursor-pointer ${
                  t.id === selectedTripId
                    ? 'border-indigo-600 bg-indigo-50 text-indigo-950'
                    : 'border-slate-200 bg-white text-slate-700 hover:bg-slate-50'
                }`}
              >
                <div className="font-semibold">
                  Trip #{t.id} · {t.routeCode}
                </div>
                <div className="text-xs text-slate-600">
                  {t.scheduledStartTime} · {t.busNumber} · <b>{t.status}</b>
                </div>
              </button>
            ))}
          </div>

          {selectedTrip && (
            <div className="space-y-4">
              {/* Trip State Machine Controls */}
              <section className="rounded-xl border bg-white p-4 space-y-3">
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <div>
                    <h2 className="font-semibold text-slate-900">
                      Trip #{selectedTrip.id} — {selectedTrip.routeCode} ({selectedTrip.routeName})
                    </h2>
                    <p className="text-xs text-slate-600">
                      Bus: <b>{selectedTrip.busNumber}</b> (Cap {selectedTrip.busCapacity}) · Start:{' '}
                      <b>{selectedTrip.scheduledStartTime}</b> · Status: <b>{selectedTrip.status}</b>
                    </p>
                  </div>
                  <div className="rounded-lg bg-slate-100 px-3 py-1.5 text-sm font-semibold">
                    Boarded: {activeFeed?.boardedCount ?? selectedTrip.boardedCount} / {selectedTrip.busCapacity}
                  </div>
                </div>

                <div className="flex flex-wrap gap-2">
                  {selectedTrip.status === 'SCHEDULED' && (
                    <>
                      <button
                        type="button"
                        disabled={submitting}
                        onClick={() => handleStateChange('BOARDING')}
                        className="rounded-lg bg-indigo-600 px-4 py-2 text-sm font-semibold text-white hover:bg-indigo-700 disabled:opacity-50 cursor-pointer"
                      >
                        Start Boarding
                      </button>
                      <button
                        type="button"
                        disabled={submitting}
                        onClick={() => handleStateChange('CANCELLED')}
                        className="rounded-lg border border-red-300 bg-white px-4 py-2 text-sm font-semibold text-red-700 hover:bg-red-50 disabled:opacity-50 cursor-pointer"
                      >
                        Cancel Trip
                      </button>
                    </>
                  )}

                  {selectedTrip.status === 'BOARDING' && (
                    <>
                      <button
                        type="button"
                        disabled={submitting}
                        onClick={() => handleStateChange('IN_TRANSIT')}
                        className="rounded-lg bg-emerald-600 px-4 py-2 text-sm font-semibold text-white hover:bg-emerald-700 disabled:opacity-50 cursor-pointer"
                      >
                        Close Boarding &amp; Start Transit
                      </button>
                      <button
                        type="button"
                        disabled={submitting}
                        onClick={() => handleStateChange('CANCELLED')}
                        className="rounded-lg border border-red-300 bg-white px-4 py-2 text-sm font-semibold text-red-700 hover:bg-red-50 disabled:opacity-50 cursor-pointer"
                      >
                        Cancel Trip
                      </button>
                    </>
                  )}

                  {selectedTrip.status === 'IN_TRANSIT' && (
                    <button
                      type="button"
                      disabled={submitting}
                      onClick={() => handleStateChange('COMPLETED')}
                      className="rounded-lg bg-slate-900 px-4 py-2 text-sm font-semibold text-white hover:bg-slate-800 disabled:opacity-50 cursor-pointer"
                    >
                      Complete Trip
                    </button>
                  )}
                </div>
              </section>

              {/* BOARDING MODE ONLY: Rotating QR + 2-Step Manual Verification */}
              {selectedTrip.status === 'BOARDING' && (
                <div className="grid gap-4 md:grid-cols-2">
                  {/* Rotating QR Card */}
                  <section className="rounded-xl border bg-white p-4 space-y-3">
                    <div className="flex items-center justify-between">
                      <h3 className="font-semibold text-slate-900">Rotating Boarding QR (30s)</h3>
                      <span className="rounded bg-indigo-100 px-2 py-0.5 text-xs font-mono font-semibold text-indigo-800">
                        Rotates in {qrSecondsLeft}s
                      </span>
                    </div>
                    {activeQr ? (
                      <div className="space-y-3">
                        <div className="flex justify-center rounded-lg border border-slate-200 bg-white p-4">
                          <QRCodeSVG value={activeQr.payload} size={200} level="M" />
                        </div>
                        <div className="rounded-lg border border-slate-200 bg-slate-50 p-2 font-mono text-[11px] break-all select-all">
                          {activeQr.payload}
                        </div>
                        <div className="flex items-center justify-between text-xs text-slate-500">
                          <span>Window: {activeQr.window}</span>
                          <button
                            type="button"
                            onClick={handleCopyQr}
                            className="rounded bg-slate-900 px-3 py-1.5 text-xs font-medium text-white hover:bg-slate-800 cursor-pointer"
                          >
                            {copied ? 'Copied!' : 'Copy QR Payload'}
                          </button>
                        </div>
                      </div>
                    ) : (
                      <p className="text-xs text-slate-500">Generating rotating HMAC payload...</p>
                    )}
                  </section>

                  {/* 2-Step Manual ID Verification Card */}
                  <section className="rounded-xl border bg-white p-4 space-y-3">
                    <h3 className="font-semibold text-slate-900">Manual Fallback (2-Step ID Check)</h3>
                    <form onSubmit={handleLookup} className="flex gap-2">
                      <input
                        required
                        placeholder="Student Reg No (e.g. 25BCE0002)"
                        value={regNoInput}
                        onChange={(e) => setRegNoInput(e.target.value)}
                        className="flex-1 rounded border px-2.5 py-1.5 text-sm font-mono"
                      />
                      <button
                        type="submit"
                        disabled={submitting}
                        className="rounded bg-slate-900 px-3 py-1.5 text-sm font-medium text-white disabled:opacity-50 cursor-pointer"
                      >
                        Lookup
                      </button>
                    </form>

                    {lookupResult && (
                      <div
                        className={`rounded-lg border p-3 text-sm space-y-2 ${
                          lookupResult.eligible
                            ? 'border-emerald-200 bg-emerald-50'
                            : 'border-red-200 bg-red-50'
                        }`}
                      >
                        <div>
                          <span className="font-semibold">{lookupResult.fullName}</span> (
                          <span className="font-mono">{lookupResult.loginId}</span>)
                        </div>
                        <div className="text-xs text-slate-700">
                          Route: <b>{lookupResult.assignedRouteCode || 'None'}</b>
                          {lookupResult.assignedStopName
                            ? ` · Stop #${lookupResult.assignedStopOrder} ${lookupResult.assignedStopName}`
                            : ''}
                        </div>
                        <div
                          className={`text-xs font-medium ${
                            lookupResult.eligible ? 'text-emerald-800' : 'text-red-700'
                          }`}
                        >
                          {lookupResult.reason}
                        </div>

                        {lookupResult.eligible && (
                          <form onSubmit={handleManualBoard} className="space-y-2 pt-1">
                            <input
                              required
                              maxLength={120}
                              placeholder="Override reason (e.g. Phone battery dead)"
                              value={overrideReason}
                              onChange={(e) => setOverrideReason(e.target.value)}
                              className="w-full rounded border bg-white px-2.5 py-1.5 text-xs"
                            />
                            <button
                              type="submit"
                              disabled={submitting}
                              className="w-full rounded bg-emerald-600 px-3 py-2 text-xs font-semibold text-white hover:bg-emerald-700 disabled:opacity-50 cursor-pointer"
                            >
                              Confirm Physical ID &amp; Board Student
                            </button>
                          </form>
                        )}
                      </div>
                    )}
                  </section>
                </div>
              )}

              {/* IN_TRANSIT MODE PLACEHOLDER (Keeps Boarding & Transit Strictly Separate) */}
              {selectedTrip.status === 'IN_TRANSIT' && (
                <section className="rounded-xl border border-amber-200 bg-amber-50 p-4 text-sm text-amber-900">
                  <b>Transit Mode Active:</b> Boarding QR &amp; manual lookup are locked while in transit.
                  GPS pings, 1-Tap stop reach, and incident reporting will attach here in Module 3 (Tracking).
                </section>
              )}

              {/* Live Boarding Feed */}
              <section className="rounded-xl border bg-white p-4 space-y-2">
                <div className="flex items-center justify-between">
                  <h3 className="font-semibold text-slate-900">Live Boarding Feed</h3>
                  <span className="text-xs text-slate-500">
                    {selectedTrip.status === 'BOARDING' ? 'Auto-refreshes every 4s' : 'Read-only'}
                  </span>
                </div>
                {!activeFeed || activeFeed.recentBoardings.length === 0 ? (
                  <p className="text-xs text-slate-500">No students boarded yet.</p>
                ) : (
                  <ul className="space-y-1.5 text-xs">
                    {activeFeed.recentBoardings.map((b) => (
                      <li
                        key={b.id}
                        className="flex flex-wrap items-center justify-between gap-2 rounded bg-slate-50 px-3 py-2"
                      >
                        <div>
                          <span className="font-mono font-semibold">{b.studentLoginId}</span> —{' '}
                          {b.studentName}
                          {b.overrideReason && (
                            <span className="text-amber-700"> · Override: {b.overrideReason}</span>
                          )}
                        </div>
                        <span
                          className={`rounded px-1.5 py-0.5 font-semibold ${
                            b.method === 'QR_SCAN'
                              ? 'bg-emerald-100 text-emerald-800'
                              : 'bg-amber-100 text-amber-800'
                          }`}
                        >
                          {b.method}
                        </span>
                      </li>
                    ))}
                  </ul>
                )}
              </section>
            </div>
          )}
        </>
      )}
    </div>
  );
}