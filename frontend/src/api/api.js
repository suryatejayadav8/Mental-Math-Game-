/**
 * Centralized API service connecting the React frontend to the Spring Boot REST API.
 * Uses VITE_API_BASE_URL when provided, falling back to localhost:8082 in development
 * and the Railway production backend URL in production builds.
 */
const DEFAULT_API_URL = import.meta.env.PROD
  ? 'https://mental-math-backend-production.up.railway.app'
  : 'http://localhost:8082';

const BASE_URL = (import.meta.env.VITE_API_BASE_URL || DEFAULT_API_URL).replace(/\/+$/, '');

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
