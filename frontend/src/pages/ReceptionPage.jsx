import React, { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { api } from '../api.js';

export default function ReceptionPage({ lastEvent }) {
  const [guestName, setGuestName] = useState('');
  const [phoneNumber, setPhoneNumber] = useState('');
  const [partySize, setPartySize] = useState(2);
  const [journeyType, setJourneyType] = useState('SELF_SERVICE');
  const [tableId, setTableId] = useState('');
  const [tables, setTables] = useState([]);
  const [visits, setVisits] = useState([]);
  const [waitlist, setWaitlist] = useState([]);
  const [createdQr, setCreatedQr] = useState(null);
  const [msg, setMsg] = useState('');
  const [err, setErr] = useState('');

  async function refresh() {
    const [t, v, w] = await Promise.all([api.listTables(), api.listVisits(true), api.waitingList()]);
    setTables(t);
    setVisits(v);
    setWaitlist(w);
  }

  useEffect(() => { refresh(); }, [lastEvent]);

  async function handleCheckIn(e) {
    e.preventDefault();
    setErr('');
    setMsg('');
    try {
      const res = await api.checkIn({
        guestName,
        phoneNumber,
        partySize: Number(partySize),
        journeyType,
        tableId: tableId ? Number(tableId) : null,
      });
      setGuestName('');
      setPhoneNumber('');
      setTableId('');
      setCreatedQr(res.qrToken ? { ...res.qrToken, visitCode: res.visit.visitCode } : null);
      setMsg(`Checked in ${res.visit.guestName} (${res.visit.visitCode})`);
      await refresh();
    } catch (e2) {
      setErr(e2.message);
    }
  }

  async function addWaitlist() {
    if (!guestName.trim()) return;
    await api.addWaiting({ guestName, phoneNumber, partySize: Number(partySize) });
    setGuestName('');
    setPhoneNumber('');
    await refresh();
  }

  async function releaseTable(id) {
    await api.releaseTable(id);
    setMsg('Table cleaned & released back to AVAILABLE.');
    await refresh();
  }

  const available = tables.filter((t) => t.status === 'AVAILABLE');

  return (
    <div className="grid grid-2" style={{ alignItems: 'start' }}>
      <div className="card">
        <h2>Reception Check-In</h2>
        {msg && <div className="alert alert-ok">{msg}</div>}
        {err && <div className="alert alert-err">{err}</div>}
        <form onSubmit={handleCheckIn} className="grid" style={{ gap: 10 }}>
          <input required value={guestName} onChange={(e) => setGuestName(e.target.value)} placeholder="Guest / Family Name (e.g., RAM Family)" />
          <input required value={phoneNumber} onChange={(e) => setPhoneNumber(e.target.value)} placeholder="Phone Number (+91-...)" />
          <div className="row">
            <input type="number" min="1" max="12" value={partySize} onChange={(e) => setPartySize(e.target.value)} style={{ maxWidth: 110 }} />
            <select value={journeyType} onChange={(e) => setJourneyType(e.target.value)}>
              <option value="SELF_SERVICE">Self-Service (RAM — QR)</option>
              <option value="ASSISTED">Staff-Assisted (SHAM — No Phone)</option>
            </select>
          </div>
          <select value={tableId} onChange={(e) => setTableId(e.target.value)}>
            <option value="">Assign Table Later (Guest picks via QR)</option>
            {available.map((t) => (
              <option key={t.id} value={t.id}>{t.tableCode} — {t.zone} ({t.capacity} seats)</option>
            ))}
          </select>
          <div className="row">
            <button type="submit" className="btn btn-primary">Check In &amp; Generate Visit ID</button>
            <button type="button" className="btn btn-outline" onClick={addWaitlist}>Add to Waiting List</button>
          </div>
        </form>

        {createdQr && (
          <div className="card" style={{ marginTop: 14, background: '#f5f3ff', borderColor: '#c4b5fd' }}>
            <strong>QR Token Generated for {createdQr.visitCode}</strong>
            <div style={{ fontFamily: 'monospace', margin: '6px 0', wordBreak: 'break-all' }}>{createdQr.token}</div>
            <Link to={createdQr.redeemUrl} className="btn btn-accent btn-sm">Open as Customer (Scan QR)</Link>
          </div>
        )}

        <h3 style={{ marginTop: 20 }}>Waiting List ({waitlist.length})</h3>
        {waitlist.length === 0 ? <p className="muted">No waiting parties.</p> : waitlist.map((w) => (
          <div key={w.id} className="between" style={{ padding: '6px 0', borderBottom: '1px solid var(--border)' }}>
            <span><strong>{w.guestName}</strong> ({w.partySize}) — {w.phoneNumber}</span>
            <span className="badge badge-amber">{w.status}</span>
          </div>
        ))}
      </div>

      <div className="grid">
        <div className="card">
          <h3>Live Table Status</h3>
          <div className="grid grid-4">
            {tables.map((t) => (
              <div key={t.id} className={`table-tile ${t.status}`}>
                <strong>{t.tableCode}</strong>
                <div className="muted">{t.zone} · {t.capacity}p</div>
                <div style={{ marginTop: 6 }}><span className="badge badge-gray">{t.status}</span></div>
                {t.status === 'CLEANING' && (
                  <button className="btn btn-success btn-sm" style={{ marginTop: 8 }} onClick={() => releaseTable(t.id)}>
                    Mark Clean
                  </button>
                )}
              </div>
            ))}
          </div>
        </div>

        <div className="card">
          <h3>Active Visits ({visits.length})</h3>
          <table className="table">
            <thead>
              <tr><th>Visit ID</th><th>Guest</th><th>Journey</th><th>Table</th><th>Status</th></tr>
            </thead>
            <tbody>
              {visits.map((v) => (
                <tr key={v.id}>
                  <td><strong>{v.visitCode}</strong></td>
                  <td>{v.guestName}</td>
                  <td><span className={`badge ${v.journeyType === 'SELF_SERVICE' ? 'badge-purple' : 'badge-amber'}`}>{v.journeyType}</span></td>
                  <td>{v.table?.tableCode || '—'}</td>
                  <td>{v.status}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>
    </div>
  );
}
