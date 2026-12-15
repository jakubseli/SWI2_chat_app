import {
  Alert, Avatar, Badge, Box, Divider, IconButton, List, ListItemAvatar, ListItemButton, ListItemText,
  ListSubheader, Stack, Tooltip, Typography,
} from '@mui/material';
import AddIcon from '@mui/icons-material/Add';
import LogoutIcon from '@mui/icons-material/Logout';
import TagIcon from '@mui/icons-material/Tag';
import { PUBLIC_ROOM_NAME, type Room, type Session } from '../api';
import { initial, nameColor } from '../util';

interface Props {
  session: Session;
  rooms: Room[];
  activeRoomId: number | null;
  unread: (roomId: number) => number;
  onSelect: (roomId: number) => void;
  onAddRoom: () => void;
  onAddDirect: () => void;
  onLogout: () => void;
}

// Public first, then by name
function byName(a: Room, b: Room) {
  if (a.name === PUBLIC_ROOM_NAME) return -1;
  if (b.name === PUBLIC_ROOM_NAME) return 1;
  return a.name.localeCompare(b.name);
}

export default function Sidebar(props: Props) {
  const { session, rooms } = props;
  const groups = rooms.filter(r => !r.direct).sort(byName);
  const directs = rooms.filter(r => r.direct).sort(byName);

  function section(title: string, list: Room[], onAdd: () => void, addLabel: string) {
    return (
      <List
        dense
        subheader={
          <ListSubheader sx={{ display: 'flex', alignItems: 'center', bgcolor: 'transparent', lineHeight: '40px' }}>
            <Box sx={{ flex: 1 }}>{title}</Box>
            {!session.guest && (
              <Tooltip title={addLabel}>
                <IconButton size="small" edge="end" onClick={onAdd} aria-label={addLabel}>
                  <AddIcon fontSize="small" />
                </IconButton>
              </Tooltip>
            )}
          </ListSubheader>
        }
      >
        {list.map(room => (
          <ListItemButton
            key={room.roomId}
            selected={room.roomId === props.activeRoomId}
            onClick={() => props.onSelect(room.roomId)}
            sx={{ borderRadius: 2, mx: 1 }}
          >
            <ListItemAvatar sx={{ minWidth: 40 }}>
              {room.direct ? (
                <Avatar sx={{ width: 28, height: 28, fontSize: 14, bgcolor: nameColor(room.name) }}>
                  {initial(room.name)}
                </Avatar>
              ) : (
                <TagIcon fontSize="small" sx={{ color: 'text.secondary', ml: 0.5 }} />
              )}
            </ListItemAvatar>
            <ListItemText
              primary={room.name}
              slotProps={{ primary: { noWrap: true, fontWeight: props.unread(room.roomId) ? 700 : 400 } }}
            />
            <Badge badgeContent={props.unread(room.roomId)} color="primary" max={99} sx={{ mr: 1 }} />
          </ListItemButton>
        ))}
        {list.length === 0 && (
          <Typography variant="body2" color="text.secondary" sx={{ px: 3, py: 1 }}>
            None yet
          </Typography>
        )}
      </List>
    );
  }

  return (
    <Box
      component="nav"
      sx={{ width: 280, flexShrink: 0, display: 'flex', flexDirection: 'column', bgcolor: 'background.paper',
        borderRight: 1, borderColor: 'divider' }}
    >
      <Stack direction="row" spacing={1.5} sx={{ alignItems: 'center', p: 2 }}>
        <Avatar sx={{ bgcolor: nameColor(session.username) }}>{initial(session.username)}</Avatar>
        <Box sx={{ flex: 1, minWidth: 0 }}>
          <Typography noWrap sx={{ fontWeight: 600 }}>{session.username}</Typography>
          <Typography variant="caption" color="text.secondary">{session.guest ? 'Guest' : 'Signed in'}</Typography>
        </Box>
        <Tooltip title="Log out">
          <IconButton onClick={props.onLogout} aria-label="Log out"><LogoutIcon /></IconButton>
        </Tooltip>
      </Stack>
      <Divider />
      <Box sx={{ flex: 1, overflowY: 'auto' }}>
        {section('Rooms', groups, props.onAddRoom, 'Join or create a room')}
        {!session.guest && section('Direct messages', directs, props.onAddDirect, 'New direct message')}
      </Box>
      {session.guest && (
        <Alert severity="info" sx={{ m: 1.5 }}>
          You are a guest. Log out and sign up to create rooms and send direct messages.
        </Alert>
      )}
    </Box>
  );
}
