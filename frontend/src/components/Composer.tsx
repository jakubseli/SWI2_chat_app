import { useState, type FormEvent, type KeyboardEvent } from 'react';
import { Box, IconButton, TextField, Tooltip } from '@mui/material';
import SendIcon from '@mui/icons-material/Send';
import { MAX_MESSAGE_LENGTH } from '../api';

interface Props {
  roomName: string;
  connected: boolean;
  /** Returns false when the message could not be sent, so the text stays in the box. */
  onSend: (content: string) => boolean;
}

export default function Composer({ roomName, connected, onSend }: Props) {
  const [text, setText] = useState('');
  const tooLong = text.length > MAX_MESSAGE_LENGTH;
  const canSend = connected && text.trim() !== '' && !tooLong;

  function send(e?: FormEvent) {
    e?.preventDefault();
    if (canSend && onSend(text)) setText('');
  }

  // Enter sends, Shift+Enter starts a new line
  function onKeyDown(e: KeyboardEvent) {
    if (e.key === 'Enter' && !e.shiftKey) {
      e.preventDefault();
      send();
    }
  }

  return (
    <Box component="form" onSubmit={send} sx={{ display: 'flex', alignItems: 'flex-end', gap: 1, p: 2, borderTop: 1, borderColor: 'divider' }}>
      <TextField
        fullWidth
        multiline
        maxRows={6}
        size="small"
        autoFocus
        placeholder={connected ? `Message ${roomName}` : 'Connecting…'}
        value={text}
        onChange={e => setText(e.target.value)}
        onKeyDown={onKeyDown}
        error={tooLong}
        helperText={text.length > MAX_MESSAGE_LENGTH - 200 ? `${text.length} / ${MAX_MESSAGE_LENGTH}` : undefined}
      />
      <Tooltip title="Send (Enter)">
        <span>
          <IconButton type="submit" color="primary" disabled={!canSend} aria-label="Send">
            <SendIcon />
          </IconButton>
        </span>
      </Tooltip>
    </Box>
  );
}
