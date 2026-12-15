import { useCallback, useState } from 'react';
import type { Session } from './api';
import AuthPage from './components/AuthPage';
import ChatPage from './components/ChatPage';

const STORAGE_KEY = 'session';

function loadSession(): Session | null {
  try {
    return JSON.parse(localStorage.getItem(STORAGE_KEY) ?? 'null');
  } catch {
    return null;
  }
}

export default function App() {
  // kept in localStorage, so a page reload stays logged in
  const [session, setSession] = useState<Session | null>(loadSession);

  const startSession = useCallback((newSession: Session) => {
    localStorage.setItem(STORAGE_KEY, JSON.stringify(newSession));
    setSession(newSession);
  }, []);

  const endSession = useCallback(() => {
    localStorage.removeItem(STORAGE_KEY);
    setSession(null);
  }, []);

  return session
    ? <ChatPage key={session.token} session={session} onSessionEnd={endSession} />
    : <AuthPage onLogin={startSession} />;
}
