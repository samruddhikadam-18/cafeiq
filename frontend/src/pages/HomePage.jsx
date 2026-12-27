import React, { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { api } from '../api.js';

export default function HomePage() {
  const navigate = useNavigate();
  const [busy, setBusy] = useState(false);
  const [err, setErr] = useState('');

  async function quickStartRam() {
    setBusy(true);
    setErr('');
    try {
      const res = await api.checkIn({
        guestName: 'RAM Family',
        phoneNumber: '+91-9876543210',
        partySize: 4,
        journeyType: 'SELF_SERVICE',
      });
      const token = res.qrToken?.token;
      if (token) {
        navigate(`/customer?qr=${encodeURIComponent(token)}`);
      }
    } catch (e) {
      setErr(e.message);
    } finally {
      setBusy(false);
    }
  }

  return (
    <div>
      <section className="hero">
        <h1>CafeIQ — AI-Powered Autonomous Cafe Management</h1>
        <p>
          Two unified customer journeys (RAM Self-Service &amp; SHAM Staff-Assisted), recipe-driven
          inventory automation, real-time kitchen &amp; waiter orchestration, consolidated billing,
          and a multi-agent AI layer powered by MCP tools.
        </p>
      </section>

      {err && <div className="alert alert-err">{err}</div>}

      <div className="grid grid-2">
        <div className="card">
          <div className="between">
            <h2>📱 RAM Family — Self-Service</h2>
            <span className="badge badge-purple">With Smartphone</span>
          </div>
          <p className="muted">
            Check in → Get Visit ID &amp; QR code → Select vacant table → Order via AI Budget Mode,
            Surprise Me, or digital menu → Track live status → Pay online/offline → Rate &amp; checkout.
          </p>
          <div className="row" style={{ marginTop: 14 }}>
            <button className="btn btn-primary" onClick={quickStartRam} disabled={busy}>
              {busy ? 'Checking in RAM...' : 'Launch RAM Journey (1-Click QR)'}
            </button>
            <Link to="/customer" className="btn btn-outline">Open Customer App</Link>
          </div>
        </div>

        <div className="card">
          <div className="between">
            <h2>🤝 SHAM Family — Assisted Service</h2>
            <span className="badge badge-amber">Without Smartphone</span>
          </div>
          <p className="muted">
            Give phone number at reception → Receive Visit ID &amp; table assignment → Waiter places
            order in portal → Kitchen prepares &amp; waiter delivers → Cashier verifies cash → Staff-assisted rating.
          </p>
          <div className="row" style={{ marginTop: 14 }}>
            <Link to="/staff/reception" className="btn btn-accent">Go to Reception</Link>
            <Link to="/staff/waiter" className="btn btn-outline">Open Waiter Portal</Link>
          </div>
        </div>
      </div>

      <div className="card" style={{ marginTop: 18 }}>
        <h3>End-to-End Platform Portals</h3>
        <div className="grid grid-4">
          <Link to="/staff/reception" className="card" style={{ textDecoration: 'none', color: 'inherit' }}>
            <strong>Reception &amp; Tables</strong>
            <div className="muted">Check-in, QR tokens, waiting list, cleaning release</div>
          </Link>
          <Link to="/staff/kitchen" className="card" style={{ textDecoration: 'none', color: 'inherit' }}>
            <strong>Kitchen (KOT)</strong>
            <div className="muted">Accept, prepare, mark ready &amp; auto-assign waiter</div>
          </Link>
          <Link to="/staff/cashier" className="card" style={{ textDecoration: 'none', color: 'inherit' }}>
            <strong>Cashier &amp; Billing</strong>
            <div className="muted">GST bills, cash/online verification, visit closure</div>
          </Link>
          <Link to="/owner" className="card" style={{ textDecoration: 'none', color: 'inherit' }}>
            <strong>Owner &amp; AI Analytics</strong>
            <div className="muted">Menu/recipes, stock alerts, AI business insights</div>
          </Link>
        </div>
      </div>
    </div>
  );
}
