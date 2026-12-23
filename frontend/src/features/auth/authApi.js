import apiClient from '../../api/client';

export const authApi = {
  initiateLogin: async (loginId, password) => {
    const { data } = await apiClient.post('/api/auth/login/initiate', { loginId, password });
    return data; // { message }
  },

  verifyLoginOtp: async (loginId, otp) => {
    const { data } = await apiClient.post('/api/auth/login/verify-otp', { loginId, otp });
    return data; // { token, user }
  },

  forgotPassword: async (loginId) => {
    const { data } = await apiClient.post('/api/auth/password/forgot', { loginId });
    return data; // { message }
  },

  resetPassword: async (loginId, otp, newPassword) => {
    const { data } = await apiClient.post('/api/auth/password/reset', {
      loginId,
      otp,
      newPassword,
    });
    return data; // { message }
  },

  requestPasswordChange: async () => {
    const { data } = await apiClient.post('/api/auth/password/change-request');
    return data; // { message }
  },

  confirmPasswordChange: async (otp, newPassword) => {
    const { data } = await apiClient.post('/api/auth/password/change-confirm', {
      otp,
      newPassword,
    });
    return data; // { message }
  },

  getMe: async () => {
    const { data } = await apiClient.get('/api/auth/me');
    return data; // UserProfileResponse
  },
};