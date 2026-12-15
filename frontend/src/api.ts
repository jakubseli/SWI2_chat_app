import axios from 'axios';
import { API_URL } from './config';

/** What login returns; the token goes into the Authorization header of every later call. */
export interface Session {
  userId: string;
  username: string;
  token: string;
  guest: boolean;
}

/** A group room, or a direct chat (then `name` is the other person). */
export interface Room {
  roomId: number;
  name: string;
  direct: boolean;
}

export interface ChatMessage {
  messageId: number;
  roomId: number;
  senderName: string;
  senderGuest: boolean;
  content: string;
  date: string;
}

export interface User {
  userId: string;
  username: string;
}

export const MAX_MESSAGE_LENGTH = 2000; // same as Message.MAX_CONTENT_LENGTH on the server
export const PUBLIC_ROOM_NAME = 'Public';

export const http = axios.create({ baseURL: API_URL });

/** The server explains refusals in plain text; this turns any failed call into a sentence to show. */
export function errorText(error: unknown): string {
  if (axios.isAxiosError(error)) {
    if (!error.response) return 'Cannot reach the server. Is the backend running?';
    const body = error.response.data;
    return typeof body === 'string' && body ? body : `Request failed (${error.response.status})`;
  }
  return 'Something went wrong';
}

export const authApi = {
  login: (username: string, password: string) =>
    http.post<Session>('/api/auth/login', { username, password }).then(r => r.data),
  register: (username: string, password: string) =>
    http.post<string>('/api/auth/register', { username, password }),
  guest: (nickname: string) =>
    http.post<Session>('/api/auth/guest', { nickname }).then(r => r.data),
};

/** Calls made as the logged-in user. */
export function chatApi(session: Session) {
  const config = { headers: { Authorization: session.token } };
  return {
    logout: () => http.post('/api/auth/logout', null, config),
    myRooms: () => http.get<Room[]>('/api/rooms', config).then(r => r.data),
    allRooms: () => http.get<Room[]>('/api/rooms/all', config).then(r => r.data),
    createRoom: (name: string) => http.post<Room>('/api/rooms', { name }, config).then(r => r.data),
    joinRoom: (roomId: number) => http.post<Room>(`/api/rooms/${roomId}/join`, null, config).then(r => r.data),
    leaveRoom: (roomId: number) => http.post(`/api/rooms/${roomId}/leave`, null, config),
    openDirectChat: (username: string) =>
      http.post<Room>('/api/rooms/direct', { username }, config).then(r => r.data),
    users: () => http.get<User[]>('/api/users', config).then(r => r.data),
    history: (roomId: number) => http.get<ChatMessage[]>(`/api/rooms/${roomId}/messages`, config).then(r => r.data),
    /** Takes the messages waiting in this user's RabbitMQ queue. */
    pickup: () => http.get<ChatMessage[]>('/api/queue', config).then(r => r.data),
  };
}

export type ChatApi = ReturnType<typeof chatApi>;
