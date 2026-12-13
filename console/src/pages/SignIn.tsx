import { useState, type FormEvent } from 'react';
import { ApiError, login } from '../api/client';
import { signIn, useSessionNotice } from '../state/session';
import { BrandLogo } from '../brand';
import { ThemeToggle } from '../panels/ThemeToggle';
import { SignInArt } from './SignInArt';

function explainFailure(error: unknown): string {
  if (error instanceof ApiError && error.status === 401) return 'Wrong username or password.';
  if (error instanceof ApiError) return `The server refused the sign-in (${error.problem.title}).`;
  return 'The server could not be reached. Check the connection and try again.';
}

export function SignIn() {
  const notice = useSessionNotice();
  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState(false);

  async function submit(event: FormEvent) {
    event.preventDefault();
    if (busy) return;
    setBusy(true);
    setError(null);
    try {
      const response = await login(username.trim(), password);
      if (response.user.role === 'INGEST') {
        setError(`${response.user.username} is a data feed account. It cannot use the operator console.`);
      } else {
        signIn(response);
      }
    } catch (failure) {
      setError(explainFailure(failure));
    } finally {
      setBusy(false);
    }
  }

  return (
    <main className="sign-in">
      <div className="sign-in-panel">
        <ThemeToggle />
        <form onSubmit={submit}>
          <h2>Sign in</h2>
          <p className="muted">Operator console.</p>
          {notice && <p role="status">{notice}</p>}
          <label htmlFor="username">Username</label>
          <input
            id="username"
            value={username}
            onChange={(event) => setUsername(event.target.value)}
            autoComplete="username"
            autoCapitalize="none"
            spellCheck={false}
            required
            autoFocus
          />
          <label htmlFor="password">Password</label>
          <input
            id="password"
            type="password"
            value={password}
            onChange={(event) => setPassword(event.target.value)}
            autoComplete="current-password"
            required
          />
          <p className="error" role="alert">
            {error}
          </p>
          <button type="submit" className="primary" aria-disabled={busy}>
            {busy ? 'Signing in…' : 'Sign in'}
          </button>
        </form>
      </div>
      <div className="sign-in-brand">
        <SignInArt />
        <div className="sign-in-title">
          <h1>
            <BrandLogo />
          </h1>
          <p>Restricted zone monitoring</p>
        </div>
      </div>
    </main>
  );
}
