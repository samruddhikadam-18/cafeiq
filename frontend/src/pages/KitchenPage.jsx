import React, { useEffect, useState } from 'react';
import { api } from '../api.js';

export default function KitchenPage({ lastEvent }) {
  const [tickets, setTickets] = useState([]);
  const [msg, setMsg] = useState('');

  async function refresh() {
    setTickets(await api.kitchenQueue(true));
  }

  useEffect(() => { refresh(); }, [lastEvent]);

  async function transition(ticket, status, delayed) {
    await api.updateTicket(ticket.id, { status, delayed });
    setMsg(`${ticket.ticketCode} updated${status ? ` → ${status}` : ''}`);
    await refresh();
  }

  const groups = [
    { key: 'CONFIRMED', title: 'New Orders (Confirmed)', badge: 'badge-purple' },
    { key: 'PREPARING', title: 'Preparing', badge: 'badge-amber' },
    { key: 'READY', title: 'Ready for Waiter Pickup', badge: 'badge-green' },
  ];

  return (
    <div>
      <h2>Chef / Kitchen Order Ticket (KOT) Board</h2>
      {msg && <div className="alert alert-ok">{msg}</div>}
      <div className="grid grid-3">
        {groups.map((g) => {
          const items = tickets.filter((t) => t.status === g.key);
          return (
            <div key={g.key} className="card">
              <div className="between" style={{ marginBottom: 12 }}>
                <h3 style={{ margin: 0 }}>{g.title}</h3>
                <span className={`badge ${g.badge}`}>{items.length}</span>
              </div>
              {items.length === 0 ? <p className="muted">Queue empty</p> : items.map((t) => (
                <div key={t.id} className="card" style={{ padding: 12, marginBottom: 10, background: t.delayed ? '#fef2f2' : '#faf9fc' }}>
                  <div className="between">
                    <strong>{t.ticketCode} · Table {t.tableCode}</strong>
                    {t.delayed && <span className="badge badge-red">DELAYED</span>}
                  </div>
                  <div className="muted" style={{ margin: '6px 0' }}>
                    {t.order?.items?.map((i) => `${i.quantity}x ${i.menuItemName}`).join(', ')}
                  </div>
                  <div className="muted" style={{ marginBottom: 8 }}>
                    ETA: {t.estimatedMinutes} min · {t.visit?.visitCode}
                  </div>
                  {t.assignedWaiter && (
                    <div className="muted" style={{ marginBottom: 8 }}>
                      Waiter: <strong>{t.assignedWaiter.fullName}</strong>
                    </div>
                  )}
                  <div className="row">
                    {g.key === 'CONFIRMED' && (
                      <button className="btn btn-primary btn-sm" onClick={() => transition(t, 'PREPARING', false)}>
                        Accept &amp; Cook
                      </button>
                    )}
                    {g.key === 'PREPARING' && (
                      <button className="btn btn-success btn-sm" onClick={() => transition(t, 'READY', false)}>
                        Mark Ready
                      </button>
                    )}
                    {g.key === 'READY' && (
                      <button className="btn btn-outline btn-sm" onClick={() => transition(t, 'SERVED', false)}>
                        Mark Served
                      </button>
                    )}
                    {g.key !== 'READY' && (
                      <button className="btn btn-danger btn-sm" onClick={() => transition(t, null, !t.delayed)}>
                        {t.delayed ? 'Clear Delay' : 'Flag Delay'}
                      </button>
                    )}
                  </div>
                </div>
              ))}
            </div>
          );
        })}
      </div>
    </div>
  );
}
