import React, { useEffect, useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { api } from '../api.js';

export default function CustomerPage({ lastEvent }) {
  const [params] = useSearchParams();
  const [qrInput, setQrInput] = useState(params.get('qr') || '');
  const [visit, setVisit] = useState(null);
  const [tables, setTables] = useState([]);
  const [menu, setMenu] = useState([]);
  const [cart, setCart] = useState([]);
  const [orders, setOrders] = useState([]);
  const [bill, setBill] = useState(null);
  const [msg, setMsg] = useState('');
  const [err, setErr] = useState('');
  const [chatInput, setChatInput] = useState('');
  const [budget, setBudget] = useState(300);
  const [chat, setChat] = useState([
    { from: 'bot', text: 'Hi! Ask me for budget combos (e.g. "spicy under ₹300"), Surprise Me, or check your order status.' }
  ]);
  const [suggestedItems, setSuggestedItems] = useState([]);
  const [rating, setRating] = useState(5);
  const [comment, setComment] = useState('');
  const [receipt, setReceipt] = useState(null);

  useEffect(() => {
    const q = params.get('qr');
    if (q) {
      redeem(q);
    } else {
      const savedVisitId = localStorage.getItem('cafeiq_active_visit_id');
      if (savedVisitId) {
        loadVisitContext(Number(savedVisitId)).catch(() => localStorage.removeItem('cafeiq_active_visit_id'));
      }
    }
    api.listMenu().then(setMenu).catch(() => {});
  }, []);

  useEffect(() => {
    if (visit?.id && lastEvent) {
      loadVisitContext(visit.id).catch(() => {});
    }
  }, [lastEvent]);

  async function redeem(token) {
    setErr('');
    setMsg('');
    try {
      const res = await api.redeemQr(token.trim());
      localStorage.setItem('cafeiq_guest_session', res.sessionToken);
      localStorage.setItem('cafeiq_active_visit_id', String(res.visit.id));
      setVisit(res.visit);
      setMsg(`Welcome ${res.visit.guestName}! Visit ID: ${res.visit.visitCode}`);
      await loadVisitContext(res.visit.id);
    } catch (e) {
      setErr(e.message);
    }
  }

  async function loadVisitContext(visitId) {
    const [v, t, o, b, m] = await Promise.all([
      api.getVisit(visitId),
      api.availableTables(),
      api.visitOrders(visitId),
      api.getBill(visitId),
      api.listMenu(),
    ]);
    setVisit(v);
    setTables(t);
    setOrders(o);
    setBill(b);
    setMenu(m);
  }

  async function selectTable(tableId) {
    setErr('');
    try {
      const v = await api.assignTable(visit.id, tableId);
      setVisit(v);
      setMsg(`Table ${v.table?.tableCode} assigned!`);
      await loadVisitContext(visit.id);
    } catch (e) {
      setErr(e.message);
    }
  }

  function addToCart(item) {
    setCart((prev) => {
      const found = prev.find((p) => p.id === item.id);
      if (found) return prev.map((p) => p.id === item.id ? { ...p, qty: p.qty + 1 } : p);
      return [...prev, { ...item, qty: 1 }];
    });
  }

  function updateQty(id, delta) {
    setCart((prev) => prev.map((p) => p.id === id ? { ...p, qty: p.qty + delta } : p).filter((p) => p.qty > 0));
  }

  async function placeOrder(source = 'CUSTOMER_SELF_SERVICE') {
    if (!cart.length) return;
    setErr('');
    try {
      const order = await api.placeOrder({
        visitId: visit.id,
        source,
        items: cart.map((c) => ({ menuItemId: c.id, quantity: c.qty })),
        idempotencyKey: `cust-${visit.id}-${Date.now()}`,
      });
      setCart([]);
      setMsg(`Order ${order.orderCode} confirmed & sent to kitchen!`);
      await loadVisitContext(visit.id);
    } catch (e) {
      setErr(e.message);
    }
  }

  async function sendChat(customMsg, surprise = false) {
    const text = customMsg || chatInput.trim();
    if (!text) return;
    setChat((c) => [...c, { from: 'user', text }]);
    if (!customMsg) setChatInput('');
    try {
      const res = await api.aiChat({
        message: text,
        role: 'CUSTOMER',
        visitId: visit?.id,
        budget,
        surprise,
      });
      setChat((c) => [...c, { from: 'bot', text: `[${res.agent}] ${res.message}` }]);
      if (Array.isArray(res.items) && res.items.length) setSuggestedItems(res.items);
    } catch (e) {
      setChat((c) => [...c, { from: 'bot', text: `AI error: ${e.message}` }]);
    }
  }

  async function payOnline() {
    setErr('');
    try {
      const payment = await api.initiatePayment({
        visitId: visit.id,
        method: 'ONLINE_UPI',
        idempotencyKey: `pay-online-${visit.id}-${Date.now()}`,
      });
      await api.verifyPayment(payment.id);
      const rcpt = await api.checkout(visit.id);
      setReceipt(rcpt);
      setMsg('Payment verified & visit closed! Thank you for dining with CafeIQ.');
      localStorage.removeItem('cafeiq_active_visit_id');
      await loadVisitContext(visit.id);
    } catch (e) {
      setErr(e.message);
    }
  }

  async function sendFeedback() {
    try {
      await api.submitFeedback({
        visitId: visit.id,
        rating,
        comment,
        source: 'CUSTOMER_APP',
      });
      setMsg('Thank you for your feedback!');
      setComment('');
    } catch (e) {
      setErr(e.message);
    }
  }

  const cartTotal = cart.reduce((sum, c) => sum + Number(c.price) * c.qty, 0);

  if (!visit) {
    return (
      <div className="card" style={{ maxWidth: 520, margin: '40px auto' }}>
        <h2>Scan QR / Redeem Guest Token</h2>
        <p className="muted">Enter the single-use QR token generated at Reception to start your self-service visit.</p>
        {err && <div className="alert alert-err">{err}</div>}
        <div className="row">
          <input value={qrInput} onChange={(e) => setQrInput(e.target.value)} placeholder="QR-xxxxxxxx..." />
          <button className="btn btn-primary" onClick={() => redeem(qrInput)} disabled={!qrInput.trim()}>
            Access Visit
          </button>
        </div>
      </div>
    );
  }

  return (
    <div>
      {msg && <div className="alert alert-ok">{msg}</div>}
      {err && <div className="alert alert-err">{err}</div>}

      <div className="card between" style={{ marginBottom: 18 }}>
        <div>
          <h2 style={{ marginBottom: 4 }}>Welcome, {visit.guestName}</h2>
          <div className="muted">
            Visit ID: <strong>{visit.visitCode}</strong> · Status: <span className="badge badge-purple">{visit.status}</span> ·{' '}
            Table: <strong>{visit.table ? visit.table.tableCode : 'Not Selected'}</strong>
          </div>
        </div>
        <button className="btn btn-outline btn-sm" onClick={() => {
          localStorage.removeItem('cafeiq_active_visit_id');
          localStorage.removeItem('cafeiq_guest_session');
          setVisit(null);
        }}>
          Exit Session
        </button>
      </div>

      {!visit.table && visit.status !== 'CLOSED' && (
        <div className="card" style={{ marginBottom: 18 }}>
          <h3>1. Select a Vacant Table</h3>
          <div className="grid grid-4">
            {tables.map((t) => (
              <div key={t.id} className="table-tile AVAILABLE" onClick={() => selectTable(t.id)}>
                <strong>{t.tableCode}</strong>
                <div className="muted">{t.zone} · {t.capacity} seats</div>
              </div>
            ))}
          </div>
        </div>
      )}

      <div className="grid grid-2" style={{ alignItems: 'start' }}>
        <div>
          <div className="card" style={{ marginBottom: 18 }}>
            <h3>🤖 AI Food &amp; Order Assistant</h3>
            <div className="chat-box">
              {chat.map((m, idx) => (
                <div key={idx} className={`chat-msg ${m.from === 'user' ? 'chat-user' : 'chat-bot'}`}>{m.text}</div>
              ))}
            </div>
            <div className="row" style={{ marginBottom: 8 }}>
              <label className="muted" style={{ whiteSpace: 'nowrap' }}>Budget: ₹{budget}</label>
              <input type="range" min="150" max="800" step="50" value={budget} onChange={(e) => setBudget(Number(e.target.value))} />
            </div>
            <div className="row">
              <input
                value={chatInput}
                onChange={(e) => setChatInput(e.target.value)}
                onKeyDown={(e) => e.key === 'Enter' && sendChat()}
                placeholder='Ask: "Suggest something spicy under 300"'
              />
              <button className="btn btn-primary btn-sm" onClick={() => sendChat()}>Send</button>
              <button className="btn btn-accent btn-sm" onClick={() => sendChat(`Surprise me within ₹${budget}`, true)}>Surprise Me</button>
              <button className="btn btn-outline btn-sm" onClick={() => sendChat('Where is my order?')}>Order Status</button>
            </div>
            {suggestedItems.length > 0 && (
              <div className="row" style={{ marginTop: 10 }}>
                {suggestedItems.map((it) => (
                  <button key={it.id} className="btn btn-outline btn-sm" onClick={() => addToCart(it)}>
                    + {it.name} (₹{it.price})
                  </button>
                ))}
              </div>
            )}
          </div>

          <h3>Digital Menu</h3>
          <div className="grid grid-2">
            {menu.map((item) => (
              <div key={item.id} className="card" style={{ padding: 14 }}>
                {item.imageUrl && <img src={item.imageUrl} alt={item.name} className="menu-img" />}
                <div className="between">
                  <strong>{item.name}</strong>
                  <span className="badge badge-purple">₹{item.price}</span>
                </div>
                <p className="muted" style={{ margin: '6px 0' }}>{item.description}</p>
                <div className="between">
                  <div className="row" style={{ gap: 4 }}>
                    <span className={`badge ${item.available ? 'badge-green' : 'badge-red'}`}>
                      {item.available ? `${item.maxServings} left` : 'Out'}
                    </span>
                    {item.spicyLevel > 0 && <span className="badge badge-amber">{'🌶'.repeat(item.spicyLevel)}</span>}
                  </div>
                  <button className="btn btn-primary btn-sm" disabled={!item.available || visit.status === 'CLOSED'} onClick={() => addToCart(item)}>
                    Add
                  </button>
                </div>
              </div>
            ))}
          </div>
        </div>

        <div className="grid">
          <div className="card">
            <h3>Your Cart ({cart.reduce((s, c) => s + c.qty, 0)})</h3>
            {cart.length === 0 ? <p className="muted">Cart is empty. Add dishes from the menu or AI assistant.</p> : (
              <>
                {cart.map((c) => (
                  <div key={c.id} className="between" style={{ padding: '6px 0', borderBottom: '1px solid var(--border)' }}>
                    <div><strong>{c.name}</strong><div className="muted">₹{c.price} each</div></div>
                    <div className="row">
                      <button className="btn btn-outline btn-sm" onClick={() => updateQty(c.id, -1)}>-</button>
                      <span>{c.qty}</span>
                      <button className="btn btn-outline btn-sm" onClick={() => updateQty(c.id, 1)}>+</button>
                    </div>
                  </div>
                ))}
                <div className="between" style={{ marginTop: 12 }}>
                  <strong>Subtotal: ₹{cartTotal.toFixed(2)}</strong>
                  <button className="btn btn-success" onClick={() => placeOrder('CUSTOMER_SELF_SERVICE')}>Place Order</button>
                </div>
              </>
            )}
          </div>

          <div className="card">
            <h3>Live Order Tracking</h3>
            {orders.length === 0 ? <p className="muted">No orders yet.</p> : orders.map((o) => (
              <div key={o.id} style={{ padding: '10px 0', borderBottom: '1px solid var(--border)' }}>
                <div className="between">
                  <strong>{o.orderCode}</strong>
                  <span className="badge badge-amber">{o.status}</span>
                </div>
                <div className="muted">{o.items?.map((i) => `${i.quantity}x ${i.menuItemName}`).join(', ')}</div>
                <div className="muted">Source: {o.source} · Total: ₹{o.totalAmount}</div>
              </div>
            ))}
          </div>

          {bill && (
            <div className="card">
              <h3>Consolidated Bill</h3>
              <div className="between"><span>Subtotal</span><strong>₹{bill.subtotal}</strong></div>
              <div className="between"><span>GST (5%)</span><strong>₹{bill.taxAmount}</strong></div>
              <div className="between" style={{ fontSize: '1.15rem', marginTop: 6 }}>
                <strong>Total</strong><strong>₹{bill.totalAmount}</strong>
              </div>
              {!bill.paid && Number(bill.totalAmount) > 0 && visit.status !== 'CLOSED' && (
                <button className="btn btn-primary" style={{ width: '100%', marginTop: 12 }} onClick={payOnline}>
                  Pay Online (UPI Sandbox) &amp; Checkout
                </button>
              )}
              {bill.paid && <div className="alert alert-ok" style={{ marginTop: 10 }}>PAID — Thank you!</div>}
              {receipt && <div className="muted" style={{ marginTop: 6 }}>Receipt generated at {receipt.closedAt}</div>}
            </div>
          )}

          <div className="card">
            <h3>Rate Your Visit</h3>
            <div className="row" style={{ marginBottom: 8 }}>
              {[1, 2, 3, 4, 5].map((n) => (
                <button key={n} className={`btn btn-sm ${rating >= n ? 'btn-accent' : 'btn-outline'}`} onClick={() => setRating(n)}>★ {n}</button>
              ))}
            </div>
            <textarea rows={2} value={comment} onChange={(e) => setComment(e.target.value)} placeholder="Tell us how we did..." />
            <button className="btn btn-primary btn-sm" style={{ marginTop: 8 }} onClick={sendFeedback}>Submit Rating</button>
          </div>
        </div>
      </div>
    </div>
  );
}
