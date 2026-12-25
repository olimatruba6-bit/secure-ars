import { useEffect, useState } from 'react';
import { Navigate, Route, Routes, useNavigate } from 'react-router-dom';
import { api, setUnauthorizedHandler } from './api.js';
import Login from './pages/Login.jsx';
import Student from './pages/Student.jsx';
import Lecturer from './pages/Lecturer.jsx';
import Registrar from './pages/Registrar.jsx';
import Auditor from './pages/Auditor.jsx';

const HOME = { STUDENT: '/student', LECTURER: '/lecturer', REGISTRAR: '/registrar', AUDITOR: '/auditor' };

export default function App() {
  const [user, setUser] = useState(undefined);       // undefined = still checking the session
  const navigate = useNavigate();

  useEffect(() => {
    setUnauthorizedHandler(() => { setUser(null); navigate('/login'); });
    api('/api/me').then(setUser).catch(() => setUser(null));
  }, [navigate]);

  const logout = async () => {
    try { await api('/api/auth/logout', { method: 'POST', body: {} }); } catch { /* session may already be gone */ }
    setUser(null);
    navigate('/login');
  };

  if (user === undefined) return <main><p>Loading...</p></main>;

  // The server enforces every permission; these guards only choose which screen to show.
  const guard = (role, element) => (user && user.role === role ? element : <Navigate to={user ? HOME[user.role] : '/login'} replace />);

  return (
    <>
      {user && (
        <header className="top">
          <strong>Academic Records System</strong>
          <span className="who">{user.username} ({user.role.toLowerCase()})
            <button className="secondary" onClick={logout}>Log out</button>
          </span>
        </header>
      )}
      <Routes>
        <Route path="/login" element={user ? <Navigate to={HOME[user.role]} replace /> : <Login onLogin={(u) => { setUser(u); navigate(HOME[u.role]); }} />} />
        <Route path="/student" element={guard('STUDENT', <Student />)} />
        <Route path="/lecturer" element={guard('LECTURER', <Lecturer />)} />
        <Route path="/registrar" element={guard('REGISTRAR', <Registrar me={user} />)} />
        <Route path="/auditor" element={guard('AUDITOR', <Auditor />)} />
        <Route path="*" element={<Navigate to={user ? HOME[user.role] : '/login'} replace />} />
      </Routes>
    </>
  );
}
