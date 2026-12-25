import { useState } from 'react';
import { api, qs } from '../api.js';
import { Pager, fmtTime, useLoad } from '../ui.jsx';

export default function Auditor() {
  const [tab, setTab] = useState('events');
  return (
    <main>
      <h1>Security auditor (read-only)</h1>
      <div className="tabs">
        <button className={tab === 'events' ? 'active' : ''} onClick={() => setTab('events')}>Security events</button>
        <button className={tab === 'grades' ? 'active' : ''} onClick={() => setTab('grades')}>Grade-change log</button>
      </div>
      {tab === 'events' ? <Events /> : <GradeAudit />}
    </main>
  );
}

function Events() {
  const [type, setType] = useState('');
  const [outcome, setOutcome] = useState('');
  const [actor, setActor] = useState('');
  const [page, setPage] = useState(0);
  const [data, , error] = useLoad(() => api(`/api/auditor/events${qs({ type, outcome, actor, page, size: 20 })}`), [type, outcome, actor, page]);
  return (
    <div className="card">
      <div className="row">
        <label>Type
          <select value={type} onChange={(e) => { setType(e.target.value); setPage(0); }}>
            <option value="">All</option><option>LOGIN</option><option>LOGOUT</option><option>ACCOUNT_LOCKED</option>
            <option>ACCESS_DENIED</option><option>GRADE_CHANGE</option><option>ACCOUNT_STATUS</option>
          </select></label>
        <label>Outcome
          <select value={outcome} onChange={(e) => { setOutcome(e.target.value); setPage(0); }}>
            <option value="">All</option><option>SUCCESS</option><option>FAILURE</option><option>DENIED</option>
          </select></label>
        <label>Actor (exact)<input value={actor} onChange={(e) => { setActor(e.target.value); setPage(0); }} maxLength={100} /></label>
      </div>
      {error && <div className="msg err">{error}</div>}
      <table>
        <thead><tr><th>Time</th><th>Actor</th><th>Type</th><th>Outcome</th><th>IP</th><th>Details</th></tr></thead>
        <tbody>
          {data && data.items.map((e) => (
            <tr key={e.eventId}><td>{fmtTime(e.eventTime)}</td><td>{e.actor}</td><td>{e.eventType}</td>
              <td><span className={`badge ${e.outcome}`}>{e.outcome}</span></td><td>{e.sourceIp}</td><td>{e.details}</td></tr>
          ))}
        </tbody>
      </table>
      {data && <Pager page={data.page} size={data.size} total={data.total} onPage={setPage} />}
    </div>
  );
}

function GradeAudit() {
  const [page, setPage] = useState(0);
  const [data, , error] = useLoad(() => api(`/api/auditor/grade-audit${qs({ page, size: 20 })}`), [page]);
  return (
    <div className="card">
      {error && <div className="msg err">{error}</div>}
      <table>
        <thead><tr><th>Time</th><th>Enrolment</th><th>Old</th><th>New</th><th>Actor</th><th>Reason</th></tr></thead>
        <tbody>
          {data && data.items.map((g) => (
            <tr key={g.eventId}><td>{fmtTime(g.eventTime)}</td><td>{g.enrollmentId}</td><td>{g.oldGrade ?? '-'}</td><td>{g.newGrade ?? '-'}</td><td>{g.actor}</td><td>{g.reason}</td></tr>
          ))}
        </tbody>
      </table>
      {data && <Pager page={data.page} size={data.size} total={data.total} onPage={setPage} />}
    </div>
  );
}
