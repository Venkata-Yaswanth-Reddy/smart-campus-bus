import apiClient from '../../api/client';

export const trackingApi = {
  getDriverTripTracking: async (tripId) => {
    const { data } = await apiClient.get(`/api/driver/trips/${tripId}/tracking`);
    return data;
  },
  sendGpsPing: async (tripId, lat, lng) => {
    const { data } = await apiClient.post(`/api/driver/trips/${tripId}/gps-ping`, { lat, lng });
    return data;
  },
  markStopReached: async (tripId, stopId) => {
    const { data } = await apiClient.post(`/api/driver/trips/${tripId}/stops/${stopId}/reach`);
    return data;
  },
  updateIncident: async (tripId, incidentFlag, incidentNote) => {
    const { data } = await apiClient.patch(`/api/driver/trips/${tripId}/incident`, {
      incidentFlag,
      incidentNote: incidentNote || null,
    });
    return data;
  },
  getStudentLiveTracking: async () => {
    const { data } = await apiClient.get('/api/student/tracking/live');
    return data;
  },
  searchStudentRoutes: async (q) => {
    const params = q && q.trim() ? { q: q.trim() } : {};
    const { data } = await apiClient.get('/api/student/tracking/search', { params });
    return data;
  },
  getAdminLiveTrips: async () => {
    const { data } = await apiClient.get('/api/admin/tracking/live');
    return data;
  },
};