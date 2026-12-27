import { QRCodeSVG } from 'qrcode.react';
import { useEffect, useState } from 'react';
import { getApiErrorMessage } from '../../api/client';
import DriverTransitPanel from '../tracking/DriverTransitPanel';
import { boardingApi } from './boardingApi';

function directionBadge(direction) {
  return direction === 'OUTBOUND'
    ? 'bg-purple-100 text-purple-800'
    : 'bg-sky-100 text-sky-800';
}

export default function DriverBoardingPage() {
  const [trips, setTrips] = useState([]);
  const [selectedTripId, setSelectedTripId] = useState(null);
  const [inTransitTab, setInTransitTab] = useState('transit'); // 'transit' | 'boarding'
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
  const selectedTripBoardingOpen = Boolean(selectedTrip?.boardingOpen);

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
            list.find((t) => t.status === 'IN_TRANSIT' || t.status === 'BOARDING') || list[0];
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

  // Poll rotating QR token whenever boarding is open (BOARDING for both; IN_TRANSIT for INBOUND)
  useEffect(() => {
    if (!selectedTripId || !selectedTripBoardingOpen) {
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
  }, [selectedTripId, selectedTripBoardingOpen]);

  // Poll boarding feed (every 4s while boarding is open, 15s otherwise)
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
    const intervalMs = selectedTripBoardingOpen ? 4000 : 15000;
    const timer = setInterval(loadFeed, intervalMs);

    return () => {
      active = false;
      clearInterval(timer);
    };
  }, [selectedTripId, selectedTripBoardingOpen]);

  const refreshTrips = async () => {
    const list = await boardingApi.getDriverTodayTrips();
    setTrips(list);
  };

  const handleSelectTrip = (tripId) => {
    setSelectedTripId(tripId);
    setInTransitTab('transit');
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
      if (targetStatus === 'IN_TRANSIT') {
        setInTransitTab('transit');
      }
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
      setError('Clipboard copy failed — select and copy the payload manually.');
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
    selectedTripBoardingOpen && qrData?.tripId === selectedTripId ? qrData : null;
  const activeFeed = feed?.tripId === selectedTripId ? feed : null;

  const isInboundInTransit =
    selectedTrip?.status === 'IN_TRANSIT' && selectedTrip?.boardingOpen;
  const showBoardingPanel =
    selectedTrip?.status === 'BOARDING' ||
    (isInboundInTransit && inTransitTab === 'boarding');
  const showTransitPanel =
    selectedTrip?.status === 'IN_TRANSIT' &&
    (!isInboundInTransit || inTransitTab === 'transit');

  if (loading) {
    return <p className="text-sm text-slate-600">Loading today&apos;s driver trips...</p>;
  }

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <h1 className="text-xl font-bold text-slate-900">Driver Console</h1>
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
                <div className="flex flex-wrap items-center gap-1.5 font-semibold">
                  <span>
                    Trip #{t.id} · {t.routeCode}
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
                <div className="text-xs text-slate-600">
                  {String(t.scheduledStartTime || '').slice(0, 5)} · {t.busNumber} ·{' '}
                  <b>{t.status}</b>
                </div>
              </button>
            ))}
          </div>

          {selectedTrip && (
            <div className="space-y-4">
              {/* Trip State Machine Controls (Admin-only Cancel) */}
              <section className="rounded-xl border bg-white p-4 space-y-3">
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <div className="space-y-0.5">
                    <div className="flex flex-wrap items-center gap-1.5">
                      <h2 className="font-semibold text-slate-900">
                        Trip #{selectedTrip.id} — {selectedTrip.routeCode} ({selectedTrip.routeName})
                      </h2>
                      <span
                        className={`rounded px-1.5 py-0.5 text-[10px] font-semibold ${directionBadge(
                          selectedTrip.direction
                        )}`}
                      >
                        {selectedTrip.direction}
                      </span>
                      {selectedTrip.replacement && (
                        <span className="rounded bg-amber-100 px-1.5 py-0.5 text-[10px] font-bold text-amber-900">
                          REPLACEMENT
                          {selectedTrip.replacedTripId ? ` FOR #${selectedTrip.replacedTripId}` : ''}
                        </span>
                      )}
                    </div>
                    <p className="text-xs text-slate-600">
                      Bus: <b>{selectedTrip.busNumber}</b> (Cap {selectedTrip.busCapacity}) · Start:{' '}
                      <b>{String(selectedTrip.scheduledStartTime || '').slice(0, 5)}</b> · Status:{' '}
                      <b>{selectedTrip.status}</b>
                    </p>
                  </div>
                  <div className="rounded-lg bg-slate-100 px-3 py-1.5 text-sm font-semibold">
                    Boarded: {activeFeed?.boardedCount ?? selectedTrip.boardedCount} /{' '}
                    {selectedTrip.busCapacity}
                  </div>
                </div>

                {selectedTrip.status === 'CANCELLED' && (
                  <div className="rounded-lg border border-red-200 bg-red-50 p-3 text-xs text-red-800">
                    This trip was cancelled by transport admin. Student boarding passes have been refunded.
                  </div>
                )}

                <div className="flex flex-wrap items-center gap-2">
                  {selectedTrip.status === 'SCHEDULED' && (
                    <button
                      type="button"
                      disabled={submitting}
                      onClick={() => handleStateChange('BOARDING')}
                      className="rounded-lg bg-indigo-600 px-4 py-2 text-sm font-semibold text-white hover:bg-indigo-700 disabled:opacity-50 cursor-pointer"
                    >
                      Start Boarding
                    </button>
                  )}

                  {selectedTrip.status === 'BOARDING' && (
                    <button
                      type="button"
                      disabled={submitting}
                      onClick={() => handleStateChange('IN_TRANSIT')}
                      className="rounded-lg bg-emerald-600 px-4 py-2 text-sm font-semibold text-white hover:bg-emerald-700 disabled:opacity-50 cursor-pointer"
                    >
                      {selectedTrip.direction === 'INBOUND'
                        ? 'Start Transit (Keep Boarding Open)'
                        : 'Close Boarding & Start Transit'}
                    </button>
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

                  {selectedTrip.status !== 'COMPLETED' && selectedTrip.status !== 'CANCELLED' && (
                    <span className="text-[11px] text-slate-500">
                      Need to cancel or request a replacement bus? Flag BREAKDOWN in Incidents or contact Admin.
                    </span>
                  )}
                </div>
              </section>

              {/* Two-tab switcher during INBOUND IN_TRANSIT (keeps GPS mounted while boarding mid-route) */}
              {isInboundInTransit && (
                <div className="flex flex-wrap items-center gap-2 rounded-xl border border-indigo-200 bg-indigo-50/70 p-2">
                  <button
                    type="button"
                    onClick={() => setInTransitTab('transit')}
                    className={`rounded-lg px-3.5 py-2 text-xs font-semibold cursor-pointer ${
                      inTransitTab === 'transit'
                        ? 'bg-indigo-600 text-white'
                        : 'bg-white text-slate-700 hover:bg-slate-100'
                    }`}
                  >
                    Live Stops, GPS &amp; Incidents
                  </button>
                  <button
                    type="button"
                    onClick={() => setInTransitTab('boarding')}
                    className={`rounded-lg px-3.5 py-2 text-xs font-semibold cursor-pointer ${
                      inTransitTab === 'boarding'
                        ? 'bg-indigo-600 text-white'
                        : 'bg-white text-slate-700 hover:bg-slate-100'
                    }`}
                  >
                    Mid-Route Boarding (QR &amp; Manual)
                  </button>
                  <span className="text-[11px] text-indigo-900">
                    GPS stays active while switching tabs.
                  </span>
                </div>
              )}

              {/* BOARDING PANEL (BOARDING for both; IN_TRANSIT for INBOUND) */}
              {selectedTrip.boardingOpen && (
                <div className={showBoardingPanel ? 'grid gap-4 md:grid-cols-2' : 'hidden'}>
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
                          Assigned Stop: <b>{lookupResult.assignedStopName || 'None'}</b>
                          {lookupResult.matchedRouteStopOrder
                            ? ` · Route Stop #${lookupResult.matchedRouteStopOrder}`
                            : ''}
                          {' · '}
                          Direction: <b>{lookupResult.tripDirection}</b>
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

              {/* IN_TRANSIT PANEL (mounted for entire IN_TRANSIT so GPS stays active across tabs) */}
              {selectedTrip.status === 'IN_TRANSIT' && (
                <div className={showTransitPanel ? '' : 'hidden'}>
                  <DriverTransitPanel tripId={selectedTrip.id} />
                </div>
              )}

              {/* Live Boarding Feed */}
              <section className="rounded-xl border bg-white p-4 space-y-2">
                <div className="flex items-center justify-between">
                  <h3 className="font-semibold text-slate-900">Live Boarding Feed</h3>
                  <span className="text-xs text-slate-500">
                    {selectedTrip.boardingOpen ? 'Auto-refreshes every 4s' : 'Read-only'}
                  </span>
                </div>
                {!activeFeed || activeFeed.recentBoardings.length === 0 ? (
                  <p className="text-xs text-slate-500">No students boarded yet.</p>
                ) : (
                  <ul className="space-y-1.5 text-xs">
                    {activeFeed.recentBoardings.map((b) => (
                      <li
                        key={b.id}
                        className={`flex flex-wrap items-center justify-between gap-2 rounded px-3 py-2 ${
                          b.voided ? 'bg-red-50 text-red-900' : 'bg-slate-50'
                        }`}
                      >
                        <div>
                          <span className="font-mono font-semibold">{b.studentLoginId}</span> —{' '}
                          {b.studentName}
                          {b.overrideReason && (
                            <span className="text-amber-700"> · Override: {b.overrideReason}</span>
                          )}
                          {b.voided && (
                            <span className="text-red-700">
                              {' '}
                              · Refunded ({b.voidReason || 'Trip cancelled'})
                            </span>
                          )}
                        </div>
                        <div className="flex items-center gap-1.5">
                          <span
                            className={`rounded px-1.5 py-0.5 font-semibold ${
                              b.method === 'QR_SCAN'
                                ? 'bg-emerald-100 text-emerald-800'
                                : 'bg-amber-100 text-amber-800'
                            }`}
                          >
                            {b.method}
                          </span>
                          {b.voided && (
                            <span className="rounded bg-red-200 px-1.5 py-0.5 text-[10px] font-bold text-red-900">
                              VOIDED
                            </span>
                          )}
                        </div>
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