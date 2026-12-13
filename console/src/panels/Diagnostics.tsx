import { useEffect, useState } from 'react';
import { useConnection } from '../state/connection';
import { longTasks, resetLongTasks, streamStats } from '../state/diagnostics';
import { positionCount } from '../state/positions';

const SAMPLE_INTERVAL_MS = 1000;

interface Sample {
  assets: number;
  updatesPerSecond: number;
  longTaskCount: number;
  longTaskMaxMs: number;
}

function takeSample(updatesPerSecond: number): Sample {
  return {
    assets: positionCount(),
    updatesPerSecond,
    longTaskCount: longTasks.count,
    longTaskMaxMs: Math.round(longTasks.maxMs),
  };
}

export function Diagnostics() {
  const connection = useConnection();
  const [sample, setSample] = useState(() => takeSample(0));

  useEffect(() => {
    let previous = streamStats.positionUpdates;
    const timer = window.setInterval(() => {
      const current = streamStats.positionUpdates;
      setSample(takeSample(current - previous));
      previous = current;
    }, SAMPLE_INTERVAL_MS);
    return () => window.clearInterval(timer);
  }, []);

  return (
    <section className="diagnostics" aria-label="Diagnostics">
      <h2>Diagnostics</h2>
      <dl>
        <dt>Assets</dt>
        <dd>{sample.assets}</dd>
        <dt>Position updates/s</dt>
        <dd>{sample.updatesPerSecond}</dd>
        <dt>Long tasks (over 50 ms)</dt>
        <dd>{longTasks.supported ? sample.longTaskCount : 'not supported by this browser'}</dd>
        <dt>Longest task</dt>
        <dd>{longTasks.supported ? `${sample.longTaskMaxMs} ms` : 'n/a'}</dd>
        <dt>Backend instance</dt>
        <dd>{connection.instance ?? 'n/a'}</dd>
      </dl>
      <button type="button" onClick={resetLongTasks}>Reset long-task counters</button>
    </section>
  );
}
