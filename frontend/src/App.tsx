import { Link, NavLink, Route, Routes } from 'react-router-dom';
import { useAuth } from './auth/AuthContext';
import { ProtectedRoute } from './components/ProtectedRoute';
import { ApplyPage } from './pages/ApplyPage';
import { ChangePinPage } from './pages/ChangePinPage';
import { CardControlsPage } from './pages/CardControlsPage';
import { DashboardPage } from './pages/DashboardPage';
import { EditApplicationPage } from './pages/EditApplicationPage';
import { LoginPage } from './pages/LoginPage';
import { AdminCardServicePage } from './pages/AdminCardServicePage';
import { StatusPage } from './pages/StatusPage';
import { AssistantPage } from './pages/AssistantPage';
import { MyCardsPage } from './pages/MyCardsPage';

export default function App() {
  const { session, isCustomer, isAdmin, logout } = useAuth();
  return (
    <>
      <header className="topbar">
        <Link to="/" className="brand">Z Bank</Link>
        {session && (
          <nav>
            <NavLink to="/" end>Home</NavLink>
            {(isCustomer || isAdmin) && <NavLink to="/apply">Apply</NavLink>}
            {isCustomer && <NavLink to="/cards">My cards</NavLink>}
            {isAdmin && <NavLink to="/admin/card-service">Card service</NavLink>}
            <NavLink to="/assistant">AI assistant</NavLink>
          </nav>
        )}
        <span className="spacer" />
        {session && (
          <>
            <span className="user">{session.username}</span>
            <button className="secondary" onClick={logout}>Sign out</button>
          </>
        )}
      </header>
      <main>
        <Routes>
          <Route path="/login" element={<LoginPage />} />
          <Route path="/assistant" element={<ProtectedRoute><AssistantPage /></ProtectedRoute>} />
          <Route path="/" element={<ProtectedRoute><DashboardPage /></ProtectedRoute>} />
          <Route path="/apply" element={<ProtectedRoute><ApplyPage /></ProtectedRoute>} />
          <Route path="/applications/:id/edit" element={<ProtectedRoute adminOnly><EditApplicationPage /></ProtectedRoute>} />
          <Route path="/applications/:id" element={<ProtectedRoute><StatusPage /></ProtectedRoute>} />
          <Route path="/change-pin" element={<ProtectedRoute customerOnly><ChangePinPage /></ProtectedRoute>} />
          <Route path="/cards" element={<ProtectedRoute customerOnly><MyCardsPage /></ProtectedRoute>} />
          <Route path="/admin/card-service" element={<ProtectedRoute adminOnly><AdminCardServicePage /></ProtectedRoute>} />
          <Route path="/cards/:applicationId" element={<ProtectedRoute customerOnly><CardControlsPage /></ProtectedRoute>} />
          <Route path="*" element={<div className="card"><h1>Page not found</h1><Link to="/">Go home</Link></div>} />
        </Routes>
      </main>
    </>
  );
}
