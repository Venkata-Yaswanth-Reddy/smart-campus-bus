import apiClient from '../../api/client';

export const boardingApi = {
  getDriverTodayTrips: async () => {
    const { data } = await apiClient.get('/api/driver/trips/today');
    return data;
  },
  updateTripState: async (tripId, status) => {
    const { data } = await apiClient.patch(`/api/driver/trips/${tripId}/state`, { status });
    return data;
  },
  getQrToken: async (tripId) => {
    const { data } = await apiClient.get(`/api/driver/trips/${tripId}/qr-token`);
    return data;
  },
  getBoardingFeed: async (tripId) => {
    const { data } = await apiClient.get(`/api/driver/trips/${tripId}/boarding-feed`);
    return data;
  },
  lookupStudent: async (tripId, regNo) => {
    const { data } = await apiClient.get(`/api/driver/trips/${tripId}/lookup`, {
      params: { regNo },
    });
    return data;
  },
  manualBoard: async (tripId, studentId, overrideReason) => {
    const { data } = await apiClient.post(`/api/driver/trips/${tripId}/manual-board`, {
      studentId,
      overrideReason,
    });
    return data;
  },
  scanQr: async (qrPayload) => {
    const { data } = await apiClient.post('/api/student/board/scan', { qrPayload });
    return data;
  },
};