import React, { useEffect, useState } from 'react';
import { api } from '../api.js';

export default function CashierPage({ lastEvent }) {
  const [visits, setVisits] = useState([]);
  const [payments, setPayments] = useState([]);
  const [selectedBill, setSelectedBill] = useState(null);
  const [msg, setMsg] = useState('');
  const [err, setErr] = useState('');

  async function refresh() {
    const [v, p] = await Promise.all([api.listVisits(true), api.listPayments()]);
    setVisits(v);
    setPayments(p);
  }

  useEffect(() => { refresh(); }, [lastEvent]);

  async function viewBill(visitId) {
    setErr('');
    try {
      setSelectedBill(await api.getBill(visitId));
    } catch (e) {
      setErr(e.message);
    }
  }

  async function collectCashAndClose(visitId) {
    setErr('');
    try {
      const payment = await api.initiatePayment({
        visitId,
        method: 'CASH',
        idempotencyKey: `cash-${visitId}-${Date.now()}`,
        notes: 'Verified at cashier desk',
      });
      await api.verifyPayment(payment.id);
      await api.checkout(visitId);
      setMsg('Cash payment verified, receipt generated, visit closed & table moved to CLEANING.');
      setSelectedBill(await api.getBill(visitId));
      await refresh();
    } catch (e) {
      setErr(e.message);
    }
  }

  async function verifyPending(paymentId, visitId) {
    setErr('');
    try {
      await api.verifyPayment(paymentId);
      await api.checkout(visitId);
      setMsg('Payment verified & visit closed!');
      await refresh();
    } catch (e) {
      setErr(e.message);
    }
  }

  return (
    <div className="grid grid-2" style={{ alignItems: 'start' }}>
      <div className="card">
        <h2>Cashier Desk — Active Visits</h2>
        {msg && <div className="alert alert-ok">{msg}</div>}
        {err && <div className="alert alert-err">{err}</div>}
        <table className="table">
          <thead><tr><th>Visit ID</th><th>Guest</th><th>Table</th><th>Status</th><th></th></tr></thead>
          <tbody>
            {visits.map((v) => (
              <tr key={v.id}>
                <td><strong>{v.visitCode}</strong></td>
                <td>{v.guestName}</td>
                <td>{v.table?.tableCode || '—'}</td>
                <td><span className="badge badge-amber">{v.status}</span></td>
                <td><button className="btn btn-primary btn-sm" onClick={() => viewBill(v.id)}>Bill</button></td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      <div className="grid">
        <div className="card">
          <h3>Consolidated Visit Bill</h3>
          {!selectedBill ? <p className="muted">Click "Bill" on any active visit to inspect charges.</p> : (
            <div>
              <div className="between">
                <strong>{selectedBill.guestName} ({selectedBill.visitCode})</strong>
                <span className={`badge ${selectedBill.paid ? 'badge-green' : 'badge-amber'}`}>
                  {selectedBill.paid ? 'PAID' : 'UNPAID'}
                </span>
              </div>
              <div className="muted" style={{ marginBottom: 10 }}>
                Table: {selectedBill.tableCode || '—'} · Orders: {selectedBill.orderCount}
              </div>
              <div className="between"><span>Subtotal</span><span>₹{selectedBill.subtotal}</span></div>
              <div className="between"><span>GST (5%)</span><span>₹{selectedBill.taxAmount}</span></div>
              <div className="between" style={{ fontSize: '1.2rem', marginTop: 8, paddingTop: 8, borderTop: '1px solid var(--border)' }}>
                <strong>Total</strong><strong>₹{selectedBill.totalAmount}</strong>
              </div>
              {!selectedBill.paid && Number(selectedBill.totalAmount) > 0 && (
                <button className="btn btn-success" style={{ width: '100%', marginTop: 12 }} onClick={() => collectCashAndClose(selectedBill.visitId)}>
                  Verify Cash Payment &amp; Close Visit
                </button>
              )}
            </div>
          )}
        </div>

        <div className="card">
          <h3>Recent Payments</h3>
          <table className="table">
            <thead><tr><th>Code</th><th>Method</th><th>Amount</th><th>Status</th><th></th></tr></thead>
            <tbody>
              {payments.slice(0, 10).map((p) => (
                <tr key={p.id}>
                  <td>{p.paymentCode}</td>
                  <td>{p.method}</td>
                  <td>₹{p.totalAmount}</td>
                  <td><span className={`badge ${p.status === 'PAID' ? 'badge-green' : 'badge-amber'}`}>{p.status}</span></td>
                  <td>
                    {p.status === 'PENDING' && (
                      <button className="btn btn-success btn-sm" onClick={() => verifyPending(p.id, p.visit.id)}>Verify</button>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>
    </div>
  );
}
