import { useEffect, useState } from 'react';
import { getApiErrorMessage } from '../../api/client';
import { adminApi } from './adminApi';

const TABS = ['stops', 'routes', 'students', 'drivers', 'buses', 'trips', 'notices'];

function getTodayIso() {
  const d = new Date();
  const y = d.getFullYear();
  const m = String(d.getMonth() + 1).padStart(2, '0');
  const day = String(d.getDate()).padStart(2, '0');
  return `${y}-${m}-${day}`;
}

function fetchAdminSnapshot() {
  return Promise.all([
    adminApi.listMasterStops(),
    adminApi.listStudents(),
    adminApi.listDrivers(),
    adminApi.listBuses(),
    adminApi.listRoutes(),
    adminApi.listTrips(),
    adminApi.listAnnouncements(),
  ]);
}

function directionBadge(direction) {
  return direction === 'OUTBOUND'
    ? 'bg-purple-100 text-purple-800'
    : 'bg-sky-100 text-sky-800';
}

export default function AdminDashboardPage() {
  const [tab, setTab] = useState('trips');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');

  const [masterStops, setMasterStops] = useState([]);
  const [students, setStudents] = useState([]);
  const [drivers, setDrivers] = useState([]);
  const [buses, setBuses] = useState([]);
  const [routes, setRoutes] = useState([]);
  const [trips, setTrips] = useState([]);
  const [announcements, setAnnouncements] = useState([]);

  // Forms
  const [masterStopForm, setMasterStopForm] = useState({
    stopName: '',
    latitude: '16.5062',
    longitude: '80.6480',
    defaultGeofenceRadiusM: '150',
  });

  const [studentForm, setStudentForm] = useState({
    loginId: '',
    fullName: '',
    email: '',
    password: '',
    stopId: '',
  });
  const [csvFile, setCsvFile] = useState(null);
  const [csvResult, setCsvResult] = useState(null);

  const [driverForm, setDriverForm] = useState({
    loginId: '',
    fullName: '',
    email: '',
    password: '',
  });
  const [driverCsvFile, setDriverCsvFile] = useState(null);
  const [driverCsvResult, setDriverCsvResult] = useState(null);

  const [busForm, setBusForm] = useState({
    busNumber: '',
    capacity: '45',
    status: 'ACTIVE',
  });

  const [routeForm, setRouteForm] = useState({
    routeCode: '',
    routeName: '',
    direction: 'INBOUND',
  });

  const [routeStopForm, setRouteStopForm] = useState({
    routeId: '',
    stopId: '',
    stopOrder: '1',
    geofenceRadiusM: '',
    scheduledOffsetMin: '0',
  });

  const [tripForm, setTripForm] = useState({
    routeId: '',
    busId: '',
    driverId: '',
    tripDate: getTodayIso(),
    scheduledStartTime: '07:30',
  });

  // Replacement dispatch modal/drawer state
  const [replaceTargetTrip, setReplaceTargetTrip] = useState(null);
  const [replaceForm, setReplaceForm] = useState({
    busId: '',
    driverId: '',
    scheduledStartTime: '',
    cancelReason: 'Bus breakdown - replacement dispatched',
  });

  // Boarding audit state
  const [auditTripId, setAuditTripId] = useState(null);
  const [auditMethod, setAuditMethod] = useState('');
  const [auditData, setAuditData] = useState(null);

  const [announcementForm, setAnnouncementForm] = useState({
    title: '',
    body: '',
    routeId: '',
    priority: 'NORMAL',
  });

  const loadAll = async () => {
    try {
      const [ms, st, dr, bu, rt, tr, an] = await fetchAdminSnapshot();
      setMasterStops(ms);
      setStudents(st);
      setDrivers(dr);
      setBuses(bu);
      setRoutes(rt);
      setTrips(tr);
      setAnnouncements(an);
    } catch (err) {
      setError(getApiErrorMessage(err, 'Failed to load admin data.'));
    } finally {
      setLoading(false);
    }
  };

  useEffect(() => {
    let active = true;
    fetchAdminSnapshot()
      .then(([ms, st, dr, bu, rt, tr, an]) => {
        if (!active) return;
        setMasterStops(ms);
        setStudents(st);
        setDrivers(dr);
        setBuses(bu);
        setRoutes(rt);
        setTrips(tr);
        setAnnouncements(an);
      })
      .catch((err) => {
        if (active) setError(getApiErrorMessage(err, 'Failed to load admin data.'));
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
    };
  }, []);

  const runAction = async (fn, successMsg) => {
    setError('');
    setNotice('');
    try {
      const result = await fn();
      if (typeof successMsg === 'function') {
        setNotice(successMsg(result));
      } else if (successMsg) {
        setNotice(successMsg);
      }
      await loadAll();
    } catch (err) {
      setError(getApiErrorMessage(err, 'Action failed.'));
    }
  };

  const confirmDelete = (label, fn) => {
    if (!window.confirm(`Permanently delete ${label}? This cannot be undone.`)) {
      return;
    }
    runAction(fn, (res) => res?.message || `Deleted ${label}.`);
  };

  const activeMasterStops = masterStops.filter((s) => s.active);

  const handleCreateMasterStop = (e) => {
    e.preventDefault();
    runAction(async () => {
      await adminApi.createMasterStop({
        stopName: masterStopForm.stopName,
        latitude: Number(masterStopForm.latitude),
        longitude: Number(masterStopForm.longitude),
        defaultGeofenceRadiusM: Number(masterStopForm.defaultGeofenceRadiusM || 150),
      });
      setMasterStopForm({
        stopName: '',
        latitude: '16.5062',
        longitude: '80.6480',
        defaultGeofenceRadiusM: '150',
      });
    }, 'Master stop created.');
  };

  const handleCreateStudent = (e) => {
    e.preventDefault();
    runAction(async () => {
      await adminApi.createStudent({
        loginId: studentForm.loginId,
        fullName: studentForm.fullName,
        email: studentForm.email,
        password: studentForm.password || null,
        stopId: studentForm.stopId ? Number(studentForm.stopId) : null,
      });
      setStudentForm({ loginId: '', fullName: '', email: '', password: '', stopId: '' });
    }, 'Student created.');
  };

  const handleCsvUpload = (e) => {
    e.preventDefault();
    if (!csvFile) {
      setError('Select a CSV file first.');
      return;
    }
    const formEl = e.currentTarget;
    runAction(async () => {
      const res = await adminApi.importStudentsCsv(csvFile);
      setCsvResult(res);
      setCsvFile(null);
      formEl.reset();
    }, 'CSV import finished.');
  };

  const handleCreateDriver = (e) => {
    e.preventDefault();
    runAction(async () => {
      await adminApi.createDriver({
        loginId: driverForm.loginId,
        fullName: driverForm.fullName,
        email: driverForm.email,
        password: driverForm.password || null,
      });
      setDriverForm({ loginId: '', fullName: '', email: '', password: '' });
    }, 'Driver created.');
  };

  const handleDriverCsvUpload = (e) => {
    e.preventDefault();
    if (!driverCsvFile) {
      setError('Select a driver CSV file first.');
      return;
    }
    const formEl = e.currentTarget;
    runAction(async () => {
      const res = await adminApi.importDriversCsv(driverCsvFile);
      setDriverCsvResult(res);
      setDriverCsvFile(null);
      formEl.reset();
    }, 'Driver CSV import finished.');
  };

  const handleCreateBus = (e) => {
    e.preventDefault();
    runAction(async () => {
      await adminApi.createBus({
        busNumber: busForm.busNumber,
        capacity: Number(busForm.capacity),
        status: busForm.status,
      });
      setBusForm({ busNumber: '', capacity: '45', status: 'ACTIVE' });
    }, 'Bus added.');
  };

  const handleCreateRoute = (e) => {
    e.preventDefault();
    runAction(async () => {
      await adminApi.createRoute({
        routeCode: routeForm.routeCode,
        routeName: routeForm.routeName,
        direction: routeForm.direction,
        active: true,
        stops: [],
      });
      setRouteForm({ routeCode: '', routeName: '', direction: 'INBOUND' });
    }, 'Route created.');
  };

  const handleAddStopToRoute = (e) => {
    e.preventDefault();
    if (!routeStopForm.routeId || !routeStopForm.stopId) {
      setError('Select both a route and a master stop.');
      return;
    }
    runAction(async () => {
      await adminApi.addStopToRoute(Number(routeStopForm.routeId), {
        stopId: Number(routeStopForm.stopId),
        stopOrder: Number(routeStopForm.stopOrder),
        geofenceRadiusM: routeStopForm.geofenceRadiusM
          ? Number(routeStopForm.geofenceRadiusM)
          : null,
        scheduledOffsetMin: Number(routeStopForm.scheduledOffsetMin || 0),
      });
      setRouteStopForm((prev) => ({
        ...prev,
        stopId: '',
        stopOrder: String(Number(prev.stopOrder) + 1),
      }));
    }, 'Master stop attached to route.');
  };

  const handleCreateTrip = (e) => {
    e.preventDefault();
    runAction(async () => {
      await adminApi.createTrip({
        routeId: Number(tripForm.routeId),
        busId: Number(tripForm.busId),
        driverId: Number(tripForm.driverId),
        tripDate: tripForm.tripDate,
        scheduledStartTime: tripForm.scheduledStartTime,
      });
    }, 'Trip scheduled.');
  };

  const handleCancelTrip = (trip) => {
    const reason = window.prompt(
      `Cancel Trip #${trip.id} (${trip.routeCode} · ${trip.busNumber}) and refund all student boarding passes? Enter reason:`,
      'Cancelled by transport admin'
    );
    if (reason === null) return;
    runAction(
      () => adminApi.cancelTrip(trip.id, reason.trim()),
      (res) => res?.message || `Trip #${trip.id} cancelled.`
    );
  };

  const openReplacePanel = (trip) => {
    setReplaceTargetTrip(trip);
    setReplaceForm({
      busId: '',
      driverId: String(trip.driverId),
      scheduledStartTime: String(trip.scheduledStartTime || '').slice(0, 5),
      cancelReason: 'Bus breakdown - replacement dispatched',
    });
    setError('');
    setNotice('');
  };

  const handleReplaceTrip = (e) => {
    e.preventDefault();
    if (!replaceTargetTrip) return;
    runAction(
      async () => {
        const res = await adminApi.replaceTrip(replaceTargetTrip.id, {
          busId: Number(replaceForm.busId),
          driverId: Number(replaceForm.driverId),
          scheduledStartTime: replaceForm.scheduledStartTime || null,
          cancelReason: replaceForm.cancelReason.trim() || null,
        });
        setReplaceTargetTrip(null);
        return res;
      },
      (res) => res?.message || 'Replacement bus dispatched.'
    );
  };

  const loadBoardings = async (tripId, method = '') => {
    setError('');
    try {
      const data = await adminApi.listTripBoardings(tripId, method || undefined);
      setAuditTripId(tripId);
      setAuditMethod(method);
      setAuditData(data);
    } catch (err) {
      setError(getApiErrorMessage(err, 'Failed to load boarding logs.'));
    }
  };

  const handleCreateAnnouncement = (e) => {
    e.preventDefault();
    runAction(async () => {
      await adminApi.createAnnouncement({
        title: announcementForm.title,
        body: announcementForm.body,
        routeId: announcementForm.routeId ? Number(announcementForm.routeId) : null,
        priority: announcementForm.priority,
      });
      setAnnouncementForm({ title: '', body: '', routeId: '', priority: 'NORMAL' });
    }, 'Announcement posted.');
  };

  if (loading) {
    return <p className="text-sm text-slate-600">Loading admin console...</p>;
  }

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <h1 className="text-xl font-bold text-slate-900">Admin Console</h1>
        <div className="flex flex-wrap gap-1.5">
          {TABS.map((t) => (
            <button
              key={t}
              type="button"
              onClick={() => setTab(t)}
              className={`rounded-lg px-3 py-1.5 text-sm font-medium capitalize cursor-pointer ${
                tab === t
                  ? 'bg-indigo-600 text-white'
                  : 'border border-slate-300 bg-white text-slate-700 hover:bg-slate-100'
              }`}
            >
              {t}
            </button>
          ))}
        </div>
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

      {/* MASTER STOPS TAB */}
      {tab === 'stops' && (
        <div className="space-y-4">
          <form onSubmit={handleCreateMasterStop} className="grid gap-2 rounded-xl border bg-white p-4 sm:grid-cols-5">
            <input
              required
              placeholder="Stop Name (e.g. Mangalagiri)"
              value={masterStopForm.stopName}
              onChange={(e) => setMasterStopForm({ ...masterStopForm, stopName: e.target.value })}
              className="rounded border px-2.5 py-1.5 text-sm"
            />
            <input
              required
              type="number"
              step="any"
              placeholder="Latitude"
              value={masterStopForm.latitude}
              onChange={(e) => setMasterStopForm({ ...masterStopForm, latitude: e.target.value })}
              className="rounded border px-2.5 py-1.5 text-sm"
            />
            <input
              required
              type="number"
              step="any"
              placeholder="Longitude"
              value={masterStopForm.longitude}
              onChange={(e) => setMasterStopForm({ ...masterStopForm, longitude: e.target.value })}
              className="rounded border px-2.5 py-1.5 text-sm"
            />
            <input
              required
              type="number"
              min={10}
              placeholder="Geofence (m)"
              value={masterStopForm.defaultGeofenceRadiusM}
              onChange={(e) =>
                setMasterStopForm({ ...masterStopForm, defaultGeofenceRadiusM: e.target.value })
              }
              className="rounded border px-2.5 py-1.5 text-sm"
            />
            <button className="rounded bg-indigo-600 px-3 py-1.5 text-sm font-medium text-white cursor-pointer">
              Add Master Stop
            </button>
          </form>

          <div className="overflow-x-auto rounded-xl border bg-white">
            <table className="w-full text-left text-sm">
              <thead className="border-b bg-slate-50 text-xs uppercase text-slate-600">
                <tr>
                  <th className="p-2.5">Stop Name</th>
                  <th className="p-2.5">Coordinates</th>
                  <th className="p-2.5">Default Geofence</th>
                  <th className="p-2.5">Status</th>
                  <th className="p-2.5">Action</th>
                </tr>
              </thead>
              <tbody>
                {masterStops.map((s) => (
                  <tr key={s.id} className="border-b last:border-0">
                    <td className="p-2.5 font-semibold">{s.stopName}</td>
                    <td className="p-2.5 font-mono text-xs">
                      {s.latitude}, {s.longitude}
                    </td>
                    <td className="p-2.5">{s.defaultGeofenceRadiusM}m</td>
                    <td className="p-2.5">{s.active ? 'ACTIVE' : 'INACTIVE'}</td>
                    <td className="p-2.5">
                      <div className="flex flex-wrap gap-1.5">
                        <button
                          type="button"
                          onClick={() =>
                            runAction(
                              () => adminApi.updateMasterStop(s.id, { active: !s.active }),
                              `Updated ${s.stopName}.`
                            )
                          }
                          className="rounded border px-2 py-1 text-xs hover:bg-slate-100 cursor-pointer"
                        >
                          {s.active ? 'Deactivate' : 'Activate'}
                        </button>
                        <button
                          type="button"
                          onClick={() =>
                            confirmDelete(`stop "${s.stopName}"`, () => adminApi.deleteMasterStop(s.id))
                          }
                          className="rounded border border-red-300 px-2 py-1 text-xs text-red-700 hover:bg-red-50 cursor-pointer"
                        >
                          Delete
                        </button>
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </div>
      )}

      {/* ROUTES TAB */}
      {tab === 'routes' && (
        <div className="space-y-4">
          <div className="grid gap-4 md:grid-cols-2">
            <form onSubmit={handleCreateRoute} className="space-y-2 rounded-xl border bg-white p-4">
              <h2 className="font-semibold">Create Directional Route</h2>
              <input
                required
                placeholder="Route Code (e.g. VJA-01-OUT)"
                value={routeForm.routeCode}
                onChange={(e) => setRouteForm({ ...routeForm, routeCode: e.target.value })}
                className="w-full rounded border px-2.5 py-1.5 text-sm"
              />
              <input
                required
                placeholder="Route Name (e.g. Campus -> Vijayawada Evening)"
                value={routeForm.routeName}
                onChange={(e) => setRouteForm({ ...routeForm, routeName: e.target.value })}
                className="w-full rounded border px-2.5 py-1.5 text-sm"
              />
              <select
                value={routeForm.direction}
                onChange={(e) => setRouteForm({ ...routeForm, direction: e.target.value })}
                className="w-full rounded border px-2.5 py-1.5 text-sm"
              >
                <option value="INBOUND">INBOUND (City to Campus)</option>
                <option value="OUTBOUND">OUTBOUND (Campus to City)</option>
              </select>
              <button className="rounded bg-indigo-600 px-3 py-1.5 text-sm font-medium text-white cursor-pointer">
                Create Route
              </button>
            </form>

            <form onSubmit={handleAddStopToRoute} className="space-y-2 rounded-xl border bg-white p-4">
              <h2 className="font-semibold">Attach Master Stop to Route</h2>
              <select
                required
                value={routeStopForm.routeId}
                onChange={(e) => setRouteStopForm({ ...routeStopForm, routeId: e.target.value })}
                className="w-full rounded border px-2.5 py-1.5 text-sm"
              >
                <option value="">Select Route</option>
                {routes.map((r) => (
                  <option key={r.id} value={r.id}>
                    {r.routeCode} ({r.direction}) - {r.routeName}
                  </option>
                ))}
              </select>
              <select
                required
                value={routeStopForm.stopId}
                onChange={(e) => setRouteStopForm({ ...routeStopForm, stopId: e.target.value })}
                className="w-full rounded border px-2.5 py-1.5 text-sm"
              >
                <option value="">Select Master Stop</option>
                {activeMasterStops.map((s) => (
                  <option key={s.id} value={s.id}>
                    {s.stopName} ({s.defaultGeofenceRadiusM}m)
                  </option>
                ))}
              </select>
              <div className="grid grid-cols-3 gap-2">
                <input
                  required
                  type="number"
                  min={1}
                  placeholder="Order"
                  value={routeStopForm.stopOrder}
                  onChange={(e) => setRouteStopForm({ ...routeStopForm, stopOrder: e.target.value })}
                  className="rounded border px-2.5 py-1.5 text-sm"
                />
                <input
                  required
                  type="number"
                  min={0}
                  placeholder="Offset (min)"
                  value={routeStopForm.scheduledOffsetMin}
                  onChange={(e) =>
                    setRouteStopForm({ ...routeStopForm, scheduledOffsetMin: e.target.value })
                  }
                  className="rounded border px-2.5 py-1.5 text-sm"
                />
                <input
                  type="number"
                  min={10}
                  placeholder="Radius override"
                  value={routeStopForm.geofenceRadiusM}
                  onChange={(e) =>
                    setRouteStopForm({ ...routeStopForm, geofenceRadiusM: e.target.value })
                  }
                  className="rounded border px-2.5 py-1.5 text-sm"
                />
              </div>
              <button className="rounded bg-slate-900 px-3 py-1.5 text-sm font-medium text-white cursor-pointer">
                Attach Stop
              </button>
            </form>
          </div>

          <div className="space-y-3">
            {routes.map((r) => (
              <div key={r.id} className="rounded-xl border bg-white p-4">
                <div className="flex flex-wrap items-center justify-between gap-2">
                  <div className="flex flex-wrap items-center gap-2">
                    <span className="font-mono font-bold">{r.routeCode}</span>
                    <span className={`rounded px-2 py-0.5 text-xs font-semibold ${directionBadge(r.direction)}`}>
                      {r.direction}
                    </span>
                    <span className="text-sm text-slate-700">{r.routeName}</span>
                    <span className="text-xs text-slate-500">({r.active ? 'ACTIVE' : 'INACTIVE'})</span>
                  </div>
                  <div className="flex flex-wrap gap-1.5">
                    <button
                      type="button"
                      onClick={() =>
                        runAction(() => adminApi.updateRoute(r.id, { active: !r.active }), 'Route updated.')
                      }
                      className="rounded border px-2 py-1 text-xs hover:bg-slate-100 cursor-pointer"
                    >
                      {r.active ? 'Deactivate' : 'Activate'}
                    </button>
                    <button
                      type="button"
                      onClick={() =>
                        confirmDelete(`route "${r.routeCode}"`, () => adminApi.deleteRoute(r.id))
                      }
                      className="rounded border border-red-300 px-2 py-1 text-xs text-red-700 hover:bg-red-50 cursor-pointer"
                    >
                      Delete
                    </button>
                  </div>
                </div>
                <ul className="mt-2 space-y-1 text-xs text-slate-700">
                  {r.stops.length === 0 && <li className="text-slate-400">No stops attached yet.</li>}
                  {r.stops.map((s) => (
                    <li key={s.id} className="flex items-center justify-between rounded bg-slate-50 px-2.5 py-1.5">
                      <span>
                        #{s.stopOrder} <b>{s.stopName}</b> ({s.latitude}, {s.longitude}) · +{s.scheduledOffsetMin}m ·{' '}
                        {s.geofenceRadiusM}m radius
                      </span>
                      <button
                        type="button"
                        onClick={() =>
                          runAction(
                            () => adminApi.deleteStopFromRoute(r.id, s.id),
                            'Stop removed from route.'
                          )
                        }
                        className="text-red-600 hover:underline cursor-pointer"
                      >
                        Remove
                      </button>
                    </li>
                  ))}
                </ul>
              </div>
            ))}
          </div>
        </div>
      )}

      {/* STUDENTS TAB */}
      {tab === 'students' && (
        <div className="space-y-4">
          <div className="grid gap-4 md:grid-cols-2">
            <form onSubmit={handleCreateStudent} className="space-y-2 rounded-xl border bg-white p-4">
              <h2 className="font-semibold">Add Student (Stop-Based Access)</h2>
              <input
                required
                placeholder="Login ID (e.g. 25BCE0099)"
                value={studentForm.loginId}
                onChange={(e) => setStudentForm({ ...studentForm, loginId: e.target.value })}
                className="w-full rounded border px-2.5 py-1.5 text-sm"
              />
              <input
                required
                placeholder="Full Name"
                value={studentForm.fullName}
                onChange={(e) => setStudentForm({ ...studentForm, fullName: e.target.value })}
                className="w-full rounded border px-2.5 py-1.5 text-sm"
              />
              <input
                required
                type="email"
                placeholder="Email"
                value={studentForm.email}
                onChange={(e) => setStudentForm({ ...studentForm, email: e.target.value })}
                className="w-full rounded border px-2.5 py-1.5 text-sm"
              />
              <input
                type="password"
                placeholder="Password (blank = Pass@123)"
                value={studentForm.password}
                onChange={(e) => setStudentForm({ ...studentForm, password: e.target.value })}
                className="w-full rounded border px-2.5 py-1.5 text-sm"
              />
              <select
                value={studentForm.stopId}
                onChange={(e) => setStudentForm({ ...studentForm, stopId: e.target.value })}
                className="w-full rounded border px-2.5 py-1.5 text-sm"
              >
                <option value="">No Assigned Stop</option>
                {activeMasterStops.map((s) => (
                  <option key={s.id} value={s.id}>
                    {s.stopName}
                  </option>
                ))}
              </select>
              <button className="rounded bg-indigo-600 px-3 py-1.5 text-sm font-medium text-white cursor-pointer">
                Create Student
              </button>
            </form>

            <form onSubmit={handleCsvUpload} className="space-y-2 rounded-xl border bg-white p-4">
              <h2 className="font-semibold">Import Students CSV</h2>
              <p className="text-xs text-slate-500">
                Header: <code>login_id,full_name,email,stop_name</code>
              </p>
              <input
                type="file"
                accept=".csv,text/csv"
                onChange={(e) => setCsvFile(e.target.files?.[0] || null)}
                className="block w-full text-sm"
              />
              <button className="rounded bg-slate-900 px-3 py-1.5 text-sm font-medium text-white cursor-pointer">
                Upload CSV
              </button>
              {csvResult && (
                <div className="rounded bg-slate-50 p-2.5 text-xs space-y-1">
                  <p>
                    Total: <b>{csvResult.totalRows}</b> | Imported: <b>{csvResult.importedCount}</b> |
                    Skipped: <b>{csvResult.skippedCount}</b> (Default password:{' '}
                    <code>{csvResult.defaultPassword}</code>)
                  </p>
                  {csvResult.errors?.map((er, idx) => (
                    <p key={idx} className="text-red-700">
                      Row {er.rowNumber} ({er.loginId}): {er.reason}
                    </p>
                  ))}
                </div>
              )}
            </form>
          </div>

          <div className="overflow-x-auto rounded-xl border bg-white">
            <table className="w-full text-left text-sm">
              <thead className="border-b bg-slate-50 text-xs uppercase text-slate-600">
                <tr>
                  <th className="p-2.5">Login ID</th>
                  <th className="p-2.5">Name</th>
                  <th className="p-2.5">Assigned Stop</th>
                  <th className="p-2.5">Status</th>
                  <th className="p-2.5">Action</th>
                </tr>
              </thead>
              <tbody>
                {students.map((s) => (
                  <tr key={s.id} className="border-b last:border-0">
                    <td className="p-2.5 font-mono">{s.loginId}</td>
                    <td className="p-2.5">
                      <div>{s.fullName}</div>
                      <div className="text-xs text-slate-500">{s.email}</div>
                    </td>
                    <td className="p-2.5">
                      <select
                        value={s.stopId || ''}
                        onChange={(e) => {
                          const val = e.target.value;
                          runAction(
                            () =>
                              adminApi.updateStudent(
                                s.id,
                                val ? { stopId: Number(val) } : { clearStop: true }
                              ),
                            `Updated stop for ${s.loginId}.`
                          );
                        }}
                        className="rounded border px-2 py-1 text-xs"
                      >
                        <option value="">Unassigned</option>
                        {activeMasterStops.map((ms) => (
                          <option key={ms.id} value={ms.id}>
                            {ms.stopName}
                          </option>
                        ))}
                      </select>
                    </td>
                    <td className="p-2.5">{s.active ? 'ACTIVE' : 'INACTIVE'}</td>
                    <td className="p-2.5">
                      <div className="flex flex-wrap gap-1.5">
                        <button
                          type="button"
                          onClick={() =>
                            runAction(
                              () => adminApi.updateStudent(s.id, { active: !s.active }),
                              `Updated ${s.loginId}.`
                            )
                          }
                          className="rounded border px-2 py-1 text-xs hover:bg-slate-100 cursor-pointer"
                        >
                          {s.active ? 'Deactivate' : 'Activate'}
                        </button>
                        <button
                          type="button"
                          onClick={() =>
                            confirmDelete(`student "${s.loginId}"`, () => adminApi.deleteStudent(s.id))
                          }
                          className="rounded border border-red-300 px-2 py-1 text-xs text-red-700 hover:bg-red-50 cursor-pointer"
                        >
                          Delete
                        </button>
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </div>
      )}

      {/* DRIVERS TAB */}
      {tab === 'drivers' && (
        <div className="space-y-4">
          <div className="grid gap-4 md:grid-cols-2">
            <form onSubmit={handleCreateDriver} className="space-y-2 rounded-xl border bg-white p-4">
              <h2 className="font-semibold">Add Driver</h2>
              <input
                required
                placeholder="Driver ID (e.g. DRV002)"
                value={driverForm.loginId}
                onChange={(e) => setDriverForm({ ...driverForm, loginId: e.target.value })}
                className="w-full rounded border px-2.5 py-1.5 text-sm"
              />
              <input
                required
                placeholder="Full Name"
                value={driverForm.fullName}
                onChange={(e) => setDriverForm({ ...driverForm, fullName: e.target.value })}
                className="w-full rounded border px-2.5 py-1.5 text-sm"
              />
              <input
                required
                type="email"
                placeholder="Email"
                value={driverForm.email}
                onChange={(e) => setDriverForm({ ...driverForm, email: e.target.value })}
                className="w-full rounded border px-2.5 py-1.5 text-sm"
              />
              <input
                type="password"
                placeholder="Password (blank = Pass@123)"
                value={driverForm.password}
                onChange={(e) => setDriverForm({ ...driverForm, password: e.target.value })}
                className="w-full rounded border px-2.5 py-1.5 text-sm"
              />
              <button className="rounded bg-indigo-600 px-3 py-1.5 text-sm font-medium text-white cursor-pointer">
                Add Driver
              </button>
            </form>

            <form onSubmit={handleDriverCsvUpload} className="space-y-2 rounded-xl border bg-white p-4">
              <h2 className="font-semibold">Import Drivers CSV</h2>
              <p className="text-xs text-slate-500">
                Header: <code>login_id,full_name,email</code>
              </p>
              <input
                type="file"
                accept=".csv,text/csv"
                onChange={(e) => setDriverCsvFile(e.target.files?.[0] || null)}
                className="block w-full text-sm"
              />
              <button className="rounded bg-slate-900 px-3 py-1.5 text-sm font-medium text-white cursor-pointer">
                Upload CSV
              </button>
              {driverCsvResult && (
                <div className="rounded bg-slate-50 p-2.5 text-xs space-y-1">
                  <p>
                    Total: <b>{driverCsvResult.totalRows}</b> | Imported:{' '}
                    <b>{driverCsvResult.importedCount}</b> | Skipped:{' '}
                    <b>{driverCsvResult.skippedCount}</b> (Default password:{' '}
                    <code>{driverCsvResult.defaultPassword}</code>)
                  </p>
                  {driverCsvResult.errors?.map((er, idx) => (
                    <p key={idx} className="text-red-700">
                      Row {er.rowNumber} ({er.loginId}): {er.reason}
                    </p>
                  ))}
                </div>
              )}
            </form>
          </div>

          <div className="overflow-x-auto rounded-xl border bg-white">
            <table className="w-full text-left text-sm">
              <thead className="border-b bg-slate-50 text-xs uppercase text-slate-600">
                <tr>
                  <th className="p-2.5">Driver ID</th>
                  <th className="p-2.5">Name</th>
                  <th className="p-2.5">Email</th>
                  <th className="p-2.5">Status</th>
                  <th className="p-2.5">Action</th>
                </tr>
              </thead>
              <tbody>
                {drivers.map((d) => (
                  <tr key={d.id} className="border-b last:border-0">
                    <td className="p-2.5 font-mono">{d.loginId}</td>
                    <td className="p-2.5">{d.fullName}</td>
                    <td className="p-2.5">{d.email}</td>
                    <td className="p-2.5">{d.active ? 'ACTIVE' : 'INACTIVE'}</td>
                    <td className="p-2.5">
                      <div className="flex flex-wrap gap-1.5">
                        <button
                          type="button"
                          onClick={() =>
                            runAction(
                              () => adminApi.updateDriver(d.id, { active: !d.active }),
                              `Updated ${d.loginId}.`
                            )
                          }
                          className="rounded border px-2 py-1 text-xs hover:bg-slate-100 cursor-pointer"
                        >
                          {d.active ? 'Deactivate' : 'Activate'}
                        </button>
                        <button
                          type="button"
                          onClick={() =>
                            confirmDelete(`driver "${d.loginId}"`, () => adminApi.deleteDriver(d.id))
                          }
                          className="rounded border border-red-300 px-2 py-1 text-xs text-red-700 hover:bg-red-50 cursor-pointer"
                        >
                          Delete
                        </button>
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </div>
      )}

      {/* BUSES TAB */}
      {tab === 'buses' && (
        <div className="space-y-4">
          <form onSubmit={handleCreateBus} className="grid gap-2 rounded-xl border bg-white p-4 sm:grid-cols-4">
            <input
              required
              placeholder="Bus Number (AP16-BUS-02)"
              value={busForm.busNumber}
              onChange={(e) => setBusForm({ ...busForm, busNumber: e.target.value })}
              className="rounded border px-2.5 py-1.5 text-sm"
            />
            <input
              required
              type="number"
              min={1}
              placeholder="Capacity"
              value={busForm.capacity}
              onChange={(e) => setBusForm({ ...busForm, capacity: e.target.value })}
              className="rounded border px-2.5 py-1.5 text-sm"
            />
            <select
              value={busForm.status}
              onChange={(e) => setBusForm({ ...busForm, status: e.target.value })}
              className="rounded border px-2.5 py-1.5 text-sm"
            >
              <option value="ACTIVE">ACTIVE</option>
              <option value="MAINTENANCE">MAINTENANCE</option>
            </select>
            <button className="rounded bg-indigo-600 px-3 py-1.5 text-sm font-medium text-white cursor-pointer">
              Add Bus
            </button>
          </form>

          <div className="overflow-x-auto rounded-xl border bg-white">
            <table className="w-full text-left text-sm">
              <thead className="border-b bg-slate-50 text-xs uppercase text-slate-600">
                <tr>
                  <th className="p-2.5">Bus Number</th>
                  <th className="p-2.5">Capacity</th>
                  <th className="p-2.5">Status</th>
                  <th className="p-2.5">Action</th>
                </tr>
              </thead>
              <tbody>
                {buses.map((b) => (
                  <tr key={b.id} className="border-b last:border-0">
                    <td className="p-2.5 font-mono">{b.busNumber}</td>
                    <td className="p-2.5">{b.capacity}</td>
                    <td className="p-2.5">{b.status}</td>
                    <td className="p-2.5">
                      <div className="flex flex-wrap gap-1.5">
                        <button
                          type="button"
                          onClick={() =>
                            runAction(
                              () =>
                                adminApi.updateBus(b.id, {
                                  status: b.status === 'ACTIVE' ? 'MAINTENANCE' : 'ACTIVE',
                                }),
                              `Updated ${b.busNumber}.`
                            )
                          }
                          className="rounded border px-2 py-1 text-xs hover:bg-slate-100 cursor-pointer"
                        >
                          Toggle Status
                        </button>
                        <button
                          type="button"
                          onClick={() =>
                            confirmDelete(`bus "${b.busNumber}"`, () => adminApi.deleteBus(b.id))
                          }
                          className="rounded border border-red-300 px-2 py-1 text-xs text-red-700 hover:bg-red-50 cursor-pointer"
                        >
                          Delete
                        </button>
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </div>
      )}

      {/* TRIPS, CANCEL/REPLACE & BOARDING AUDIT TAB */}
      {tab === 'trips' && (
        <div className="space-y-4">
          <form onSubmit={handleCreateTrip} className="grid gap-2 rounded-xl border bg-white p-4 sm:grid-cols-6">
            <select
              required
              value={tripForm.routeId}
              onChange={(e) => setTripForm({ ...tripForm, routeId: e.target.value })}
              className="rounded border px-2 py-1.5 text-sm"
            >
              <option value="">Route</option>
              {routes.filter((r) => r.active).map((r) => (
                <option key={r.id} value={r.id}>
                  {r.routeCode} ({r.direction})
                </option>
              ))}
            </select>
            <select
              required
              value={tripForm.busId}
              onChange={(e) => setTripForm({ ...tripForm, busId: e.target.value })}
              className="rounded border px-2 py-1.5 text-sm"
            >
              <option value="">Bus</option>
              {buses.filter((b) => b.status === 'ACTIVE').map((b) => (
                <option key={b.id} value={b.id}>
                  {b.busNumber} ({b.capacity})
                </option>
              ))}
            </select>
            <select
              required
              value={tripForm.driverId}
              onChange={(e) => setTripForm({ ...tripForm, driverId: e.target.value })}
              className="rounded border px-2 py-1.5 text-sm"
            >
              <option value="">Driver</option>
              {drivers.filter((d) => d.active).map((d) => (
                <option key={d.id} value={d.id}>
                  {d.loginId} - {d.fullName}
                </option>
              ))}
            </select>
            <input
              required
              type="date"
              value={tripForm.tripDate}
              onChange={(e) => setTripForm({ ...tripForm, tripDate: e.target.value })}
              className="rounded border px-2 py-1.5 text-sm"
            />
            <input
              required
              type="time"
              value={tripForm.scheduledStartTime}
              onChange={(e) => setTripForm({ ...tripForm, scheduledStartTime: e.target.value })}
              className="rounded border px-2 py-1.5 text-sm"
            />
            <button className="rounded bg-indigo-600 px-3 py-1.5 text-sm font-medium text-white cursor-pointer">
              Schedule Trip
            </button>
          </form>

          {/* Dispatch Replacement Panel */}
          {replaceTargetTrip && (
            <form
              onSubmit={handleReplaceTrip}
              className="rounded-xl border border-amber-300 bg-amber-50 p-4 space-y-3"
            >
              <div className="flex flex-wrap items-center justify-between gap-2">
                <h3 className="text-sm font-bold text-amber-950">
                  Dispatch Replacement for Trip #{replaceTargetTrip.id} ({replaceTargetTrip.routeCode} ·{' '}
                  {replaceTargetTrip.busNumber})
                </h3>
                <button
                  type="button"
                  onClick={() => setReplaceTargetTrip(null)}
                  className="text-xs font-semibold text-slate-600 hover:underline cursor-pointer"
                >
                  Close
                </button>
              </div>
              <p className="text-xs text-amber-900">
                If Trip #{replaceTargetTrip.id} is still active, this cancels it, refunds all scanned student
                boarding passes, and creates a new trip marked with a <b>REPLACEMENT</b> badge.
              </p>
              <div className="grid gap-2 sm:grid-cols-4">
                <select
                  required
                  value={replaceForm.busId}
                  onChange={(e) => setReplaceForm({ ...replaceForm, busId: e.target.value })}
                  className="rounded border bg-white px-2 py-1.5 text-sm"
                >
                  <option value="">Replacement Bus</option>
                  {buses.filter((b) => b.status === 'ACTIVE').map((b) => (
                    <option key={b.id} value={b.id}>
                      {b.busNumber} (Cap {b.capacity})
                    </option>
                  ))}
                </select>
                <select
                  required
                  value={replaceForm.driverId}
                  onChange={(e) => setReplaceForm({ ...replaceForm, driverId: e.target.value })}
                  className="rounded border bg-white px-2 py-1.5 text-sm"
                >
                  <option value="">Replacement Driver</option>
                  {drivers.filter((d) => d.active).map((d) => (
                    <option key={d.id} value={d.id}>
                      {d.loginId} - {d.fullName}
                    </option>
                  ))}
                </select>
                <input
                  type="time"
                  value={replaceForm.scheduledStartTime}
                  onChange={(e) =>
                    setReplaceForm({ ...replaceForm, scheduledStartTime: e.target.value })
                  }
                  className="rounded border bg-white px-2 py-1.5 text-sm"
                />
                <input
                  maxLength={160}
                  placeholder="Cancel / refund reason"
                  value={replaceForm.cancelReason}
                  onChange={(e) => setReplaceForm({ ...replaceForm, cancelReason: e.target.value })}
                  className="rounded border bg-white px-2 py-1.5 text-sm"
                />
              </div>
              <button className="rounded bg-amber-600 px-4 py-1.5 text-xs font-semibold text-white hover:bg-amber-700 cursor-pointer">
                Confirm Cancel &amp; Dispatch Replacement
              </button>
            </form>
          )}

          <div className="overflow-x-auto rounded-xl border bg-white">
            <table className="w-full text-left text-xs">
              <thead className="border-b bg-slate-50 uppercase text-slate-600">
                <tr>
                  <th className="p-2.5">Trip</th>
                  <th className="p-2.5">Date / Start</th>
                  <th className="p-2.5">Route / Dir</th>
                  <th className="p-2.5">Bus / Driver</th>
                  <th className="p-2.5">Boarded</th>
                  <th className="p-2.5">Status</th>
                  <th className="p-2.5">Actions</th>
                </tr>
              </thead>
              <tbody>
                {trips.map((t) => {
                  const canCancel =
                    t.status === 'SCHEDULED' || t.status === 'BOARDING' || t.status === 'IN_TRANSIT';
                  const canReplace = t.status !== 'COMPLETED';
                  return (
                    <tr key={t.id} className="border-b last:border-0 align-top">
                      <td className="p-2.5 font-mono">
                        <div>#{t.id}</div>
                        {t.replacement && (
                          <span className="mt-0.5 inline-block rounded bg-amber-100 px-1.5 py-0.5 font-sans text-[10px] font-bold text-amber-900">
                            REPLACEMENT{t.replacedTripId ? ` #${t.replacedTripId}` : ''}
                          </span>
                        )}
                      </td>
                      <td className="p-2.5">
                        {t.tripDate} {String(t.scheduledStartTime || '').slice(0, 5)}
                      </td>
                      <td className="p-2.5">
                        <div className="font-mono font-semibold">{t.routeCode}</div>
                        <span
                          className={`mt-0.5 inline-block rounded px-1.5 py-0.5 text-[10px] font-semibold ${directionBadge(
                            t.direction
                          )}`}
                        >
                          {t.direction}
                        </span>
                      </td>
                      <td className="p-2.5">
                        <div>{t.busNumber}</div>
                        <div className="text-slate-500">{t.driverName}</div>
                      </td>
                      <td className="p-2.5 font-semibold">
                        {t.boardedCount} / {t.busCapacity}
                      </td>
                      <td className="p-2.5">
                        <div className="font-semibold">{t.status}</div>
                        {t.incidentFlag !== 'NONE' && (
                          <span className="mt-0.5 inline-block rounded bg-red-100 px-1.5 py-0.5 text-[10px] font-semibold text-red-700">
                            {t.incidentFlag}
                          </span>
                        )}
                      </td>
                      <td className="p-2.5">
                        <div className="flex flex-wrap gap-1">
                          <button
                            type="button"
                            onClick={() => loadBoardings(t.id, '')}
                            className="rounded border px-2 py-1 hover:bg-slate-100 cursor-pointer"
                          >
                            Audit
                          </button>
                          {canCancel && (
                            <button
                              type="button"
                              onClick={() => handleCancelTrip(t)}
                              className="rounded border border-red-300 px-2 py-1 text-red-700 hover:bg-red-50 cursor-pointer"
                            >
                              Cancel
                            </button>
                          )}
                          {canReplace && (
                            <button
                              type="button"
                              onClick={() => openReplacePanel(t)}
                              className="rounded border border-amber-300 bg-amber-50 px-2 py-1 font-semibold text-amber-900 hover:bg-amber-100 cursor-pointer"
                            >
                              Replace
                            </button>
                          )}
                          {t.status === 'SCHEDULED' && (
                            <button
                              type="button"
                              onClick={() =>
                                confirmDelete(`trip #${t.id}`, () => adminApi.deleteTrip(t.id))
                              }
                              className="rounded border border-red-300 px-2 py-1 text-red-700 hover:bg-red-50 cursor-pointer"
                            >
                              Delete
                            </button>
                          )}
                        </div>
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>

          {auditData && (
            <div className="rounded-xl border bg-white p-4 space-y-2">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <h3 className="font-semibold text-sm">
                  Trip #{auditData.tripId} ({auditData.routeCode} · {auditData.direction}) — Active:{' '}
                  {auditData.activeBoarded}/{auditData.busCapacity} · Voided/Refunded:{' '}
                  {auditData.voidedCount} · Manual: {auditData.manualOverrideCount}
                </h3>
                <div className="flex gap-1.5 text-xs">
                  {['', 'QR_SCAN', 'MANUAL_ID_CHECK'].map((m) => (
                    <button
                      key={m || 'ALL'}
                      type="button"
                      onClick={() => loadBoardings(auditTripId, m)}
                      className={`rounded border px-2 py-1 cursor-pointer ${
                        auditMethod === m ? 'bg-slate-900 text-white' : 'bg-white'
                      }`}
                    >
                      {m || 'ALL'}
                    </button>
                  ))}
                </div>
              </div>
              {auditData.boardings.length === 0 ? (
                <p className="text-xs text-slate-500">No boarding logs recorded for this filter yet.</p>
              ) : (
                <ul className="space-y-1 text-xs">
                  {auditData.boardings.map((b) => (
                    <li
                      key={b.id}
                      className={`flex flex-wrap items-center justify-between gap-2 rounded px-2.5 py-1.5 ${
                        b.voided ? 'bg-red-50 text-red-900' : 'bg-slate-50'
                      }`}
                    >
                      <div>
                        <b>{b.studentLoginId}</b> ({b.studentName}) — {b.method}
                        {b.overrideReason ? ` — Reason: ${b.overrideReason}` : ''}
                        {b.voided ? ` — REFUNDED (${b.voidReason || 'Trip cancelled'})` : ''}
                      </div>
                      {b.voided && (
                        <span className="rounded bg-red-200 px-1.5 py-0.5 text-[10px] font-bold text-red-900">
                          VOIDED
                        </span>
                      )}
                    </li>
                  ))}
                </ul>
              )}
            </div>
          )}
        </div>
      )}

      {/* ANNOUNCEMENTS TAB */}
      {tab === 'notices' && (
        <div className="space-y-4">
          <form onSubmit={handleCreateAnnouncement} className="space-y-2 rounded-xl border bg-white p-4">
            <h2 className="font-semibold">Post Announcement</h2>
            <div className="grid gap-2 sm:grid-cols-3">
              <input
                required
                placeholder="Title"
                value={announcementForm.title}
                onChange={(e) => setAnnouncementForm({ ...announcementForm, title: e.target.value })}
                className="rounded border px-2.5 py-1.5 text-sm"
              />
              <select
                value={announcementForm.routeId}
                onChange={(e) => setAnnouncementForm({ ...announcementForm, routeId: e.target.value })}
                className="rounded border px-2.5 py-1.5 text-sm"
              >
                <option value="">All Routes (Global)</option>
                {routes.map((r) => (
                  <option key={r.id} value={r.id}>
                    {r.routeCode} ({r.direction})
                  </option>
                ))}
              </select>
              <select
                value={announcementForm.priority}
                onChange={(e) => setAnnouncementForm({ ...announcementForm, priority: e.target.value })}
                className="rounded border px-2.5 py-1.5 text-sm"
              >
                <option value="NORMAL">NORMAL</option>
                <option value="URGENT">URGENT</option>
              </select>
            </div>
            <textarea
              required
              rows={2}
              placeholder="Announcement details..."
              value={announcementForm.body}
              onChange={(e) => setAnnouncementForm({ ...announcementForm, body: e.target.value })}
              className="w-full rounded border px-2.5 py-1.5 text-sm"
            />
            <button className="rounded bg-indigo-600 px-3 py-1.5 text-sm font-medium text-white cursor-pointer">
              Publish Notice
            </button>
          </form>

          <div className="space-y-2">
            {announcements.map((a) => (
              <div key={a.id} className="flex items-start justify-between gap-3 rounded-xl border bg-white p-3.5">
                <div className="space-y-0.5 text-sm">
                  <div className="flex items-center gap-2">
                    <span
                      className={`rounded px-1.5 py-0.5 text-xs font-semibold ${
                        a.priority === 'URGENT' ? 'bg-red-100 text-red-700' : 'bg-slate-100 text-slate-700'
                      }`}
                    >
                      {a.priority}
                    </span>
                    <span className="font-semibold">{a.title}</span>
                    <span className="text-xs text-slate-500">({a.routeCode || 'GLOBAL'})</span>
                  </div>
                  <p className="text-slate-600">{a.body}</p>
                </div>
                <button
                  type="button"
                  onClick={() =>
                    runAction(() => adminApi.deleteAnnouncement(a.id), 'Announcement deleted.')
                  }
                  className="text-xs text-red-600 hover:underline cursor-pointer"
                >
                  Delete
                </button>
              </div>
            ))}
          </div>
        </div>
      )}
    </div>
  );
}