import React, { useEffect, useState } from 'react';
import { api } from '../api.js';

export default function OwnerPage({ lastEvent }) {
  const [summary, setSummary] = useState(null);
  const [inventory, setInventory] = useState([]);
  const [events, setEvents] = useState([]);
  const [agentLogs, setAgentLogs] = useState([]);
  const [chatInput, setChatInput] = useState('');
  const [chat, setChat] = useState([
    { from: 'bot', text: 'Ask me about today\'s sales, popular items, low stock, or customer sentiment.' }
  ]);
  const [newItem, setNewItem] = useState({ name: '', price: '', description: '', dietaryTags: 'Veg', spicyLevel: 0 });
  const [msg, setMsg] = useState('');

  async function refresh() {
    const [s, inv, ev, al] = await Promise.all([
      api.analyticsSummary(),
      api.listInventory(),
      api.recentEvents(),
      api.agentLogs(),
    ]);
    setSummary(s);
    setInventory(inv);
    setEvents(ev);
    setAgentLogs(al);
  }

  useEffect(() => { refresh(); }, [lastEvent]);

  async function restock(id, amount = 200) {
    await api.restock(id, amount);
    setMsg('Inventory restocked!');
    await refresh();
  }

  async function askAnalytics(custom) {
    const text = custom || chatInput.trim();
    if (!text) return;
    setChat((c) => [...c, { from: 'user', text }]);
    if (!custom) setChatInput('');
    const res = await api.aiChat({ message: text, role: 'OWNER' });
    setChat((c) => [...c, { from: 'bot', text: `[${res.agent}] ${res.message}` }]);
    await refresh();
  }

  async function addMenuItem(e) {
    e.preventDefault();
    await api.createMenuItem({
      name: newItem.name,
      price: Number(newItem.price),
      description: newItem.description,
      dietaryTags: newItem.dietaryTags,
      spicyLevel: Number(newItem.spicyLevel),
    });
    setNewItem({ name: '', price: '', description: '', dietaryTags: 'Veg', spicyLevel: 0 });
    setMsg('Menu item created!');
  }

  if (!summary) return <p className="muted">Loading analytics...</p>;

  const maxSold = Math.max(1, ...(summary.popularItems || []).map((i) => i.quantitySold));

  return (
    <div>
      <h2>Owner Dashboard &amp; AI Business Intelligence</h2>
      {msg && <div className="alert alert-ok">{msg}</div>}

      <div className="grid grid-4" style={{ marginBottom: 18 }}>
        <div className="kpi"><div className="label">Paid Revenue</div><div className="value">₹{summary.totalRevenue}</div></div>
        <div className="kpi"><div className="label">Total Orders</div><div className="value">{summary.totalOrders}</div></div>
        <div className="kpi"><div className="label">Average Rating</div><div className="value">{summary.averageRating} ★</div></div>
        <div className="kpi"><div className="label">Low-Stock Alerts</div><div className="value" style={{ color: summary.lowStockItems?.length ? 'var(--danger)' : 'var(--success)' }}>{summary.lowStockItems?.length || 0}</div></div>
      </div>

      <div className="grid grid-2" style={{ alignItems: 'start' }}>
        <div className="card">
          <h3>🤖 AI Analytics Agent</h3>
          <div className="chat-box">
            {chat.map((m, i) => (
              <div key={i} className={`chat-msg ${m.from === 'user' ? 'chat-user' : 'chat-bot'}`}>{m.text}</div>
            ))}
          </div>
          <div className="row">
            <input value={chatInput} onChange={(e) => setChatInput(e.target.value)} onKeyDown={(e) => e.key === 'Enter' && askAnalytics()} placeholder="Which items sold the most today?" />
            <button className="btn btn-primary btn-sm" onClick={() => askAnalytics()}>Ask</button>
          </div>
          <div className="row" style={{ marginTop: 8 }}>
            <button className="btn btn-outline btn-sm" onClick={() => askAnalytics('Which items sold the most today?')}>Top Sellers</button>
            <button className="btn btn-outline btn-sm" onClick={() => askAnalytics('What is low in stock?')}>Low Stock</button>
            <button className="btn btn-outline btn-sm" onClick={() => askAnalytics('Summarize customer feedback sentiment')}>Sentiment</button>
          </div>
        </div>

        <div className="card">
          <h3>Popular Menu Items</h3>
          {(summary.popularItems || []).length === 0 ? <p className="muted">No sales yet.</p> : (summary.popularItems || []).map((p) => (
            <div key={p.name} style={{ marginBottom: 10 }}>
              <div className="between">
                <span><strong>{p.name}</strong></span>
                <span className="muted">{p.quantitySold} sold · ₹{p.revenue}</span>
              </div>
              <div style={{ height: 8, background: '#ede9fe', borderRadius: 99, overflow: 'hidden', marginTop: 4 }}>
                <div style={{ width: `${(p.quantitySold / maxSold) * 100}%`, height: '100%', background: 'var(--primary-light)' }} />
              </div>
            </div>
          ))}
          <div className="row" style={{ marginTop: 12 }}>
            <span className="badge badge-green">Positive: {summary.sentiment?.POSITIVE || 0}</span>
            <span className="badge badge-gray">Neutral: {summary.sentiment?.NEUTRAL || 0}</span>
            <span className="badge badge-red">Negative: {summary.sentiment?.NEGATIVE || 0}</span>
          </div>
        </div>

        <div className="card">
          <h3>Inventory Stock &amp; Alerts</h3>
          <table className="table">
            <thead><tr><th>Ingredient</th><th>Available</th><th>Reserved</th><th></th></tr></thead>
            <tbody>
              {inventory.map((i) => {
                const avail = Number(i.stockQuantity) - Number(i.reservedQuantity);
                const low = avail <= Number(i.lowStockThreshold);
                return (
                  <tr key={i.id}>
                    <td><strong>{i.name}</strong> {low && <span className="badge badge-red">LOW</span>}</td>
                    <td>{avail} {i.unit}</td>
                    <td>{i.reservedQuantity} {i.unit}</td>
                    <td><button className="btn btn-outline btn-sm" onClick={() => restock(i.id, 200)}>+200</button></td>
                  </tr>
                );
              })}
            </tbody>
          </table>
        </div>

        <div className="grid">
          <div className="card">
            <h3>Add New Menu Item</h3>
            <form onSubmit={addMenuItem} className="grid" style={{ gap: 8 }}>
              <div className="row">
                <input required value={newItem.name} onChange={(e) => setNewItem({ ...newItem, name: e.target.value })} placeholder="Dish name" />
                <input required type="number" step="0.01" value={newItem.price} onChange={(e) => setNewItem({ ...newItem, price: e.target.value })} placeholder="Price (₹)" style={{ maxWidth: 120 }} />
              </div>
              <input value={newItem.description} onChange={(e) => setNewItem({ ...newItem, description: e.target.value })} placeholder="Short description" />
              <div className="row">
                <input value={newItem.dietaryTags} onChange={(e) => setNewItem({ ...newItem, dietaryTags: e.target.value })} placeholder="Tags (Veg,Spicy)" />
                <button type="submit" className="btn btn-primary btn-sm">Create</button>
              </div>
            </form>
          </div>

          <div className="card">
            <h3>AI Agent &amp; MCP Audit Logs</h3>
            {agentLogs.length === 0 ? <p className="muted">No AI tool invocations yet.</p> : agentLogs.slice(0, 6).map((l) => (
              <div key={l.id} style={{ padding: '6px 0', borderBottom: '1px solid var(--border)', fontSize: '0.84rem' }}>
                <strong>{l.agentName}</strong> → <code>{l.toolName}</code> ({l.latencyMs}ms)
                <div className="muted">{l.resultSummary}</div>
              </div>
            ))}
          </div>

          <div className="card">
            <h3>Real-Time Outbox Events</h3>
            {events.slice(0, 6).map((ev) => (
              <div key={ev.id} className="between" style={{ padding: '4px 0', borderBottom: '1px solid var(--border)', fontSize: '0.82rem' }}>
                <span className="badge badge-purple">{ev.eventType}</span>
                <span className="muted">{ev.aggregateType} #{ev.aggregateId}</span>
              </div>
            ))}
          </div>
        </div>
      </div>
    </div>
  );
}
