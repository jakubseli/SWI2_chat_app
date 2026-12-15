import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { Alert, Box, Button, Chip, Snackbar, Stack, Typography } from '@mui/material';
import TagIcon from '@mui/icons-material/Tag';
import { Client } from '@stomp/stompjs';
import SockJS from 'sockjs-client';
import axios from 'axios';
import { API_URL } from '../config';
import { chatApi, errorText, http, PUBLIC_ROOM_NAME, type ChatMessage, type Room, type Session } from '../api';
import Sidebar from './Sidebar';
import MessageList from './MessageList';
import Composer from './Composer';
import { DirectDialog, RoomsDialog } from './RoomDialogs';

interface Props {
  session: Session;
  onSessionEnd: () => void;
}

/**
 * How messages arrive: the server puts each message into the RabbitMQ queue of every member
 * and nudges connected clients over the WebSocket; the client then picks its queue up (GET /api/queue).
 * Guests have no queue, so they read Public messages straight from the WebSocket.
 */
export default function ChatPage({ session, onSessionEnd }: Props) {
  const api = useMemo(() => chatApi(session), [session]);
  const [rooms, setRooms] = useState<Room[]>([]);
  const [activeRoomId, setActiveRoomId] = useState<number | null>(null);
  const [messages, setMessages] = useState<Record<number, ChatMessage[]>>({});
  const [lastRead, setLastRead] = useState<Record<number, number>>({}); // newest message id seen per room
  const [connected, setConnected] = useState(false);
  const [notice, setNotice] = useState('');
  const [dialog, setDialog] = useState<'rooms' | 'direct' | null>(null);

  const clientRef = useRef<Client | null>(null);
  const roomsRef = useRef<Room[]>([]); // for the WebSocket callbacks, which are created once
  const historyLoaded = useRef(new Set<number>());

  useEffect(() => {
    roomsRef.current = rooms;
  }, [rooms]);

  // a 401 means the login expired (e.g. the backend restarted): back to the login page
  useEffect(() => {
    const id = http.interceptors.response.use(undefined, error => {
      if (axios.isAxiosError(error) && error.response?.status === 401) onSessionEnd();
      return Promise.reject(error);
    });
    return () => http.interceptors.response.eject(id);
  }, [onSessionEnd]);

  const reloadRooms = useCallback(() => {
    api.myRooms()
      .then(list => {
        setRooms(list);
        setActiveRoomId(current => current
          ?? list.find(r => !r.direct && r.name === PUBLIC_ROOM_NAME)?.roomId
          ?? list[0]?.roomId
          ?? null);
      })
      .catch(e => setNotice(errorText(e)));
  }, [api]);

  // Merges messages from history, the queue and the WebSocket; a message can come from more than one.
  const addMessages = useCallback((incoming: ChatMessage[]) => {
    const valid = incoming.filter(m => typeof m.roomId === 'number');
    if (valid.length === 0) return;
    setMessages(prev => {
      const next = { ...prev };
      for (const msg of valid) {
        const list = next[msg.roomId] ?? [];
        if (!list.some(m => m.messageId === msg.messageId)) {
          next[msg.roomId] = [...list, msg].sort((a, b) => a.messageId - b.messageId);
        }
      }
      return next;
    });
    // a message from a chat we don't know yet: someone started a direct chat with us
    if (valid.some(m => !roomsRef.current.some(r => r.roomId === m.roomId))) {
      reloadRooms();
    }
  }, [reloadRooms]);

  const pickup = useCallback(() => {
    if (session.guest) return;
    api.pickup().then(addMessages).catch(e => console.warn('Pickup failed', e));
  }, [api, session.guest, addMessages]);

  useEffect(() => {
    reloadRooms();

    const client = new Client({
      // a new socket for every (re)connect: a closed SockJS socket cannot be reused
      webSocketFactory: () => new SockJS(`${API_URL}/ws`),
      connectHeaders: { Authorization: session.token },
      reconnectDelay: 3000,
      onConnect: () => {
        setConnected(true);
        client.subscribe('/chatroom/public', frame => {
          if (session.guest) addMessages([JSON.parse(frame.body)]);
          else pickup();
        });
        client.subscribe('/user/queue/notify', pickup);
        // the server explains here why it refused one of our messages
        client.subscribe('/user/queue/errors', frame => setNotice(frame.body));
        pickup(); // whatever arrived while we were away
      },
      onWebSocketClose: () => setConnected(false),
      // the server refuses the connection when the login is no longer valid
      onStompError: () => onSessionEnd(),
    });
    clientRef.current = client;
    client.activate();

    return () => {
      client.deactivate();
      clientRef.current = null;
    };
  }, [session, reloadRooms, addMessages, pickup, onSessionEnd]);

  // history is loaded the first time a room is opened
  useEffect(() => {
    if (activeRoomId === null || historyLoaded.current.has(activeRoomId)) return;
    historyLoaded.current.add(activeRoomId);
    api.history(activeRoomId).then(addMessages).catch(e => {
      historyLoaded.current.delete(activeRoomId);
      setNotice(errorText(e));
    });
  }, [activeRoomId, api, addMessages]);

  function newestId(roomId: number) {
    const list = messages[roomId] ?? [];
    return list.length ? list[list.length - 1].messageId : 0;
  }

  function unread(roomId: number) {
    if (roomId === activeRoomId) return 0;
    const seen = lastRead[roomId] ?? 0;
    return (messages[roomId] ?? []).filter(m => m.messageId > seen && m.senderName !== session.username).length;
  }

  function selectRoom(roomId: number) {
    // everything in the room we leave counts as read
    if (activeRoomId !== null) {
      setLastRead(prev => ({ ...prev, [activeRoomId]: newestId(activeRoomId) }));
    }
    setActiveRoomId(roomId);
  }

  function openRoom(room: Room) {
    setRooms(prev => (prev.some(r => r.roomId === room.roomId) ? prev : [...prev, room]));
    setDialog(null);
    selectRoom(room.roomId);
  }

  async function leaveRoom(room: Room) {
    try {
      await api.leaveRoom(room.roomId);
      historyLoaded.current.delete(room.roomId); // joining again reloads the history
      setMessages(prev => {
        const next = { ...prev };
        delete next[room.roomId];
        return next;
      });
      setRooms(prev => prev.filter(r => r.roomId !== room.roomId));
      setActiveRoomId(rooms.find(r => !r.direct && r.name === PUBLIC_ROOM_NAME)?.roomId ?? null);
    } catch (e) {
      setNotice(errorText(e));
    }
  }

  function sendMessage(content: string): boolean {
    const client = clientRef.current;
    if (!client?.connected || activeRoomId === null) return false;
    client.publish({ destination: '/app/message', body: JSON.stringify({ roomId: activeRoomId, content }) });
    return true;
  }

  function logout() {
    api.logout().catch(() => {}); // log out here even if the server cannot be reached
    onSessionEnd();
  }

  const activeRoom = rooms.find(r => r.roomId === activeRoomId);
  const isPublic = activeRoom && !activeRoom.direct && activeRoom.name === PUBLIC_ROOM_NAME;

  return (
    <Box sx={{ display: 'flex', height: '100%' }}>
      <Sidebar
        session={session}
        rooms={rooms}
        activeRoomId={activeRoomId}
        unread={unread}
        onSelect={selectRoom}
        onAddRoom={() => setDialog('rooms')}
        onAddDirect={() => setDialog('direct')}
        onLogout={logout}
      />

      <Box component="main" sx={{ flex: 1, minWidth: 0, display: 'flex', flexDirection: 'column' }}>
        {activeRoom ? (
          <>
            <Stack direction="row" spacing={1.5} sx={{ alignItems: 'center', px: 3, py: 2, borderBottom: 1, borderColor: 'divider' }}>
              {!activeRoom.direct && <TagIcon sx={{ color: 'text.secondary' }} />}
              <Box sx={{ flex: 1, minWidth: 0 }}>
                <Typography variant="h6" noWrap>{activeRoom.name}</Typography>
                <Typography variant="caption" color="text.secondary">
                  {activeRoom.direct ? 'Direct message' : isPublic ? 'Everyone, guests included' : 'Group room'}
                </Typography>
              </Box>
              {!connected && <Chip label="Reconnecting…" color="warning" size="small" />}
              {!activeRoom.direct && !isPublic && (
                <Button size="small" color="inherit" onClick={() => leaveRoom(activeRoom)}>Leave room</Button>
              )}
            </Stack>
            <MessageList messages={messages[activeRoom.roomId] ?? []} me={session.username} roomId={activeRoom.roomId} />
            <Composer key={activeRoom.roomId} roomName={activeRoom.name} connected={connected} onSend={sendMessage} />
          </>
        ) : (
          <Box sx={{ flex: 1, display: 'grid', placeItems: 'center' }}>
            <Typography color="text.secondary">Loading your chats…</Typography>
          </Box>
        )}
      </Box>

      {dialog === 'rooms' && (
        <RoomsDialog api={api} myRooms={rooms} onClose={() => setDialog(null)} onOpen={openRoom} />
      )}
      {dialog === 'direct' && (
        <DirectDialog api={api} me={session.username} onClose={() => setDialog(null)} onOpen={openRoom} />
      )}

      <Snackbar open={notice !== ''} autoHideDuration={6000} onClose={() => setNotice('')}
                anchorOrigin={{ vertical: 'bottom', horizontal: 'center' }}>
        <Alert severity="error" variant="filled" onClose={() => setNotice('')}>{notice}</Alert>
      </Snackbar>
    </Box>
  );
}
