const API_BASE = import.meta.env.VITE_API_BASE || '';

export async function apiRequest(path, options = {}) {
  const headers = { 'Content-Type': 'application/json', ...(options.headers || {}) };
  const staffToken = localStorage.getItem('cafeiq_staff_token');
  const guestToken = localStorage.getItem('cafeiq_guest_session');
  if (staffToken) headers['Authorization'] = `Bearer ${staffToken}`;
  else if (guestToken) headers['X-Guest-Session'] = guestToken;

  const res = await fetch(`${API_BASE}${path}`, {
    ...options,
    headers,
    credentials: 'include',
  });
  if (!res.ok) {
    let message = `Request failed (${res.status})`;
    try {
      const err = await res.json();
      if (err.message) message = err.message;
    } catch {}
    throw new Error(message);
  }
  const text = await res.text();
  return text ? JSON.parse(text) : null;
}

export const api = {
  // Visits & QR
  listVisits: (activeOnly = false) => apiRequest(`/api/visits?activeOnly=${activeOnly}`),
  getVisit: (id) => apiRequest(`/api/visits/${id}`),
  checkIn: (data) => apiRequest('/api/visits', { method: 'POST', body: JSON.stringify(data) }),
  generateQr: (visitId) => apiRequest(`/api/visits/${visitId}/qr-token`, { method: 'POST' }),
  redeemQr: (token) => apiRequest('/api/guest-sessions/redeem', { method: 'POST', body: JSON.stringify({ token }) }),
  assignTable: (visitId, tableId) => apiRequest(`/api/visits/${visitId}/table`, { method: 'POST', body: JSON.stringify({ tableId }) }),
  waitingList: () => apiRequest('/api/visits/waiting-list'),
  addWaiting: (data) => apiRequest('/api/visits/waiting-list', { method: 'POST', body: JSON.stringify(data) }),

  // Tables
  listTables: () => apiRequest('/api/tables'),
  availableTables: () => apiRequest('/api/tables/available'),
  releaseTable: (id) => apiRequest(`/api/tables/${id}/release`, { method: 'POST' }),

  // Menu & Inventory
  listCategories: () => apiRequest('/api/menu/categories'),
  listMenu: (includeInactive = false) => apiRequest(`/api/menu?includeInactive=${includeInactive}`),
  createMenuItem: (data) => apiRequest('/api/menu/items', { method: 'POST', body: JSON.stringify(data) }),
  listInventory: () => apiRequest('/api/inventory'),
  lowStock: () => apiRequest('/api/inventory/low-stock'),
  restock: (id, quantity) => apiRequest(`/api/inventory/${id}/restock`, { method: 'POST', body: JSON.stringify({ quantity }) }),

  // Orders & Kitchen
  placeOrder: (data) => apiRequest('/api/orders', { method: 'POST', body: JSON.stringify(data) }),
  visitOrders: (visitId) => apiRequest(`/api/visits/${visitId}/orders`),
  cancelOrder: (orderId) => apiRequest(`/api/orders/${orderId}/cancel`, { method: 'POST' }),
  kitchenQueue: (activeOnly = false) => apiRequest(`/api/kitchen/queue?activeOnly=${activeOnly}`),
  updateTicket: (id, data) => apiRequest(`/api/kitchen/tickets/${id}/status`, { method: 'PATCH', body: JSON.stringify(data) }),

  // Staff
  listStaff: () => apiRequest('/api/staff'),

  // Billing & Payments
  getBill: (visitId) => apiRequest(`/api/visits/${visitId}/bill`),
  listPayments: () => apiRequest('/api/payments'),
  initiatePayment: (data) => apiRequest('/api/payments', { method: 'POST', body: JSON.stringify(data) }),
  verifyPayment: (id) => apiRequest(`/api/payments/${id}/verify`, { method: 'POST', body: JSON.stringify({}) }),
  checkout: (visitId) => apiRequest(`/api/visits/${visitId}/checkout`, { method: 'POST' }),

  // Feedback, Analytics, Events, AI
  submitFeedback: (data) => apiRequest('/api/feedback', { method: 'POST', body: JSON.stringify(data) }),
  listFeedback: () => apiRequest('/api/feedback'),
  analyticsSummary: () => apiRequest('/api/analytics/summary'),
  recentEvents: () => apiRequest('/api/events'),
  agentLogs: () => apiRequest('/api/agent-logs'),
  aiChat: (data) => apiRequest('/api/ai/chat', { method: 'POST', body: JSON.stringify(data) }),
  aiRecommend: (data) => apiRequest('/api/ai/recommend', { method: 'POST', body: JSON.stringify(data) }),
  login: (username, password) => apiRequest('/api/auth/login', { method: 'POST', body: JSON.stringify({ username, password }) }),
};

export function subscribeEvents(onEvent) {
  const es = new EventSource(`${API_BASE}/api/events/stream`);
  const types = [
    'VisitCreated', 'TableAssigned', 'TableReleased', 'OrderConfirmed',
    'OrderCancelled', 'InventoryReserved', 'PreparationStarted',
    'OrderReady', 'WaiterAssigned', 'OrderServed', 'PaymentVerified',
    'VisitClosed', 'LowStockAlert'
  ];
  types.forEach((t) => {
    es.addEventListener(t, (e) => {
      try { onEvent(t, JSON.parse(e.data)); } catch {}
    });
  });
  return es;
}
