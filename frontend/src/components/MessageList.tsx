import { Fragment, useLayoutEffect, useRef } from 'react';
import { Avatar, Box, Chip, Divider, Tooltip, Typography } from '@mui/material';
import type { ChatMessage } from '../api';
import { dayLabel, initial, nameColor, timeOf } from '../util';

const GROUP_GAP_MS = 5 * 60 * 1000; // messages closer than this from one sender share a header

interface Props {
  messages: ChatMessage[];
  me: string;
  roomId: number;
}

export default function MessageList({ messages, me, roomId }: Props) {
  const scrollRef = useRef<HTMLDivElement>(null);
  const followNewest = useRef(true);

  // a new room starts at the newest message
  useLayoutEffect(() => {
    followNewest.current = true;
  }, [roomId]);

  // new messages scroll into view unless the user scrolled up to read older ones
  useLayoutEffect(() => {
    const box = scrollRef.current;
    if (box && followNewest.current) box.scrollTop = box.scrollHeight;
  }, [messages, roomId]);

  function onScroll() {
    const box = scrollRef.current!;
    followNewest.current = box.scrollHeight - box.scrollTop - box.clientHeight < 80;
  }

  if (messages.length === 0) {
    return (
      <Box sx={{ flex: 1, display: 'grid', placeItems: 'center' }}>
        <Typography color="text.secondary">No messages yet. Say hi!</Typography>
      </Box>
    );
  }

  return (
    <Box ref={scrollRef} onScroll={onScroll} sx={{ flex: 1, overflowY: 'auto', px: 3, py: 2 }}>
      {messages.map((msg, i) => {
        const date = new Date(msg.date);
        const prev = messages[i - 1];
        const prevDate = prev && new Date(prev.date);
        const newDay = !prevDate || prevDate.toDateString() !== date.toDateString();
        const continued = !newDay && prev.senderName === msg.senderName
          && date.getTime() - prevDate.getTime() < GROUP_GAP_MS;
        const mine = msg.senderName === me;

        return (
          <Fragment key={msg.messageId}>
            {newDay && (
              <Divider sx={{ my: 2 }}>
                <Typography variant="caption" color="text.secondary">{dayLabel(date)}</Typography>
              </Divider>
            )}
            <Box sx={{ display: 'flex', gap: 1.5, mt: continued ? 0.5 : 2, flexDirection: mine ? 'row-reverse' : 'row' }}>
              {!mine && (continued
                ? <Box sx={{ width: 36, flexShrink: 0 }} />
                : <Avatar sx={{ width: 36, height: 36, bgcolor: nameColor(msg.senderName) }}>{initial(msg.senderName)}</Avatar>)}
              <Box sx={{ maxWidth: '70%', display: 'flex', flexDirection: 'column', alignItems: mine ? 'flex-end' : 'flex-start' }}>
                {!continued && (
                  <Box sx={{ display: 'flex', alignItems: 'center', gap: 1, mb: 0.5 }}>
                    {!mine && <Typography variant="body2" sx={{ fontWeight: 600 }}>{msg.senderName}</Typography>}
                    {msg.senderGuest && <Chip label="guest" size="small" variant="outlined" sx={{ height: 18, fontSize: 11 }} />}
                    <Typography variant="caption" color="text.secondary">{timeOf(date)}</Typography>
                  </Box>
                )}
                <Tooltip title={date.toLocaleString()} placement={mine ? 'left' : 'right'}>
                  <Box
                    sx={{
                      px: 1.75, py: 1, borderRadius: 3, whiteSpace: 'pre-wrap', overflowWrap: 'anywhere',
                      bgcolor: mine ? 'primary.main' : 'action.hover',
                      color: mine ? 'primary.contrastText' : 'text.primary',
                    }}
                  >
                    {msg.content}
                  </Box>
                </Tooltip>
              </Box>
            </Box>
          </Fragment>
        );
      })}
    </Box>
  );
}
