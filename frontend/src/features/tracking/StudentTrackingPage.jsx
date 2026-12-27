import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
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

function passBadge(used, refunded) {
  if (used) return { text: 'USED', cls: 'bg-slate-200 text-slate-700' };
  if (refunded) return { text: 'REFUNDED - READY', cls: 'bg-emerald-100 text-emerald-800' };
  return { text: 'AVAILABLE', cls: 'bg-indigo-100 text-indigo-800' };
}

export default function StudentTrackingPage() {
  const [mode, setMode] = useState('MY_ROUTES'); // 'MY_ROUTES' | 'SEARCH'
  const [directionFilter, setDirectionFilter] = useState('ALL'); // 'ALL' | 'INBOUND' | 'OUTBOUND'
  const [searchInput, setSearchInput] = useState('');
  const [activeQuery, setActiveQuery] = useState('');

  const [liveData, setLiveData] = useState(null);
  const [searchData, setSearchData] = useState(null);
  const [selectedTripId, setSelectedTripId] = useState(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');

  useEffect(() => {
    let active = true;
    const load = () => {
      const request =
        mode === 'MY_ROUTES'
          ? trackingApi.getStudentLiveTracking().then((res) => {
              if (!active) return;
              setLiveData(res);
              setError('');
            })
          : trackingApi.searchStudentRoutes(activeQuery).then((res) => {
              if (!active) return;
              setSearchData(res);
              setError('');
            });

      request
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
  }, [mode, activeQuery]);

  const handleSearchSubmit = (e) => {
    e.preventDefault();
    setLoading(true);
    setActiveQuery(searchInput.trim());
    setMode('SEARCH');
  };

  const handleMyRoutesClick = () => {
    setSearchInput('');
    setActiveQuery('');
    setDirectionFilter('ALL');
    setMode('MY_ROUTES');
  };

  const assignedStopName =
    mode === 'MY_ROUTES' ? liveData?.assignedStopName : searchData?.assignedStopName;

  const myTripsFiltered = (liveData?.myTrips || []).filter(
    (item) => directionFilter === 'ALL' || item.trip.direction === directionFilter
  );

  const searchTripsFlat = (searchData?.routes || []).flatMap((r) => r.todayTrips || []);
  const selectableItems = mode === 'MY_ROUTES' ? myTripsFiltered : searchTripsFlat;

  const selectedItem =
    selectableItems.find((item) => item.trip.tripId === selectedTripId) ||
    selectableItems[0] ||
    null;
  const activeTrip = selectedItem?.trip || null;

  const osmUrl =
    activeTrip?.lastLat != null && activeTrip?.lastLng != null
      ? `https://www.openstreetmap.org/?mlat=${activeTrip.lastLat}&mlon=${activeTrip.lastLng}#map=16/${activeTrip.lastLat}/${activeTrip.lastLng}`
      : null;

  const dailyPass = liveData?.dailyPass || null;
  const inPass = dailyPass ? passBadge(dailyPass.inboundUsed, dailyPass.inboundRefunded) : null;
  const outPass = dailyPass ? passBadge(dailyPass.outboundUsed, dailyPass.outboundRefunded) : null;

  return (
    <div className="space-y-4">
      {/* Header */}
      <div className="flex flex-wrap items-center justify-between gap-2">
        <div>
          <h1 className="text-xl font-bold text-slate-900">Live Bus Tracking &amp; Route Search</h1>
          <p className="text-xs text-slate-600">
            Assigned Stop:{' '}
            <b>{assignedStopName || 'Not assigned yet (contact transport admin)'}</b>
          </p>
        </div>
        <div className="flex gap-2">
          <Link
            to="/student/scan"
            className="rounded-lg bg-indigo-600 px-3 py-1.5 text-xs font-semibold text-white hover:bg-indigo-700"
          >
            Scan QR
          </Link>
          <Link
            to="/student"
            className="rounded-lg border border-slate-300 bg-white px-3 py-1.5 text-xs font-medium hover:bg-slate-100"
          >
            Back to Home
          </Link>
        </div>
      </div>

      {/* Route Search Bar + My Routes Toggle */}
      <section className="rounded-xl border bg-white p-3.5 space-y-2.5">
        <form onSubmit={handleSearchSubmit} className="flex flex-wrap gap-2">
          <input
            type="text"
            placeholder="Search any route code, route name, or stop (blank = all routes)..."
            value={searchInput}
            onChange={(e) => setSearchInput(e.target.value)}
            className="flex-1 min-w-50 rounded-lg border px-3 py-2 text-sm"
          />
          <button
            type="submit"
            className={`rounded-lg px-4 py-2 text-xs font-semibold cursor-pointer ${
              mode === 'SEARCH'
                ? 'bg-indigo-600 text-white'
                : 'bg-slate-900 text-white hover:bg-slate-800'
            }`}
          >
            Search Routes
          </button>
          <button
            type="button"
            onClick={handleMyRoutesClick}
            className={`rounded-lg px-4 py-2 text-xs font-semibold cursor-pointer ${
              mode === 'MY_ROUTES'
                ? 'bg-indigo-600 text-white'
                : 'border border-indigo-300 bg-indigo-50 text-indigo-800 hover:bg-indigo-100'
            }`}
          >
            My Routes
          </button>
        </form>

        {/* Daily Pass Summary & Direction Filter */}
        <div className="flex flex-wrap items-center justify-between gap-2">
          {mode === 'MY_ROUTES' && (
            <div className="flex flex-wrap gap-1.5 text-xs">
              {['ALL', 'INBOUND', 'OUTBOUND'].map((dir) => (
                <button
                  key={dir}
                  type="button"
                  onClick={() => setDirectionFilter(dir)}
                  className={`rounded-md border px-2.5 py-1 font-medium cursor-pointer ${
                    directionFilter === dir
                      ? 'border-slate-900 bg-slate-900 text-white'
                      : 'border-slate-200 bg-slate-50 text-slate-700 hover:bg-slate-100'
                  }`}
                >
                  {dir}
                </button>
              ))}
            </div>
          )}

          {dailyPass && (
            <div className="flex flex-wrap items-center gap-2 text-[11px]">
              <span className="text-slate-500">Passes today:</span>
              <span className={`rounded px-2 py-0.5 font-semibold ${inPass.cls}`}>
                IN: {inPass.text}
              </span>
              <span className={`rounded px-2 py-0.5 font-semibold ${outPass.cls}`}>
                OUT: {outPass.text}
              </span>
            </div>
          )}
        </div>
      </section>

      {dailyPass && (dailyPass.inboundRefunded || dailyPass.outboundRefunded) && (
        <div className="rounded-lg border border-emerald-200 bg-emerald-50 p-3 text-xs text-emerald-900">
          Your boarding pass from a cancelled trip has been refunded. You can scan onto another
          eligible bus or replacement bus serving <b>{assignedStopName}</b>.
        </div>
      )}

      {error && (
        <div className="rounded-lg border border-red-200 bg-red-50 p-3.5 text-sm text-red-700">
          {error}
        </div>
      )}

      {loading && !liveData && !searchData ? (
        <p className="text-sm text-slate-600">Loading live bus status...</p>
      ) : mode === 'MY_ROUTES' ? (
        /* MY ROUTES VIEW */
        !liveData?.hasAssignedStop ? (
          <div className="rounded-xl border bg-white p-5 text-sm text-slate-600">
            No boarding stop is assigned to your account yet. Ask transport admin to assign your stop,
            or use <b>Search Routes</b> above to browse campus buses.
          </div>
        ) : myTripsFiltered.length === 0 ? (
          <div className="rounded-xl border bg-white p-5 text-sm text-slate-600">
            No buses scheduled today for your stop (<b>{liveData.assignedStopName}</b>) under this filter.
          </div>
        ) : (
          <section className="space-y-2">
            <div className="flex items-center justify-between">
              <h2 className="text-sm font-semibold text-slate-800">
                Buses Serving {liveData.assignedStopName} ({myTripsFiltered.length})
              </h2>
              <span className="text-xs text-slate-500">Tap a bus to track · Auto-refreshes 5s</span>
            </div>
            <div className="grid gap-2.5 sm:grid-cols-2 lg:grid-cols-3">
              {myTripsFiltered.map((item) => {
                const t = item.trip;
                const isSelected = activeTrip?.tripId === t.tripId;
                return (
                  <button
                    key={t.tripId}
                    type="button"
                    onClick={() => setSelectedTripId(t.tripId)}
                    className={`rounded-xl border p-3.5 text-left text-xs space-y-1.5 cursor-pointer transition ${
                      isSelected
                        ? 'border-indigo-600 bg-indigo-50/70 ring-1 ring-indigo-600'
                        : 'border-slate-200 bg-white hover:bg-slate-50'
                    }`}
                  >
                    <div className="flex flex-wrap items-center justify-between gap-1">
                      <div className="flex flex-wrap items-center gap-1">
                        <span className="font-mono font-bold text-slate-900">{t.routeCode}</span>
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
                      <span className="rounded bg-slate-200 px-1.5 py-0.5 text-[10px] font-semibold text-slate-800">
                        {t.status}
                      </span>
                    </div>

                    <div className="text-slate-700">
                      <b>{t.busNumber}</b> · Start {formatTimeShort(t.scheduledStartTime)} · Delay{' '}
                      {t.currentDelayMin}m
                    </div>

                    <div className="flex flex-wrap items-center justify-between gap-1">
                      {t.showOccupancy && t.boardedCount != null ? (
                        <span className="font-semibold text-indigo-800">
                          Count: {t.boardedCount}/{t.busCapacity}{' '}
                          {t.seatsAvailable === 0 ? (
                            <span className="rounded bg-red-100 px-1 text-red-700">FULL</span>
                          ) : (
                            <span className="text-emerald-700">({t.seatsAvailable} left)</span>
                          )}
                        </span>
                      ) : t.direction === 'OUTBOUND' && t.status === 'IN_TRANSIT' ? (
                        <span className="text-slate-500">Departed campus (count hidden)</span>
                      ) : (
                        <span className="text-slate-500">Cap: {t.busCapacity}</span>
                      )}

                      {item.busPassedStudentStop ? (
                        <span className="font-semibold text-emerald-700">Passed stop</span>
                      ) : item.estimatedArrivalTime ? (
                        <span className="font-semibold text-slate-800">
                          ETA {formatTimeShort(item.estimatedArrivalTime)}
                        </span>
                      ) : null}
                    </div>
                  </button>
                );
              })}
            </div>
          </section>
        )
      ) : (
        /* ROUTE SEARCH VIEW */
        <section className="space-y-3">
          <div className="flex items-center justify-between">
            <h2 className="text-sm font-semibold text-slate-800">
              {activeQuery
                ? `Search results for "${activeQuery}" (${searchData?.routes?.length ?? 0} route(s))`
                : `All Active Campus Routes (${searchData?.routes?.length ?? 0})`}
            </h2>
            <span className="text-xs text-slate-500">Auto-refreshes 5s</span>
          </div>

          {!searchData?.routes || searchData.routes.length === 0 ? (
            <div className="rounded-xl border bg-white p-5 text-sm text-slate-600">
              No active routes match &quot;{activeQuery}&quot;.
            </div>
          ) : (
            <div className="space-y-3">
              {searchData.routes.map((route) => (
                <div key={route.routeId} className="rounded-xl border bg-white p-4 space-y-2.5">
                  <div className="flex flex-wrap items-center justify-between gap-2">
                    <div className="flex flex-wrap items-center gap-1.5 text-sm">
                      <span className="font-mono font-bold text-slate-900">{route.routeCode}</span>
                      <span
                        className={`rounded px-1.5 py-0.5 text-[10px] font-semibold ${directionBadge(
                          route.direction
                        )}`}
                      >
                        {route.direction}
                      </span>
                      <span className="text-slate-700">{route.routeName}</span>
                    </div>
                    <span
                      className={`rounded px-2 py-0.5 text-[11px] font-semibold ${
                        route.eligibleForStudent
                          ? 'bg-emerald-100 text-emerald-800'
                          : 'bg-slate-200 text-slate-700'
                      }`}
                    >
                      {route.eligibleForStudent ? 'Eligible (serves your stop)' : 'Does not serve your stop'}
                    </span>
                  </div>

                  <div className="text-xs text-slate-500">
                    Stops: {route.stopNames.join(' → ') || 'None'}
                  </div>

                  {route.todayTrips.length === 0 ? (
                    <p className="text-xs text-slate-400">No buses scheduled today on this route.</p>
                  ) : (
                    <div className="grid gap-2 sm:grid-cols-2">
                      {route.todayTrips.map((item) => {
                        const t = item.trip;
                        const isSelected = activeTrip?.tripId === t.tripId;
                        return (
                          <button
                            key={t.tripId}
                            type="button"
                            onClick={() => setSelectedTripId(t.tripId)}
                            className={`rounded-lg border p-3 text-left text-xs space-y-1 cursor-pointer ${
                              isSelected
                                ? 'border-indigo-600 bg-indigo-50/70 ring-1 ring-indigo-600'
                                : 'border-slate-200 bg-slate-50 hover:bg-slate-100'
                            }`}
                          >
                            <div className="flex flex-wrap items-center justify-between gap-1">
                              <div className="flex items-center gap-1.5">
                                <span className="font-semibold text-slate-900">
                                  Trip #{t.tripId} · {t.busNumber}
                                </span>
                                {t.replacement && (
                                  <span className="rounded bg-amber-100 px-1.5 py-0.5 text-[10px] font-bold text-amber-900">
                                    REPLACEMENT
                                  </span>
                                )}
                              </div>
                              <span className="font-semibold text-slate-800">{t.status}</span>
                            </div>
                            <div className="text-slate-600">
                              Start {formatTimeShort(t.scheduledStartTime)} · Delay {t.currentDelayMin}m ·{' '}
                              {t.showOccupancy && t.boardedCount != null
                                ? `Count: ${t.boardedCount}/${t.busCapacity}`
                                : t.direction === 'OUTBOUND' && t.status === 'IN_TRANSIT'
                                  ? 'Departed campus (count hidden)'
                                  : `Cap ${t.busCapacity}`}
                            </div>
                          </button>
                        );
                      })}
                    </div>
                  )}
                </div>
              ))}
            </div>
          )}
        </section>
      )}

      {/* SELECTED BUS LIVE DETAIL PANEL */}
      {activeTrip && selectedItem && (
        <div className="space-y-4 pt-2 border-t border-slate-200">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <div className="flex flex-wrap items-center gap-2">
              <h2 className="text-base font-bold text-slate-900">
                Trip #{activeTrip.tripId} — {activeTrip.routeCode} ({activeTrip.busNumber})
              </h2>
              <span
                className={`rounded px-2 py-0.5 text-xs font-semibold ${directionBadge(
                  activeTrip.direction
                )}`}
              >
                {activeTrip.direction}
              </span>
              {activeTrip.replacement && (
                <span className="rounded bg-amber-100 px-2 py-0.5 text-xs font-bold text-amber-900">
                  REPLACEMENT BUS
                  {activeTrip.replacedTripId ? ` (for #${activeTrip.replacedTripId})` : ''}
                </span>
              )}
              {!selectedItem.eligibleForStudent && (
                <span className="rounded bg-slate-200 px-2 py-0.5 text-xs font-semibold text-slate-700">
                  VIEW ONLY (Not your stop)
                </span>
              )}
            </div>
          </div>

          {/* Alerts */}
          {activeTrip.status === 'CANCELLED' && (
            <div className="rounded-lg border border-red-300 bg-red-50 p-3.5 text-sm text-red-800">
              <b>Trip Cancelled:</b> This bus trip was cancelled by transport admin. Any student who
              boarded this trip has automatically received their boarding pass back.
            </div>
          )}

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

          {/* Status, Occupancy, ETA & GPS Cards */}
          <section className="grid gap-3 sm:grid-cols-2 lg:grid-cols-4">
            <div className="rounded-xl border bg-white p-4">
              <div className="text-xs text-slate-500">Trip Status</div>
              <div className="mt-1 text-lg font-bold text-slate-900">{activeTrip.status}</div>
              <div className="text-xs text-slate-600">
                Bus {activeTrip.busNumber} · {activeTrip.driverName}
              </div>
            </div>

            <div className="rounded-xl border bg-white p-4">
              <div className="text-xs text-slate-500">Live Occupancy</div>
              {activeTrip.showOccupancy && activeTrip.boardedCount != null ? (
                <>
                  <div className="mt-1 text-lg font-bold text-indigo-700">
                    {activeTrip.boardedCount} / {activeTrip.busCapacity}
                  </div>
                  <div className="text-xs text-slate-600">
                    {activeTrip.seatsAvailable === 0
                      ? 'Bus is FULL'
                      : `${activeTrip.seatsAvailable} seat(s) available`}
                  </div>
                </>
              ) : activeTrip.direction === 'OUTBOUND' && activeTrip.status === 'IN_TRANSIT' ? (
                <>
                  <div className="mt-1 text-sm font-bold text-slate-700">Hidden in Transit</div>
                  <div className="text-xs text-slate-500">
                    Shown only during campus boarding
                  </div>
                </>
              ) : (
                <>
                  <div className="mt-1 text-sm font-bold text-slate-700">
                    Capacity: {activeTrip.busCapacity}
                  </div>
                  <div className="text-xs text-slate-500">Live count starts on boarding</div>
                </>
              )}
            </div>

            <div className="rounded-xl border bg-white p-4">
              <div className="text-xs text-slate-500">ETA to Your Stop</div>
              {!selectedItem.eligibleForStudent ? (
                <div className="mt-1 text-sm font-medium text-slate-500">
                  Route does not pass your stop
                </div>
              ) : selectedItem.busPassedStudentStop ? (
                <div className="mt-1 text-sm font-bold text-emerald-700">Bus passed your stop</div>
              ) : selectedItem.estimatedArrivalTime ? (
                <>
                  <div className="mt-1 text-lg font-bold text-indigo-700">
                    {formatTimeShort(selectedItem.estimatedArrivalTime)}
                  </div>
                  <div className="text-xs text-slate-600">
                    ~{selectedItem.estimatedMinutesToStudentStop} min away (Delay:{' '}
                    {activeTrip.currentDelayMin} min)
                  </div>
                </>
              ) : (
                <div className="mt-1 text-sm text-slate-600">Trip closed</div>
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
              <h3 className="font-semibold text-slate-900">
                Stop Timeline ({activeTrip.stopsReachedCount} / {activeTrip.totalStops} reached)
              </h3>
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
        </div>
      )}
    </div>
  );
}