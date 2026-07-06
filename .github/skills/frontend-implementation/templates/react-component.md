import React, { useEffect, useState } from 'react';
import { ApiClient, OrderResponse, ProblemDetail } from './typed-api-client';

const api = new ApiClient(import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080');

export const OrderList: React.FC<{ customerId: string }> = ({ customerId }) => {
  const [orders, setOrders] = useState<OrderResponse[]>([]);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState<ProblemDetail | null>(null);

  useEffect(() => {
    let mounted = true;
    setLoading(true);
    api.listOrders(customerId)
      .then(data => {
        if (!mounted) return;
        setOrders(data);
        setError(null);
      })
      .catch((pd: ProblemDetail) => {
        if (!mounted) return;
        setError(pd);
      })
      .finally(() => {
        if (!mounted) return;
        setLoading(false);
      });

    return () => { mounted = false; };
  }, [customerId]);

  if (loading) return <div role="status">Loading orders…</div>;
  if (error) return <div role="alert">Error: {error.detail} (ID: {error.correlationId})</div>;

  return (
    <ul aria-live="polite">
      {orders.map(o => (
        <li key={o.id} data-e2e={`order-${o.id}`}>
          <strong>{o.id}</strong> — ${o.totalPrice.toFixed(2)}
        </li>
      ))}
    </ul>
  );
};

