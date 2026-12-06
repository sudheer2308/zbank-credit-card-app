import { ReactNode } from 'react';
import { Navigate, useLocation } from 'react-router-dom';
import { useAuth } from '../auth/AuthContext';

export function ProtectedRoute({ children, customerOnly = false, adminOnly = false }: { children: ReactNode; customerOnly?: boolean; adminOnly?: boolean }) {
  const { session, isCustomer, isAdmin } = useAuth();
  const location = useLocation();
  if (!session) return <Navigate to="/login" replace state={{ from: location.pathname }} />;
  if (adminOnly && !isAdmin) return <div className="panel"><h2>Administrator access required</h2><p>This page is only available to admin accounts.</p></div>;
  if (customerOnly && !isCustomer) {
    return <div className="card"><h2>Customers only</h2><p>This page is only available to customer accounts.</p></div>;
  }
  return <>{children}</>;
}
