export function formatTime(value: string | number): string {
  return `${new Date(value).toISOString().slice(11, 19)}Z`;
}

export function formatLocalTime(value: number): string {
  return new Date(value).toLocaleTimeString('en-GB', { hour12: false });
}

export function displayLon(lon: number): number {
  return lon < 0 ? lon + 360 : lon;
}

export function formatCoordinate(lat: number, lon: number): string {
  const wrapped = lon > 180 ? lon - 360 : lon;
  const ns = lat >= 0 ? 'N' : 'S';
  const ew = wrapped >= 0 ? 'E' : 'W';
  return `${Math.abs(lat).toFixed(4)}°${ns} ${Math.abs(wrapped).toFixed(4)}°${ew}`;
}
