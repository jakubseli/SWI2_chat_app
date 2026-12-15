import { Alert, Button, Box, TextField } from '@mui/material';
import { useEffect, useRef, useState } from 'react';
import SockJS from 'sockjs-client';
import { Client } from '@stomp/stompjs';
import axios from 'axios';
import { API_URL } from '../config';

const PICKUP_URL = `${API_URL}/api/queue`;
const HISTORY_URL = `${API_URL}/chatrooms/1/messages`;
const LOGOUT_URL = `${API_URL}/api/auth/logout`;

const MainPage = (props: any) => {

  const [message, setMessage] = useState("");
  const [sendError, setSendError] = useState("");
  const [privateChats, setPrivateChats] =
  useState<Map<string, PayloadMessage[]>>(new Map());

  const stompClientRef = useRef<Client | null>(null);

  // the login token proves who we are, both to REST endpoints and to the WebSocket
  const authHeaders = { Authorization: props.user.token };

  useEffect(() => {
    const client = new Client({
      // a new socket for every (re)connect: a closed SockJS socket cannot be reused
      webSocketFactory: () => new SockJS(`${API_URL}/ws`),
      connectHeaders: authHeaders,
      reconnectDelay: 5000,
      debug: (str) => console.log(str),
      onConnect: () => {
        console.log("Connected to WebSocket");
        client.subscribe("/chatroom/1", onPublicMessageReceived);
        // the server explains here why it refused one of our messages
        client.subscribe("/user/queue/errors", (frame) => setSendError(frame.body));
      },
      onStompError: (frame) => {
        // the server refuses the connection when the login is no longer valid
        console.error("Broker reported error: " + frame.headers["message"]);
        endSession();
      },
    });

    stompClientRef.current = client;
    client.activate();

    // history first, so messages waiting in the queue land after it
    loadHistory().then(pickupMessages);

    return () => {
      // Disconnect when component unmounts
      if (stompClientRef.current) {
        stompClientRef.current.deactivate();
        stompClientRef.current = null;
      }
    };

  }, []);

  function onPublicMessageReceived(payload: any) {
    let payloadData = JSON.parse(payload.body);
    console.log("Message received from: " + payloadData.senderName);
    pickupMessages();
  }

  function sendMessage() {
    // Send a message to backend through WebSockets; the server fills in the sender and time
    const client = stompClientRef.current;
    if (client && client.connected && message.trim()) {
      client.publish({
        destination: "/app/message",
        body: JSON.stringify({ receiverChatRoomId: "1", content: message }),
      });

      setMessage("");
      setSendError("");
    }
  }

  // A message can arrive twice (in the history and in the queue), so skip ids already shown.
  function addMessages(messages: PayloadMessage[]) {
    setPrivateChats(prev => {
      const next = new Map(prev);
      messages.forEach((msg) => {
        const chat = next.get(msg.receiverChatRoomId) ?? [];
        if (!chat.some(m => m.messageId === msg.messageId)) {
          next.set(msg.receiverChatRoomId, [...chat, msg]);
        }
      });
      return next;
    });
  }

  async function loadHistory() {
    try {
      const result = await axios.get<PayloadMessage[]>(HISTORY_URL);
      addMessages(result.data);
    } catch (e) {
      console.log("Error: " + e);
    }
  }

  async function pickupMessages() {
    try {
      const result = await axios.get<PayloadMessage[]>(PICKUP_URL, { headers: authHeaders });
      addMessages(result.data);
    } catch (e) {
      console.log("Error: " + e);
      if (axios.isAxiosError(e) && e.response?.status === 401) {
        endSession(); // login expired, e.g. the backend restarted
      }
    }
  }

  function endSession() {
    if (stompClientRef.current && stompClientRef.current.active) {
      stompClientRef.current.deactivate(); // disconnect
      console.log("Disconnected from WebSockets");
    }
    props.setUserToken("");
  }

  function logout() {
    // tell the server to forget the token; log out locally even if that fails
    axios.post(LOGOUT_URL, null, { headers: authHeaders }).catch(() => {});
    endSession();
  }

  return (
    <div>
      <TextField
        label="Type your message"
        variant="outlined"
        value={message}
        onChange={(e) => setMessage(e.target.value)}
      />
      <Button variant="contained" onClick={sendMessage}>
        Send
      </Button>

      {sendError ? (
        <Alert variant='standard' severity='error' onClose={() => setSendError("")}>{sendError}</Alert>
      ) : (
        <></>
      )}

      <Box>
        {(privateChats.get("1") ?? []).map((msg, index) => (
          <Box key={index}>
            {msg.senderName === props.user.username ? (
              <Box
                sx={{
                  padding: '10px',
                  marginBottom: '5px',
                  textAlign: 'left',
                  backgroundColor: '#057eff',
                  borderRadius: '15px',
                  maxWidth: '75%',
                }}
              >
                {msg.content}
              </Box>
              ) : (
              <Box
                sx={{
                  padding: '10px',
                  marginBottom: '5px',
                  textAlign: 'left',
                  backgroundColor: '#39393c',
                  borderRadius: '15px',
                  maxWidth: '75%',
                }}
              >
                {msg.content}
              </Box>
              )}
          </Box>
        ))}
      </Box>

      <Button
        variant='contained'
        type='submit'
        onClick={logout}
      >
        Log Out
      </Button>
    </div>
  )
}

export default MainPage;

export interface PayloadMessage {
  messageId: number;
  senderName: string;
  receiverName: string;
  receiverChatRoomId: string;
  content: string;
  date: string;
}
