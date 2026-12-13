import { authHeaders, toApiError } from './client';

export interface SseEvent {
  event: string;
  data: string;
}

export function createSseParser(onEvent: (event: SseEvent) => void) {
  let buffer = '';
  let event = 'message';
  let data: string[] = [];

  function handleLine(line: string) {
    if (line === '') {
      if (data.length > 0) onEvent({ event, data: data.join('\n') });
      event = 'message';
      data = [];
      return;
    }
    if (line.startsWith(':')) return;
    const colon = line.indexOf(':');
    const field = colon === -1 ? line : line.slice(0, colon);
    const rawValue = colon === -1 ? '' : line.slice(colon + 1);
    const value = rawValue.startsWith(' ') ? rawValue.slice(1) : rawValue;
    if (field === 'event') event = value;
    if (field === 'data') data.push(value);
  }

  return function push(chunk: string) {
    buffer += chunk;
    let newline = buffer.indexOf('\n');
    while (newline !== -1) {
      const line = buffer.slice(0, newline);
      buffer = buffer.slice(newline + 1);
      handleLine(line.endsWith('\r') ? line.slice(0, -1) : line);
      newline = buffer.indexOf('\n');
    }
  };
}

export interface StreamHandlers {
  onOpen: () => void;
  onActivity: () => void;
  onEvent: (event: SseEvent) => void;
}

export async function readStream(signal: AbortSignal, handlers: StreamHandlers): Promise<void> {
  const response = await fetch('/api/v1/stream', {
    headers: { ...authHeaders(), Accept: 'text/event-stream' },
    signal,
  });
  if (!response.ok || !response.body) throw await toApiError(response);
  handlers.onOpen();

  const push = createSseParser(handlers.onEvent);
  const reader = response.body.getReader();
  const decoder = new TextDecoder();
  for (;;) {
    const { done, value } = await reader.read();
    if (done) return;
    handlers.onActivity();
    push(decoder.decode(value, { stream: true }));
  }
}
