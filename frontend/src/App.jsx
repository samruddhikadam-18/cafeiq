import React, { useEffect, useState } from 'react';
import { NavLink, Route, Routes } from 'react-router-dom';
import { subscribeEvents } from './api.js';
import StaffGate, { getStaffUser } from './components/StaffGate.jsx';
import HomePage from './pages/HomePage.jsx';
import CustomerPage from './pages/CustomerPage.jsx';
import ReceptionPage from './pages/ReceptionPage.jsx';
import WaiterPage from './pages/WaiterPage.jsx';
import KitchenPage from './pages/KitchenPage.jsx';
import CashierPage from './pages/CashierPage.jsx';
import OwnerPage from './pages/OwnerPage.jsx';

export default function App() {
  const [liveCount, setLiveCount] = useState(0);
  const [lastEvent, setLastEvent] = useState(null);
  const [staffUser, setStaffUser] = useState(getStaffUser());

  useEffect(() => {
    const es = subscribeEvents((type, data) => {
      setLiveCount((c) => c + 1);
      setLastEvent({ type, data, at: new Date().toLocaleTimeString() });
    });
    return () => es.close();
  }, []);

  function logout() {
    localStorage.removeItem('cafeiq_staff_token');
    localStorage.removeItem('cafeiq_staff_user');
    setStaffUser(null);
  }

  return (
    <>
      <header className="topbar">
        <NavLink to="/" className="brand">
          <span>☕ CafeIQ</span>
          <span className="brand-badge">AGENTIC AI</span>
        </NavLink>
        <nav className="nav-links">
          <NavLink to="/" end className="nav-link">Home</NavLink>
          <NavLink to="/customer" className="nav-link">Customer (RAM)</NavLink>
          <NavLink to="/staff/reception" className="nav-link">Reception</NavLink>
          <NavLink to="/staff/waiter" className="nav-link">Waiter (SHAM)</NavLink>
          <NavLink to="/staff/kitchen" className="nav-link">Kitchen</NavLink>
          <NavLink to="/staff/cashier" className="nav-link">Cashier</NavLink>
          <NavLink to="/owner" className="nav-link">Owner</NavLink>
        </nav>
        <div className="row" style={{ gap: 8 }}>
          {staffUser && (
            <button className="btn btn-outline btn-sm" style={{ color: 'white', borderColor: 'rgba(255,255,255,0.4)' }} onClick={logout}>
              {staffUser.role} · Logout
            </button>
          )}
          <div className="badge badge-green" title={lastEvent ? `${lastEvent.type} at ${lastEvent.at}` : 'Connected'}>
            ● LIVE ({liveCount})
          </div>
        </div>
      </header>

      <main className="container">
        <Routes>
          <Route path="/" element={<HomePage />} />
          <Route path="/customer" element={<CustomerPage lastEvent={lastEvent} />} />
          <Route path="/staff/reception" element={
            <StaffGate allowedRoles={['RECEPTIONIST']} title="Reception" onLogin={setStaffUser}>
              <ReceptionPage lastEvent={lastEvent} />
            </StaffGate>
          } />
          <Route path="/staff/waiter" element={
            <StaffGate allowedRoles={['WAITER']} title="Waiter" onLogin={setStaffUser}>
              <WaiterPage lastEvent={lastEvent} />
            </StaffGate>
          } />
          <Route path="/staff/kitchen" element={
            <StaffGate allowedRoles={['CHEF']} title="Kitchen" onLogin={setStaffUser}>
              <KitchenPage lastEvent={lastEvent} />
            </StaffGate>
          } />
          <Route path="/staff/cashier" element={
            <StaffGate allowedRoles={['CASHIER']} title="Cashier" onLogin={setStaffUser}>
              <CashierPage lastEvent={lastEvent} />
            </StaffGate>
          } />
          <Route path="/owner" element={
            <StaffGate allowedRoles={['OWNER']} title="Owner Dashboard" onLogin={setStaffUser}>
              <OwnerPage lastEvent={lastEvent} />
            </StaffGate>
          } />
        </Routes>
      </main>
    </>
  );
}
