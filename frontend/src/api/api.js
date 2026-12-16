/**
 * Centralized API service connecting the React frontend to the Spring Boot REST API.
 * Uses VITE_API_BASE_URL when configured to a real backend URL, falling back to
 * http://localhost:8082 in development and the Railway backend URL in production builds.
 */
const PRODUCTION_BACKEND_URL = 'https://mental-math-backend-production.up.railway.app';
const LOCAL_BACKEND_URL = 'http://localhost:8082';

function resolveBaseUrl() {
  const configured = (import.meta.env.VITE_API_BASE_URL || '').trim().replace(/\/+$/, '');
  if (import.meta.env.PROD) {
    const isInvalidProdUrl =
      !configured ||
      configured.includes('your-backend.onrender.com') ||
      configured.includes('your-app.onrender.com') ||
      /^https?:\/\/(localhost|127\.0\.0\.1)(:\d+)?$/i.test(configured);
    return isInvalidProdUrl ? PRODUCTION_BACKEND_URL : configured;
  }
  return configured || LOCAL_BACKEND_URL;
}

const BASE_URL = resolveBaseUrl();

async function handleResponse(response) {
  const contentType = response.headers.get('content-type');
  const isJson = contentType && contentType.includes('application/json');
  const data = isJson ? await response.json() : await response.text();

  if (!response.ok) {
    const errorMsg = (data && data.message) || response.statusText || 'Request failed';
    throw new Error(errorMsg);
  }
  return data;
}

export const api = {
  // Health Check
  async checkHealth() {
    const res = await fetch(`${BASE_URL}/api/health`);
    return handleResponse(res);
  },

  // Authentication
  auth: {
    async register(playerName, password) {
      const res = await fetch(`${BASE_URL}/api/auth/register`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ playerName, password: password || undefined }),
      });
      return handleResponse(res);
    },

    async login(playerName, password) {
      const res = await fetch(`${BASE_URL}/api/auth/login`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ playerName, password: password || undefined }),
      });
      return handleResponse(res);
    },

    async getPlayer(playerId) {
      const res = await fetch(`${BASE_URL}/api/players/${playerId}`);
      return handleResponse(res);
    },
  },

  // Game Engine & Scoring
  game: {
    async getQuestion(difficulty = 'EASY') {
      const res = await fetch(`${BASE_URL}/api/game/question?difficulty=${encodeURIComponent(difficulty)}`);
      return handleResponse(res);
    },

    async getQuestions(difficulty = 'EASY', count = 10) {
      const res = await fetch(
        `${BASE_URL}/api/game/questions?difficulty=${encodeURIComponent(difficulty)}&count=${encodeURIComponent(count)}`
      );
      return handleResponse(res);
    },

    async submitScore(payload) {
      const res = await fetch(`${BASE_URL}/api/game/submit`, {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify(payload),
      });
      return handleResponse(res);
    },

    async submitGame(payload) {
      return this.submitScore(payload);
    },
  },

  // Leaderboard & Player History
  scores: {
    async getLeaderboard(limit = 10) {
      const res = await fetch(`${BASE_URL}/api/leaderboard?limit=${encodeURIComponent(limit)}`);
      return handleResponse(res);
    },

    async getPlayerScores(playerId) {
      const res = await fetch(`${BASE_URL}/api/scores/${encodeURIComponent(playerId)}`);
      return handleResponse(res);
    },

    async getPlayerHistory(playerId) {
      return this.getPlayerScores(playerId);
    },
  },
};
