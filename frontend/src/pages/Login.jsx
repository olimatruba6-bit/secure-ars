import { useState } from 'react';
import { api } from '../api.js';
import { Msg, errText } from '../ui.jsx';

export default function Login({ onLogin }) {
  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [msg, setMsg] = useState(null);
  const [busy, setBusy] = useState(false);

  const submit = async (e) => {
    e.preventDefault();
    setBusy(true);
    setMsg(null);
    try {
      onLogin(await api('/api/auth/login', { method: 'POST', body: { username, password } }));
    } catch (err) {
      setMsg({ type: 'err', text: errText(err) });
    } finally {
      setBusy(false);
    }
  };

  return (
    <main>
      <div className="card login">
        <h1>Sign in</h1>
        <form onSubmit={submit}>
          <label>Username
            <input value={username} onChange={(e) => setUsername(e.target.value)} autoComplete="username" maxLength={50} required />
          </label>
          <label>Password
            <input type="password" value={password} onChange={(e) => setPassword(e.target.value)} autoComplete="current-password" maxLength={128} required />
          </label>
          <button disabled={busy}>{busy ? 'Signing in...' : 'Sign in'}</button>
        </form>
        <Msg msg={msg} />
        <p className="muted">Lab system with fictional data.</p>
      </div>
    </main>
  );
}
