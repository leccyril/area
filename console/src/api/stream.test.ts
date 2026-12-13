import { describe, expect, it } from 'vitest';
import { createSseParser, type SseEvent } from './stream';

function parse(chunks: string[]): SseEvent[] {
  const events: SseEvent[] = [];
  const push = createSseParser((event) => events.push(event));
  chunks.forEach(push);
  return events;
}

describe('createSseParser', () => {
  it('should_emit_event_when_block_ends_with_blank_line', () => {
    const events = parse(['event: hello\ndata: {"instance":"backend-1"}\n\n']);

    expect(events).toEqual([{ event: 'hello', data: '{"instance":"backend-1"}' }]);
  });

  it('should_emit_single_event_when_block_is_split_across_chunks', () => {
    const events = parse(['event: pos', 'itions\nda', 'ta: [1,', '2]\n', '\n']);

    expect(events).toEqual([{ event: 'positions', data: '[1,2]' }]);
  });

  it('should_emit_nothing_when_only_heartbeat_comments_arrive', () => {
    const events = parse([': heartbeat\n\n', ': heartbeat\n\n']);

    expect(events).toEqual([]);
  });

  it('should_emit_nothing_when_block_is_not_terminated', () => {
    const events = parse(['event: alerts\ndata: []\n']);

    expect(events).toEqual([]);
  });

  it('should_accept_crlf_line_endings_when_server_sends_them', () => {
    const events = parse(['event: resync\r\ndata: {}\r\n\r\n']);

    expect(events).toEqual([{ event: 'resync', data: '{}' }]);
  });

  it('should_join_lines_and_default_event_name_when_data_has_several_lines', () => {
    const events = parse(['data: a\ndata: b\n\n']);

    expect(events).toEqual([{ event: 'message', data: 'a\nb' }]);
  });
});
