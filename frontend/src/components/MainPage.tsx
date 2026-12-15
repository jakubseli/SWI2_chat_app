import { Button, Box, TextField } from '@mui/material';
import { useEffect, useRef, useState } from 'react';
import SockJS from 'sockjs-client';
import { Client } from '@stomp/stompjs';
import axios from 'axios';

var stompClient: any = null;
var PICKUP_URL = "http://localhost:8081/api/queue";
var HISTORY_URL = "http://localhost:8081/chatrooms/1/messages";

const MainPage = (props: any) => {

  const [message, setMessage] = useState("");
  const [privateChats, setPrivateChats] = 
  useState<Map<string, PayloadMessage[]>>(new Map());

  const stompClientRef = useRef<Client | null>(null);

  useEffect(() => {
    let sock = new SockJS("http://localhost:8081/ws");
    stompClient = new Client({
      webSocketFactory: () => sock,
      reconnectDelay: 5000,
      debug: (str) => console.log(str),
      onConnect: () => {
        console.log("Connected to WebSocket");
        stompClient.subscribe("/chatroom/1", onPublicMessageReceived);
      },
      onStompError: (frame) => {
        console.error("Broker reported error: " + frame.headers["message"]);
        console.error("Additional info: " + frame.body);
      },
    });

    stompClientRef.current = stompClient;
    stompClient.activate();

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
    // Send a message to backend through WebSockets
    const client = stompClientRef.current;
    if (client && client.connected && message.trim()) {
      const payloadMessage = {
        senderName: props.user.username,
        receiverChatRoomId: 1,
        content: message,
        date: new Date(),
      };

      client.publish({
        destination: "/app/message",
        body: JSON.stringify(payloadMessage),
      });

      setMessage("");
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
    const params = new URLSearchParams([["userId", props.user.userId]]);

    try {
      const result = await axios.get<PayloadMessage[]>(PICKUP_URL, { params });
      addMessages(result.data);
    } catch (e) {
      console.log("Error: " + e);
    }
  }

  function logout() {
    // Unsubscribe from all active subscriptions
    if (stompClientRef.current && stompClientRef.current.active) {
      stompClientRef.current.deactivate(); // disconnect
      console.log("Disconnected from WebSockets");
    }
    props.setUserToken("");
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