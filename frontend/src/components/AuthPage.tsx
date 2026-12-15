import { useState, type FormEvent } from 'react';
import { Alert, Box, Button, Paper, Stack, Tab, Tabs, TextField, Typography } from '@mui/material';
import ForumIcon from '@mui/icons-material/Forum';
import { authApi, errorText, type Session } from '../api';

type Mode = 'login' | 'signup' | 'guest';

export default function AuthPage({ onLogin }: { onLogin: (session: Session) => void }) {
  const [mode, setMode] = useState<Mode>('login');
  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [repeated, setRepeated] = useState('');
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);

  function switchMode(next: Mode) {
    setMode(next);
    setError('');
  }

  function problem(): string {
    if (!username.trim()) return mode === 'guest' ? 'Choose a nickname' : 'Enter your username';
    if (mode === 'guest') return '';
    if (!password) return 'Enter your password';
    if (mode === 'signup' && password !== repeated) return 'The passwords do not match';
    return '';
  }

  async function submit(e: FormEvent) {
    e.preventDefault();
    const found = problem();
    setError(found);
    if (found) return;

    setBusy(true);
    const name = username.trim();
    try {
      if (mode === 'guest') {
        onLogin(await authApi.guest(name));
      } else {
        if (mode === 'signup') await authApi.register(name, password);
        onLogin(await authApi.login(name, password));
      }
    } catch (err) {
      setError(errorText(err));
      setBusy(false);
    }
  }

  return (
    <Box sx={{ minHeight: '100%', display: 'grid', placeItems: 'center', p: 2 }}>
      <Paper elevation={6} sx={{ width: '100%', maxWidth: 400, p: 4 }}>
        <Stack direction="row" spacing={1.5} sx={{ alignItems: 'center', mb: 1 }}>
          <ForumIcon color="primary" fontSize="large" />
          <Typography variant="h5" sx={{ fontWeight: 700 }}>Chat</Typography>
        </Stack>
        <Typography color="text.secondary" sx={{ mb: 2 }}>
          Talk in rooms or privately, on the web and on the desktop.
        </Typography>

        <Tabs value={mode} onChange={(_, next) => switchMode(next)} variant="fullWidth" sx={{ mb: 3 }}>
          <Tab value="login" label="Log in" />
          <Tab value="signup" label="Sign up" />
          <Tab value="guest" label="Guest" />
        </Tabs>

        <Stack component="form" spacing={2} onSubmit={submit} noValidate>
          <TextField
            label={mode === 'guest' ? 'Nickname' : 'Username'}
            value={username}
            onChange={e => setUsername(e.target.value)}
            autoFocus
            autoComplete="username"
            slotProps={{ htmlInput: { maxLength: mode === 'guest' ? 30 : 50 } }}
          />
          {mode !== 'guest' && (
            <TextField
              label="Password"
              type="password"
              value={password}
              onChange={e => setPassword(e.target.value)}
              autoComplete={mode === 'signup' ? 'new-password' : 'current-password'}
              slotProps={{ htmlInput: { maxLength: 72 } }}
            />
          )}
          {mode === 'signup' && (
            <TextField
              label="Repeat password"
              type="password"
              value={repeated}
              onChange={e => setRepeated(e.target.value)}
              autoComplete="new-password"
            />
          )}
          {mode === 'guest' && (
            <Typography variant="body2" color="text.secondary">
              No account needed. Guests can chat in the Public room only.
            </Typography>
          )}
          {error && <Alert severity="error">{error}</Alert>}
          <Button type="submit" variant="contained" size="large" disabled={busy}>
            {mode === 'login' ? 'Log in' : mode === 'signup' ? 'Create account' : 'Join as guest'}
          </Button>
        </Stack>
      </Paper>
    </Box>
  );
}
