import { useEffect, useState } from 'react';
import {
  Alert, Avatar, Button, Dialog, DialogActions, DialogContent, DialogTitle, List, ListItemAvatar,
  ListItemButton, ListItemText, TextField, Typography,
} from '@mui/material';
import AddIcon from '@mui/icons-material/Add';
import TagIcon from '@mui/icons-material/Tag';
import { errorText, type ChatApi, type Room, type User } from '../api';
import { initial, nameColor } from '../util';

interface Props {
  api: ChatApi;
  onClose: () => void;
  /** Called with the room to open once it is joined, created or started. */
  onOpen: (room: Room) => void;
}

/** Hook for both dialogs: runs one call at a time and keeps its error. */
function useAction(onOpen: (room: Room) => void) {
  const [error, setError] = useState('');
  const [busy, setBusy] = useState(false);
  async function run(action: () => Promise<Room>) {
    setBusy(true);
    setError('');
    try {
      onOpen(await action());
    } catch (e) {
      setError(errorText(e));
      setBusy(false);
    }
  }
  return { error, setError, busy, run };
}

export function RoomsDialog({ api, onClose, onOpen, myRooms }: Props & { myRooms: Room[] }) {
  const [query, setQuery] = useState('');
  const [rooms, setRooms] = useState<Room[] | null>(null);
  const { error, setError, busy, run } = useAction(onOpen);

  useEffect(() => {
    api.allRooms().then(setRooms).catch(e => setError(errorText(e)));
  }, [api, setError]);

  const name = query.trim();
  const matches = (rooms ?? []).filter(r => r.name.toLowerCase().includes(name.toLowerCase()));
  const exists = (rooms ?? []).some(r => r.name.toLowerCase() === name.toLowerCase());
  const joined = (room: Room) => myRooms.some(r => r.roomId === room.roomId);

  return (
    <Dialog open onClose={onClose} fullWidth maxWidth="xs">
      <DialogTitle>Rooms</DialogTitle>
      <DialogContent>
        <TextField
          fullWidth
          autoFocus
          size="small"
          label="Find or create a room"
          value={query}
          onChange={e => setQuery(e.target.value)}
          slotProps={{ htmlInput: { maxLength: 50 } }}
          sx={{ mt: 1 }}
        />
        {error && <Alert severity="error" sx={{ mt: 2 }}>{error}</Alert>}
        <List dense sx={{ mt: 1, maxHeight: 320, overflowY: 'auto' }}>
          {name && rooms && !exists && (
            <ListItemButton disabled={busy} onClick={() => run(() => api.createRoom(name))}>
              <ListItemAvatar sx={{ minWidth: 40 }}><AddIcon color="primary" /></ListItemAvatar>
              <ListItemText primary={`Create “${name}”`} secondary="You will be its first member" />
            </ListItemButton>
          )}
          {matches.map(room => (
            <ListItemButton
              key={room.roomId}
              disabled={busy}
              onClick={() => (joined(room) ? onOpen(room) : run(() => api.joinRoom(room.roomId)))}
            >
              <ListItemAvatar sx={{ minWidth: 40 }}><TagIcon fontSize="small" /></ListItemAvatar>
              <ListItemText primary={room.name} secondary={joined(room) ? 'Joined' : 'Click to join'} />
            </ListItemButton>
          ))}
          {rooms === null && !error && <Typography color="text.secondary" sx={{ p: 2 }}>Loading…</Typography>}
        </List>
      </DialogContent>
      <DialogActions>
        <Button onClick={onClose}>Close</Button>
      </DialogActions>
    </Dialog>
  );
}

export function DirectDialog({ api, onClose, onOpen, me }: Props & { me: string }) {
  const [query, setQuery] = useState('');
  const [users, setUsers] = useState<User[] | null>(null);
  const { error, setError, busy, run } = useAction(onOpen);

  useEffect(() => {
    api.users().then(setUsers).catch(e => setError(errorText(e)));
  }, [api, setError]);

  const matches = (users ?? []).filter(u =>
    u.username !== me && u.username.toLowerCase().includes(query.trim().toLowerCase()));

  return (
    <Dialog open onClose={onClose} fullWidth maxWidth="xs">
      <DialogTitle>New direct message</DialogTitle>
      <DialogContent>
        <TextField
          fullWidth
          autoFocus
          size="small"
          label="Search people"
          value={query}
          onChange={e => setQuery(e.target.value)}
          sx={{ mt: 1 }}
        />
        {error && <Alert severity="error" sx={{ mt: 2 }}>{error}</Alert>}
        <List dense sx={{ mt: 1, maxHeight: 320, overflowY: 'auto' }}>
          {matches.map(user => (
            <ListItemButton key={user.userId} disabled={busy} onClick={() => run(() => api.openDirectChat(user.username))}>
              <ListItemAvatar sx={{ minWidth: 44 }}>
                <Avatar sx={{ width: 30, height: 30, fontSize: 14, bgcolor: nameColor(user.username) }}>
                  {initial(user.username)}
                </Avatar>
              </ListItemAvatar>
              <ListItemText primary={user.username} />
            </ListItemButton>
          ))}
          {users !== null && matches.length === 0 && (
            <Typography color="text.secondary" sx={{ p: 2 }}>Nobody found</Typography>
          )}
          {users === null && !error && <Typography color="text.secondary" sx={{ p: 2 }}>Loading…</Typography>}
        </List>
      </DialogContent>
      <DialogActions>
        <Button onClick={onClose}>Close</Button>
      </DialogActions>
    </Dialog>
  );
}
