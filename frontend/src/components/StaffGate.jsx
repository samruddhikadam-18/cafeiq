import React, { useState } from 'react';
import { api } from '../api.js';

export function getStaffUser() {
  try {
    const raw = localStorage.getItem('cafeiq_staff_user');
    return raw ? JSON.parse(raw) : null;
  } catch {
    return null;
  }
}

export default function StaffGate({ allowedRoles, title, onLogin, children }) {
  const user = getStaffUser();
  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [err, setErr] = useState('');
  const [busy, setBusy] = useState(false);

  const authorized = user && (user.role === 'OWNER' || allowedRoles.includes(user.role));

  if (authorized) return children;

  async function handleLogin(e) {
    e.preventDefault();
    setErr('');
    setBusy(true);
    try {
      const res = await api.login(username.trim(), password);
      localStorage.setItem('cafeiq_staff_token', res.token);
      localStorage.setItem('cafeiq_staff_user', JSON.stringify(res.user));
      onLogin(res.user);
    } catch (ex) {
      setErr(ex.message);
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className="card" style={{ maxWidth: 460, margin: '40px auto' }}>
      <h2>Staff Sign In — {title}</h2>
      <p className="muted">
        Allowed roles: <strong>{allowedRoles.join(', ')}</strong> (or OWNER).
      </p>
      {user && !authorized && (
        <div className="alert alert-err">
          Signed in as <strong>{user.username}</strong> ({user.role}), which cannot access this portal.
        </div>
      )}
      {err && <div className="alert alert-err">{err}</div>}
      <form onSubmit={handleLogin} className="grid" style={{ gap: 10 }}>
        <input required value={username} onChange={(e) => setUsername(e.target.value)} placeholder="Username (e.g., owner, waiter1, chef)" />
        <input required type="password" value={password} onChange={(e) => setPassword(e.target.value)} placeholder="Password" />
        <button type="submit" className="btn btn-primary" disabled={busy}>
          {busy ? 'Signing in...' : 'Sign In'}
        </button>
      </form>
      <div className="muted" style={{ marginTop: 12, fontSize: '0.82rem' }}>
        Demo accounts (password: <code>cafeiq123</code>): <code>owner</code>, <code>waiter1</code>, <code>chef</code>, <code>reception</code>, <code>cashier</code>
      </div>
    </div>
  );
}
