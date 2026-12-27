import apiClient from '../../api/client';

export const adminApi = {
  // Master Stops
  listMasterStops: async (params = {}) => {
    const { data } = await apiClient.get('/api/admin/stops', { params });
    return data;
  },
  createMasterStop: async (payload) => {
    const { data } = await apiClient.post('/api/admin/stops', payload);
    return data;
  },
  updateMasterStop: async (id, payload) => {
    const { data } = await apiClient.patch(`/api/admin/stops/${id}`, payload);
    return data;
  },
  deleteMasterStop: async (id) => {
    const { data } = await apiClient.delete(`/api/admin/stops/${id}`);
    return data;
  },

  // Students
  listStudents: async (params = {}) => {
    const { data } = await apiClient.get('/api/admin/students', { params });
    return data;
  },
  createStudent: async (payload) => {
    const { data } = await apiClient.post('/api/admin/students', payload);
    return data;
  },
  updateStudent: async (id, payload) => {
    const { data } = await apiClient.patch(`/api/admin/students/${id}`, payload);
    return data;
  },
  importStudentsCsv: async (file, defaultPassword) => {
    const formData = new FormData();
    formData.append('file', file);
    const params = defaultPassword ? { defaultPassword } : {};
    const { data } = await apiClient.post('/api/admin/students/import-csv', formData, {
      params,
      headers: { 'Content-Type': 'multipart/form-data' },
    });
    return data;
  },
  deleteStudent: async (id) => {
    const { data } = await apiClient.delete(`/api/admin/students/${id}`);
    return data;
  },

  // Drivers
  listDrivers: async (params = {}) => {
    const { data } = await apiClient.get('/api/admin/drivers', { params });
    return data;
  },
  createDriver: async (payload) => {
    const { data } = await apiClient.post('/api/admin/drivers', payload);
    return data;
  },
  updateDriver: async (id, payload) => {
    const { data } = await apiClient.patch(`/api/admin/drivers/${id}`, payload);
    return data;
  },
  importDriversCsv: async (file, defaultPassword) => {
    const formData = new FormData();
    formData.append('file', file);
    const params = defaultPassword ? { defaultPassword } : {};
    const { data } = await apiClient.post('/api/admin/drivers/import-csv', formData, {
      params,
      headers: { 'Content-Type': 'multipart/form-data' },
    });
    return data;
  },
  deleteDriver: async (id) => {
    const { data } = await apiClient.delete(`/api/admin/drivers/${id}`);
    return data;
  },

  // Buses
  listBuses: async () => {
    const { data } = await apiClient.get('/api/admin/buses');
    return data;
  },
  createBus: async (payload) => {
    const { data } = await apiClient.post('/api/admin/buses', payload);
    return data;
  },
  updateBus: async (id, payload) => {
    const { data } = await apiClient.patch(`/api/admin/buses/${id}`, payload);
    return data;
  },
  deleteBus: async (id) => {
    const { data } = await apiClient.delete(`/api/admin/buses/${id}`);
    return data;
  },

  // Directional Routes & Route Stops
  listRoutes: async () => {
    const { data } = await apiClient.get('/api/admin/routes');
    return data;
  },
  createRoute: async (payload) => {
    const { data } = await apiClient.post('/api/admin/routes', payload);
    return data;
  },
  updateRoute: async (id, payload) => {
    const { data } = await apiClient.patch(`/api/admin/routes/${id}`, payload);
    return data;
  },
  addStopToRoute: async (routeId, payload) => {
    const { data } = await apiClient.post(`/api/admin/routes/${routeId}/stops`, payload);
    return data;
  },
  deleteStopFromRoute: async (routeId, routeStopId) => {
    const { data } = await apiClient.delete(`/api/admin/routes/${routeId}/stops/${routeStopId}`);
    return data;
  },
  deleteRoute: async (id) => {
    const { data } = await apiClient.delete(`/api/admin/routes/${id}`);
    return data;
  },

  // Trips, Cancel/Replace & Boarding Audit
  listTrips: async (date) => {
    const params = date ? { date } : {};
    const { data } = await apiClient.get('/api/admin/trips', { params });
    return data;
  },
  createTrip: async (payload) => {
    const { data } = await apiClient.post('/api/admin/trips', payload);
    return data;
  },
  cancelTrip: async (tripId, reason) => {
    const { data } = await apiClient.post(`/api/admin/trips/${tripId}/cancel`, {
      reason: reason || null,
    });
    return data;
  },
  replaceTrip: async (tripId, payload) => {
    const { data } = await apiClient.post(`/api/admin/trips/${tripId}/replace`, payload);
    return data;
  },
  listTripBoardings: async (tripId, method) => {
    const params = method ? { method } : {};
    const { data } = await apiClient.get(`/api/admin/trips/${tripId}/boardings`, { params });
    return data;
  },
  deleteTrip: async (tripId) => {
    const { data } = await apiClient.delete(`/api/admin/trips/${tripId}`);
    return data;
  },

  // Announcements
  listAnnouncements: async () => {
    const { data } = await apiClient.get('/api/admin/announcements');
    return data;
  },
  createAnnouncement: async (payload) => {
    const { data } = await apiClient.post('/api/admin/announcements', payload);
    return data;
  },
  deleteAnnouncement: async (id) => {
    const { data } = await apiClient.delete(`/api/admin/announcements/${id}`);
    return data;
  },

  // Student Home
  getStudentHome: async () => {
    const { data } = await apiClient.get('/api/student/home');
    return data;
  },
};