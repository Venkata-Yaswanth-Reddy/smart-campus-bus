import apiClient from '../../api/client';

export const adminApi = {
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

  // Routes & Stops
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
  addStop: async (routeId, payload) => {
    const { data } = await apiClient.post(`/api/admin/routes/${routeId}/stops`, payload);
    return data;
  },
  deleteStop: async (routeId, stopId) => {
    const { data } = await apiClient.delete(`/api/admin/routes/${routeId}/stops/${stopId}`);
    return data;
  },

  // Trips & Boarding Audit
  listTrips: async (date) => {
    const params = date ? { date } : {};
    const { data } = await apiClient.get('/api/admin/trips', { params });
    return data;
  },
  createTrip: async (payload) => {
    const { data } = await apiClient.post('/api/admin/trips', payload);
    return data;
  },
  listTripBoardings: async (tripId, method) => {
    const params = method ? { method } : {};
    const { data } = await apiClient.get(`/api/admin/trips/${tripId}/boardings`, { params });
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