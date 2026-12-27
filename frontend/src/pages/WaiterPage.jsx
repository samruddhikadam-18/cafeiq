import React, { useEffect, useState } from 'react';
import { api } from '../api.js';

export default function WaiterPage({ lastEvent }) {
  const [visits, setVisits] = useState([]);
  const [menu, setMenu] = useState([]);
  const [queue, setQueue] = useState([]);
  const [selectedVisitId, setSelectedVisitId] = useState('');
  const [cart, setCart] = useState([]);
  const [fbRating, setFbRating] = useState(5);
  const [fbComment, setFbComment] = useState('');
  const [msg, setMsg] = useState('');
  const [err, setErr] = useState('');

  async function refresh() {
    const [v, m, q] = await Promise.all([
      api.listVisits(true),
      api.listMenu(),
      api.kitchenQueue(true),
    ]);
    setVisits(v);
    setMenu(m);
    setQueue(q);
    if (!selectedVisitId && v.length > 0) setSelectedVisitId(String(v[0].id));
  }

  useEffect(() => { refresh(); }, [lastEvent]);

  function addItem(item) {
    setCart((prev) => {
      const f = prev.find((p) => p.id === item.id);
      if (f) return prev.map((p) => p.id === item.id ? { ...p, qty: p.qty + 1 } : p);
      return [...prev, { ...item, qty: 1 }];
    });
  }

  async function submitWaiterOrder() {
    if (!selectedVisitId || !cart.length) return;
    setErr('');
    try {
      const o = await api.placeOrder({
        visitId: Number(selectedVisitId),
        source: 'WAITER_ASSISTED',
        items: cart.map((c) => ({ menuItemId: c.id, quantity: c.qty })),
        idempotencyKey: `waiter-${selectedVisitId}-${Date.now()}`,
      });
      setCart([]);
      setMsg(`Assisted order ${o.orderCode} placed!`);
      await refresh();
    } catch (e) {
      setErr(e.message);
    }
  }

  async function confirmDelivered(ticketId) {
    await api.updateTicket(ticketId, { status: 'SERVED' });
    setMsg('Order marked SERVED!');
    await refresh();
  }

  async function submitAssistedFeedback() {
    if (!selectedVisitId) return;
    await api.submitFeedback({
      visitId: Number(selectedVisitId),
      rating: fbRating,
      comment: fbComment,
      source: 'STAFF_ASSISTED',
    });
    setFbComment('');
    setMsg('Staff-assisted feedback recorded!');
  }

  const readyTickets = queue.filter((t) => t.status === 'READY');

  return (
    <div className="grid grid-2" style={{ alignItems: 'start' }}>
      <div className="card">
        <h2>Waiter Assisted Ordering (SHAM &amp; Add-ons)</h2>
        {msg && <div className="alert alert-ok">{msg}</div>}
        {err && <div className="alert alert-err">{err}</div>}

        <label className="muted">Select Active Visit</label>
        <select value={selectedVisitId} onChange={(e) => setSelectedVisitId(e.target.value)} style={{ marginBottom: 12 }}>
          <option value="">-- Choose Visit --</option>
          {visits.map((v) => (
            <option key={v.id} value={v.id}>
              {v.visitCode} · {v.guestName} ({v.table?.tableCode || 'No Table'}) [{v.journeyType}]
            </option>
          ))}
        </select>

        <div className="grid grid-2" style={{ gap: 10 }}>
          {menu.map((item) => (
            <div key={item.id} className="between" style={{ padding: 10, border: '1px solid var(--border)', borderRadius: 10 }}>
              <div>
                <strong style={{ fontSize: '0.88rem' }}>{item.name}</strong>
                <div className="muted">₹{item.price} · {item.available ? `${item.maxServings} left` : 'Out'}</div>
              </div>
              <button className="btn btn-primary btn-sm" disabled={!item.available} onClick={() => addItem(item)}>+</button>
            </div>
          ))}
        </div>

        <div style={{ marginTop: 14, borderTop: '1px solid var(--border)', paddingTop: 12 }}>
          <strong>Order Tray ({cart.reduce((s, c) => s + c.qty, 0)} items)</strong>
          {cart.map((c) => (
            <div key={c.id} className="between muted">
              <span>{c.qty}x {c.name}</span>
              <span>₹{(c.qty * Number(c.price)).toFixed(2)}</span>
            </div>
          ))}
          <button className="btn btn-success" style={{ marginTop: 10, width: '100%' }} disabled={!cart.length || !selectedVisitId} onClick={submitWaiterOrder}>
            Place Waiter-Assisted Order
          </button>
        </div>
      </div>

      <div className="grid">
        <div className="card">
          <h3>Ready for Pickup Queue ({readyTickets.length})</h3>
          {readyTickets.length === 0 ? <p className="muted">No orders waiting for pickup.</p> : readyTickets.map((t) => (
            <div key={t.id} className="between" style={{ padding: '10px 0', borderBottom: '1px solid var(--border)' }}>
              <div>
                <strong>{t.ticketCode} · Table {t.tableCode}</strong>
                <div className="muted">Assigned: {t.assignedWaiter?.fullName || 'Unassigned'}</div>
                <div className="muted">{t.order?.items?.map((i) => `${i.quantity}x ${i.menuItemName}`).join(', ')}</div>
              </div>
              <button className="btn btn-success btn-sm" onClick={() => confirmDelivered(t.id)}>Mark Served</button>
            </div>
          ))}
        </div>

        <div className="card">
          <h3>Staff-Assisted Feedback</h3>
          <div className="row" style={{ marginBottom: 8 }}>
            {[1, 2, 3, 4, 5].map((n) => (
              <button key={n} className={`btn btn-sm ${fbRating >= n ? 'btn-accent' : 'btn-outline'}`} onClick={() => setFbRating(n)}>★ {n}</button>
            ))}
          </div>
          <textarea rows={2} value={fbComment} onChange={(e) => setFbComment(e.target.value)} placeholder="Customer feedback notes..." />
          <button className="btn btn-primary btn-sm" style={{ marginTop: 8 }} onClick={submitAssistedFeedback}>Record Feedback</button>
        </div>
      </div>
    </div>
  );
}
