import { useEffect, useState } from 'react';
import { getApiErrorMessage } from '../../api/client';
import { adminApi } from './adminApi';

const TABS = ['students', 'drivers', 'buses', 'routes', 'trips', 'notices'];

function getTodayIso() {
  const d = new Date();
  const y = d.getFullYear();
  const m = String(d.getMonth() + 1).padStart(2, '0');
  const day = String(d.getDate()).padStart(2, '0');
  return `${y}-${m}-${day}`;
}

function fetchAdminSnapshot() {
  return Promise.all([
    adminApi.listStudents(),
    adminApi.listDrivers(),
    adminApi.listBuses(),
    adminApi.listRoutes(),
    adminApi.listTrips(),
    adminApi.listAnnouncements(),
  ]);
}

export default function AdminDashboardPage() {
  const [tab, setTab] = useState('students');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [notice, setNotice] = useState('');

  const [students, setStudents] = useState([]);
  const [drivers, setDrivers] = useState([]);
  const [buses, setBuses] = useState([]);
  const [routes, setRoutes] = useState([]);
  const [trips, setTrips] = useState([]);
  const [announcements, setAnnouncements] = useState([]);

  // Forms
  const [studentForm, setStudentForm] = useState({
    loginId: '',
    fullName: '',
    email: '',
    password: '',
    routeId: '',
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

  const [busForm, setBusForm] = useState({
    busNumber: '',
    capacity: '45',
    status: 'ACTIVE',
  });

  const [routeForm, setRouteForm] = useState({ routeCode: '', routeName: '' });
  const [stopForm, setStopForm] = useState({
    routeId: '',
    stopName: '',
    stopOrder: '1',
    latitude: '16.5062',
    longitude: '80.6480',
    geofenceRadiusM: '150',
    scheduledOffsetMin: '0',
  });

  const [tripForm, setTripForm] = useState({
    routeId: '',
    busId: '',
    driverId: '',
    tripDate: getTodayIso(),
    scheduledStartTime: '07:30',
  });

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
      const [st, dr, bu, rt, tr, an] = await fetchAdminSnapshot();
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
      .then(([st, dr, bu, rt, tr, an]) => {
        if (!active) return;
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
      await fn();
      if (successMsg) setNotice(successMsg);
      await loadAll();
    } catch (err) {
      setError(getApiErrorMessage(err, 'Action failed.'));
    }
  };

  const selectedRouteForStudent = routes.find((r) => String(r.id) === studentForm.routeId);

  const handleCreateStudent = (e) => {
    e.preventDefault();
    runAction(async () => {
      await adminApi.createStudent({
        loginId: studentForm.loginId,
        fullName: studentForm.fullName,
        email: studentForm.email,
        password: studentForm.password || null,
        routeId: studentForm.routeId ? Number(studentForm.routeId) : null,
        stopId: studentForm.stopId ? Number(studentForm.stopId) : null,
      });
      setStudentForm({ loginId: '', fullName: '', email: '', password: '', routeId: '', stopId: '' });
    }, 'Student created.');
  };

  const handleCsvUpload = (e) => {
    e.preventDefault();
    if (!csvFile) {
      setError('Select a CSV file first.');
      return;
    }
    runAction(async () => {
      const res = await adminApi.importStudentsCsv(csvFile);
      setCsvResult(res);
      setCsvFile(null);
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
        active: true,
        stops: [],
      });
      setRouteForm({ routeCode: '', routeName: '' });
    }, 'Route created.');
  };

  const handleAddStop = (e) => {
    e.preventDefault();
    if (!stopForm.routeId) {
      setError('Select a route for the new stop.');
      return;
    }
    runAction(async () => {
      await adminApi.addStop(Number(stopForm.routeId), {
        stopName: stopForm.stopName,
        stopOrder: Number(stopForm.stopOrder),
        latitude: Number(stopForm.latitude),
        longitude: Number(stopForm.longitude),
        geofenceRadiusM: Number(stopForm.geofenceRadiusM || 150),
        scheduledOffsetMin: Number(stopForm.scheduledOffsetMin || 0),
      });
      setStopForm((prev) => ({
        ...prev,
        stopName: '',
        stopOrder: String(Number(prev.stopOrder) + 1),
      }));
    }, 'Stop added.');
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
        <h1 className="text-xl font-bold text-slate-900">Admin Testing Console</h1>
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

      {/* STUDENTS TAB */}
      {tab === 'students' && (
        <div className="space-y-4">
          <div className="grid gap-4 md:grid-cols-2">
            <form onSubmit={handleCreateStudent} className="space-y-2 rounded-xl border bg-white p-4">
              <h2 className="font-semibold">Add Student</h2>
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
                value={studentForm.routeId}
                onChange={(e) => setStudentForm({ ...studentForm, routeId: e.target.value, stopId: '' })}
                className="w-full rounded border px-2.5 py-1.5 text-sm"
              >
                <option value="">No Route</option>
                {routes.map((r) => (
                  <option key={r.id} value={r.id}>
                    {r.routeCode} — {r.routeName}
                  </option>
                ))}
              </select>
              <select
                value={studentForm.stopId}
                onChange={(e) => setStudentForm({ ...studentForm, stopId: e.target.value })}
                disabled={!selectedRouteForStudent}
                className="w-full rounded border px-2.5 py-1.5 text-sm disabled:bg-slate-100"
              >
                <option value="">No Stop</option>
                {(selectedRouteForStudent?.stops || []).map((s) => (
                  <option key={s.id} value={s.id}>
                    #{s.stopOrder} {s.stopName}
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
                Header: <code>login_id,full_name,email,route_code,stop_order</code>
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
                    Skipped: <b>{csvResult.skippedCount}</b> (Default password: <code>{csvResult.defaultPassword}</code>)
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
                  <th className="p-2.5">Route / Stop</th>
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
                      {s.routeCode || '—'} {s.stopName ? `/ #${s.stopOrder} ${s.stopName}` : ''}
                    </td>
                    <td className="p-2.5">{s.active ? 'ACTIVE' : 'INACTIVE'}</td>
                    <td className="p-2.5">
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
          <form onSubmit={handleCreateDriver} className="grid gap-2 rounded-xl border bg-white p-4 sm:grid-cols-5">
            <input
              required
              placeholder="Driver ID (DRV002)"
              value={driverForm.loginId}
              onChange={(e) => setDriverForm({ ...driverForm, loginId: e.target.value })}
              className="rounded border px-2.5 py-1.5 text-sm"
            />
            <input
              required
              placeholder="Full Name"
              value={driverForm.fullName}
              onChange={(e) => setDriverForm({ ...driverForm, fullName: e.target.value })}
              className="rounded border px-2.5 py-1.5 text-sm"
            />
            <input
              required
              type="email"
              placeholder="Email"
              value={driverForm.email}
              onChange={(e) => setDriverForm({ ...driverForm, email: e.target.value })}
              className="rounded border px-2.5 py-1.5 text-sm"
            />
            <input
              type="password"
              placeholder="Password (blank=Pass@123)"
              value={driverForm.password}
              onChange={(e) => setDriverForm({ ...driverForm, password: e.target.value })}
              className="rounded border px-2.5 py-1.5 text-sm"
            />
            <button className="rounded bg-indigo-600 px-3 py-1.5 text-sm font-medium text-white cursor-pointer">
              Add Driver
            </button>
          </form>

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
              <h2 className="font-semibold">Create Route</h2>
              <input
                required
                placeholder="Route Code (e.g. GNT-01-AM)"
                value={routeForm.routeCode}
                onChange={(e) => setRouteForm({ ...routeForm, routeCode: e.target.value })}
                className="w-full rounded border px-2.5 py-1.5 text-sm"
              />
              <input
                required
                placeholder="Route Name"
                value={routeForm.routeName}
                onChange={(e) => setRouteForm({ ...routeForm, routeName: e.target.value })}
                className="w-full rounded border px-2.5 py-1.5 text-sm"
              />
              <button className="rounded bg-indigo-600 px-3 py-1.5 text-sm font-medium text-white cursor-pointer">
                Create Route
              </button>
            </form>

            <form onSubmit={handleAddStop} className="space-y-2 rounded-xl border bg-white p-4">
              <h2 className="font-semibold">Add Stop to Route</h2>
              <select
                required
                value={stopForm.routeId}
                onChange={(e) => setStopForm({ ...stopForm, routeId: e.target.value })}
                className="w-full rounded border px-2.5 py-1.5 text-sm"
              >
                <option value="">Select Route</option>
                {routes.map((r) => (
                  <option key={r.id} value={r.id}>
                    {r.routeCode} — {r.routeName}
                  </option>
                ))}
              </select>
              <div className="grid grid-cols-2 gap-2">
                <input
                  required
                  placeholder="Stop Name"
                  value={stopForm.stopName}
                  onChange={(e) => setStopForm({ ...stopForm, stopName: e.target.value })}
                  className="rounded border px-2.5 py-1.5 text-sm"
                />
                <input
                  required
                  type="number"
                  min={1}
                  placeholder="Order"
                  value={stopForm.stopOrder}
                  onChange={(e) => setStopForm({ ...stopForm, stopOrder: e.target.value })}
                  className="rounded border px-2.5 py-1.5 text-sm"
                />
                <input
                  required
                  type="number"
                  step="any"
                  placeholder="Latitude"
                  value={stopForm.latitude}
                  onChange={(e) => setStopForm({ ...stopForm, latitude: e.target.value })}
                  className="rounded border px-2.5 py-1.5 text-sm"
                />
                <input
                  required
                  type="number"
                  step="any"
                  placeholder="Longitude"
                  value={stopForm.longitude}
                  onChange={(e) => setStopForm({ ...stopForm, longitude: e.target.value })}
                  className="rounded border px-2.5 py-1.5 text-sm"
                />
                <input
                  required
                  type="number"
                  min={10}
                  placeholder="Geofence (m)"
                  value={stopForm.geofenceRadiusM}
                  onChange={(e) => setStopForm({ ...stopForm, geofenceRadiusM: e.target.value })}
                  className="rounded border px-2.5 py-1.5 text-sm"
                />
                <input
                  required
                  type="number"
                  min={0}
                  placeholder="Offset (min)"
                  value={stopForm.scheduledOffsetMin}
                  onChange={(e) => setStopForm({ ...stopForm, scheduledOffsetMin: e.target.value })}
                  className="rounded border px-2.5 py-1.5 text-sm"
                />
              </div>
              <button className="rounded bg-slate-900 px-3 py-1.5 text-sm font-medium text-white cursor-pointer">
                Add Stop
              </button>
            </form>
          </div>

          <div className="space-y-3">
            {routes.map((r) => (
              <div key={r.id} className="rounded-xl border bg-white p-4">
                <div className="flex items-center justify-between">
                  <div>
                    <span className="font-mono font-bold">{r.routeCode}</span> — {r.routeName}{' '}
                    <span className="text-xs text-slate-500">({r.active ? 'ACTIVE' : 'INACTIVE'})</span>
                  </div>
                  <button
                    type="button"
                    onClick={() =>
                      runAction(() => adminApi.updateRoute(r.id, { active: !r.active }), 'Route updated.')
                    }
                    className="rounded border px-2 py-1 text-xs hover:bg-slate-100 cursor-pointer"
                  >
                    {r.active ? 'Deactivate' : 'Activate'}
                  </button>
                </div>
                <ul className="mt-2 space-y-1 text-xs text-slate-700">
                  {r.stops.length === 0 && <li className="text-slate-400">No stops yet.</li>}
                  {r.stops.map((s) => (
                    <li key={s.id} className="flex items-center justify-between rounded bg-slate-50 px-2.5 py-1.5">
                      <span>
                        #{s.stopOrder} <b>{s.stopName}</b> ({s.latitude}, {s.longitude}) · +{s.scheduledOffsetMin}m ·
                        {s.geofenceRadiusM}m radius
                      </span>
                      <button
                        type="button"
                        onClick={() =>
                          runAction(() => adminApi.deleteStop(r.id, s.id), 'Stop deleted.')
                        }
                        className="text-red-600 hover:underline cursor-pointer"
                      >
                        Delete
                      </button>
                    </li>
                  ))}
                </ul>
              </div>
            ))}
          </div>
        </div>
      )}

      {/* TRIPS & BOARDING AUDIT TAB */}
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
                <option key={r.id} value={r.id}>{r.routeCode}</option>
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
                <option key={b.id} value={b.id}>{b.busNumber}</option>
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
                <option key={d.id} value={d.id}>{d.loginId} — {d.fullName}</option>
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

          <div className="overflow-x-auto rounded-xl border bg-white">
            <table className="w-full text-left text-sm">
              <thead className="border-b bg-slate-50 text-xs uppercase text-slate-600">
                <tr>
                  <th className="p-2.5">ID</th>
                  <th className="p-2.5">Date / Start</th>
                  <th className="p-2.5">Route</th>
                  <th className="p-2.5">Bus / Driver</th>
                  <th className="p-2.5">Status</th>
                  <th className="p-2.5">Audit</th>
                </tr>
              </thead>
              <tbody>
                {trips.map((t) => (
                  <tr key={t.id} className="border-b last:border-0">
                    <td className="p-2.5 font-mono">#{t.id}</td>
                    <td className="p-2.5">{t.tripDate} {t.scheduledStartTime}</td>
                    <td className="p-2.5 font-mono">{t.routeCode}</td>
                    <td className="p-2.5">{t.busNumber} / {t.driverName}</td>
                    <td className="p-2.5">{t.status}</td>
                    <td className="p-2.5">
                      <button
                        type="button"
                        onClick={() => loadBoardings(t.id, '')}
                        className="rounded border px-2 py-1 text-xs hover:bg-slate-100 cursor-pointer"
                      >
                        View Boardings
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>

          {auditData && (
            <div className="rounded-xl border bg-white p-4 space-y-2">
              <div className="flex flex-wrap items-center justify-between gap-2">
                <h3 className="font-semibold text-sm">
                  Trip #{auditData.tripId} ({auditData.routeCode}) — Boarded: {auditData.totalBoarded}/
                  {auditData.busCapacity} (Manual overrides: {auditData.manualOverrideCount})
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
                    <li key={b.id} className="rounded bg-slate-50 px-2.5 py-1.5">
                      <b>{b.studentLoginId}</b> ({b.studentName}) — {b.method}
                      {b.overrideReason ? ` — Reason: ${b.overrideReason}` : ''}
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
                  <option key={r.id} value={r.id}>{r.routeCode}</option>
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