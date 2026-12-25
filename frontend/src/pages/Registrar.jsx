import { useState } from 'react';
import { api, qs } from '../api.js';
import { Msg, Pager, Status, errText, fmtTime, useLoad } from '../ui.jsx';

const TABS = ['Students', 'Courses', 'Sections', 'Grade changes', 'Accounts'];

export default function Registrar({ me }) {
  const [tab, setTab] = useState(TABS[0]);
  return (
    <main>
      <h1>Registrar</h1>
      <div className="tabs">
        {TABS.map((t) => <button key={t} className={t === tab ? 'active' : ''} onClick={() => setTab(t)}>{t}</button>)}
      </div>
      {tab === 'Students' && <StudentsTab />}
      {tab === 'Courses' && <CoursesTab />}
      {tab === 'Sections' && <SectionsTab />}
      {tab === 'Grade changes' && <GradeChangesTab />}
      {tab === 'Accounts' && <AccountsTab me={me} />}
    </main>
  );
}

/* ------------------------------------------------------------------ students */
function StudentsTab() {
  const [q, setQ] = useState('');
  const [sort, setSort] = useState('id');
  const [dir, setDir] = useState('asc');
  const [page, setPage] = useState(0);
  const [data, reload, error] = useLoad(() => api(`/api/registrar/students${qs({ q, sort, dir, page, size: 15 })}`), [q, sort, dir, page]);
  const empty = { fullName: '', nationalId: '', dob: '', phone: '' };
  const [form, setForm] = useState(empty);
  const [editId, setEditId] = useState(null);
  const [msg, setMsg] = useState(null);

  const save = async (e) => {
    e.preventDefault();
    setMsg(null);
    const body = { ...form, phone: form.phone || null };
    try {
      if (editId) await api(`/api/registrar/students/${editId}`, { method: 'PUT', body });
      else await api('/api/registrar/students', { method: 'POST', body });
      setMsg({ type: 'ok', text: editId ? 'Student updated' : 'Student created' });
      setForm(empty); setEditId(null); reload();
    } catch (err) { setMsg({ type: 'err', text: errText(err) + (err.fields ? ` (${err.fields.join(', ')})` : '') }); }
  };
  const sortBy = (key) => { if (sort === key) setDir(dir === 'asc' ? 'desc' : 'asc'); else { setSort(key); setDir('asc'); } setPage(0); };

  return (
    <>
      <div className="card">
        <div className="row"><label>Search by name<input value={q} onChange={(e) => { setQ(e.target.value); setPage(0); }} maxLength={50} /></label></div>
        {error && <div className="msg err">{error}</div>}
        <table>
          <thead><tr>
            <th className="sortable" onClick={() => sortBy('id')}>ID {sort === 'id' ? (dir === 'asc' ? '▲' : '▼') : ''}</th>
            <th className="sortable" onClick={() => sortBy('name')}>Name {sort === 'name' ? (dir === 'asc' ? '▲' : '▼') : ''}</th>
            <th>National ID</th>
            <th className="sortable" onClick={() => sortBy('dob')}>Date of birth {sort === 'dob' ? (dir === 'asc' ? '▲' : '▼') : ''}</th>
            <th>Phone</th><th></th></tr></thead>
          <tbody>
            {data && data.items.map((s) => (
              <tr key={s.studentId}>
                <td>{s.studentId}</td><td>{s.fullName}</td><td>{s.nationalId}</td><td>{s.dob}</td><td>{s.phone}</td>
                <td><button className="secondary" onClick={() => { setEditId(s.studentId); setForm({ fullName: s.fullName, nationalId: s.nationalId, dob: s.dob, phone: s.phone || '' }); }}>Edit</button></td>
              </tr>
            ))}
          </tbody>
        </table>
        {data && <Pager page={data.page} size={data.size} total={data.total} onPage={setPage} />}
      </div>
      <div className="card">
        <h2>{editId ? `Edit student ${editId}` : 'New student'}</h2>
        <form onSubmit={save} className="row">
          <label>Full name<input value={form.fullName} onChange={(e) => setForm({ ...form, fullName: e.target.value })} maxLength={100} required /></label>
          <label>National ID (10 digits)<input value={form.nationalId} onChange={(e) => setForm({ ...form, nationalId: e.target.value })} pattern="[0-9]{10}" required /></label>
          <label>Date of birth<input type="date" value={form.dob} onChange={(e) => setForm({ ...form, dob: e.target.value })} required /></label>
          <label>Phone (07xxxxxxxx)<input value={form.phone} onChange={(e) => setForm({ ...form, phone: e.target.value })} pattern="07[0-9]{8}" /></label>
          <button>{editId ? 'Update' : 'Create'}</button>
          {editId && <button type="button" className="secondary" onClick={() => { setEditId(null); setForm(empty); }}>Cancel</button>}
        </form>
        <Msg msg={msg} />
      </div>
    </>
  );
}

/* ------------------------------------------------------------------ courses */
function CoursesTab() {
  const [q, setQ] = useState('');
  const [sort, setSort] = useState('code');
  const [page, setPage] = useState(0);
  const [data, reload, error] = useLoad(() => api(`/api/registrar/courses${qs({ q, sort, page, size: 15 })}`), [q, sort, page]);
  const empty = { code: '', title: '', creditHours: 3 };
  const [form, setForm] = useState(empty);
  const [editId, setEditId] = useState(null);
  const [msg, setMsg] = useState(null);

  const save = async (e) => {
    e.preventDefault();
    setMsg(null);
    const body = { ...form, creditHours: Number(form.creditHours) };
    try {
      if (editId) await api(`/api/registrar/courses/${editId}`, { method: 'PUT', body });
      else await api('/api/registrar/courses', { method: 'POST', body });
      setMsg({ type: 'ok', text: 'Saved' }); setForm(empty); setEditId(null); reload();
    } catch (err) { setMsg({ type: 'err', text: errText(err) }); }
  };

  return (
    <>
      <div className="card">
        <div className="row">
          <label>Search<input value={q} onChange={(e) => { setQ(e.target.value); setPage(0); }} maxLength={50} /></label>
          <label>Sort by
            <select value={sort} onChange={(e) => setSort(e.target.value)}>
              <option value="code">Code</option><option value="title">Title</option><option value="credits">Credit hours</option>
            </select>
          </label>
        </div>
        {error && <div className="msg err">{error}</div>}
        <table>
          <thead><tr><th>Code</th><th>Title</th><th>Credits</th><th></th></tr></thead>
          <tbody>
            {data && data.items.map((c) => (
              <tr key={c.courseId}><td>{c.code}</td><td>{c.title}</td><td>{c.creditHours}</td>
                <td><button className="secondary" onClick={() => { setEditId(c.courseId); setForm({ code: c.code, title: c.title, creditHours: c.creditHours }); }}>Edit</button></td></tr>
            ))}
          </tbody>
        </table>
        {data && <Pager page={data.page} size={data.size} total={data.total} onPage={setPage} />}
      </div>
      <div className="card">
        <h2>{editId ? 'Edit course' : 'New course'}</h2>
        <form onSubmit={save} className="row">
          <label>Code<input value={form.code} onChange={(e) => setForm({ ...form, code: e.target.value })} maxLength={12} pattern="[A-Za-z0-9]+" required /></label>
          <label>Title<input value={form.title} onChange={(e) => setForm({ ...form, title: e.target.value })} maxLength={120} required /></label>
          <label>Credit hours<input type="number" min="1" max="6" value={form.creditHours} onChange={(e) => setForm({ ...form, creditHours: e.target.value })} required /></label>
          <button>{editId ? 'Update' : 'Create'}</button>
          {editId && <button type="button" className="secondary" onClick={() => { setEditId(null); setForm(empty); }}>Cancel</button>}
        </form>
        <Msg msg={msg} />
      </div>
    </>
  );
}

/* ------------------------------------------------------------------ sections + enrolments */
function SectionsTab() {
  const [status, setStatus] = useState('');
  const [rows, reload, error] = useLoad(() => api(`/api/registrar/offerings${qs({ status })}`), [status]);
  const [courses] = useLoad(() => api('/api/registrar/courses?size=50&sort=code'));
  const [lecturers] = useLoad(() => api('/api/registrar/lecturers'));
  const [form, setForm] = useState({ courseId: '', lecturerId: '', term: '2026-1', sectionNo: 1 });
  const [sel, setSel] = useState(null);
  const [enrolled, reloadEnrolled] = useLoad(
    () => (sel ? api(`/api/registrar/offerings/${sel.offeringId}/enrollments`) : Promise.resolve(null)), [sel && sel.offeringId]);
  const [studentId, setStudentId] = useState('');
  const [msg, setMsg] = useState(null);

  const run = async (fn, okText) => {
    setMsg(null);
    try { await fn(); setMsg({ type: 'ok', text: okText }); reload(); reloadEnrolled(); }
    catch (e) { setMsg({ type: 'err', text: errText(e) }); }
  };

  const create = (e) => { e.preventDefault(); run(() => api('/api/registrar/offerings', { method: 'POST',
    body: { courseId: Number(form.courseId), lecturerId: Number(form.lecturerId), term: form.term, sectionNo: Number(form.sectionNo) } }), 'Section created'); };

  return (
    <>
      <div className="card">
        <div className="row"><label>Status
          <select value={status} onChange={(e) => setStatus(e.target.value)}>
            <option value="">All</option><option>OPEN</option><option>SUBMITTED</option><option>PUBLISHED</option>
          </select></label></div>
        {error && <div className="msg err">{error}</div>}
        <Msg msg={msg} />
        <table>
          <thead><tr><th>ID</th><th>Course</th><th>Lecturer</th><th>Term</th><th>Sec.</th><th>Status</th><th></th></tr></thead>
          <tbody>
            {(rows || []).map((o) => (
              <tr key={o.offeringId}>
                <td>{o.offeringId}</td><td>{o.courseCode} {o.courseTitle}</td><td>{o.lecturerName}</td><td>{o.term}</td><td>{o.sectionNo}</td>
                <td><Status s={o.status} /></td>
                <td>
                  <button className="secondary" onClick={() => { setSel(o); setMsg(null); }}>Enrolments</button>{' '}
                  {o.status === 'SUBMITTED' && <button onClick={() => run(() => api(`/api/registrar/offerings/${o.offeringId}/publish`, { method: 'POST', body: {} }), 'Section published')}>Publish</button>}
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      <div className="card">
        <h2>New section</h2>
        <form onSubmit={create} className="row">
          <label>Course
            <select value={form.courseId} onChange={(e) => setForm({ ...form, courseId: e.target.value })} required>
              <option value="">Select...</option>
              {courses && courses.items.map((c) => <option key={c.courseId} value={c.courseId}>{c.code} {c.title}</option>)}
            </select></label>
          <label>Lecturer
            <select value={form.lecturerId} onChange={(e) => setForm({ ...form, lecturerId: e.target.value })} required>
              <option value="">Select...</option>
              {(lecturers || []).map((l) => <option key={l.lecturerId} value={l.lecturerId}>{l.fullName}</option>)}
            </select></label>
          <label>Term (YYYY-n)<input value={form.term} onChange={(e) => setForm({ ...form, term: e.target.value })} pattern="[0-9]{4}-[1-3]" required /></label>
          <label>Section no.<input type="number" min="1" max="99" value={form.sectionNo} onChange={(e) => setForm({ ...form, sectionNo: e.target.value })} required /></label>
          <button>Create</button>
        </form>
      </div>

      {sel && (
        <div className="card">
          <h2>Enrolments: {sel.courseCode} (section {sel.sectionNo}) <Status s={sel.status} /></h2>
          {sel.status === 'OPEN' && (
            <div className="row">
              <label>Student ID<input type="number" value={studentId} onChange={(e) => setStudentId(e.target.value)} /></label>
              <button disabled={!studentId} onClick={() => run(() => api('/api/registrar/enrollments', { method: 'POST', body: { studentId: Number(studentId), offeringId: sel.offeringId } }), 'Student enrolled')}>Enrol</button>
            </div>
          )}
          <table>
            <thead><tr><th>Enrolment ID</th><th>Student ID</th><th>Name</th><th>Grade</th></tr></thead>
            <tbody>{(enrolled || []).map((s) => <tr key={s.enrollmentId}><td>{s.enrollmentId}</td><td>{s.studentId}</td><td>{s.fullName}</td><td>{s.grade ?? '-'}</td></tr>)}</tbody>
          </table>
        </div>
      )}
    </>
  );
}

/* ------------------------------------------------------------------ grade-change workflow */
function GradeChangesTab() {
  const [status, setStatus] = useState('PENDING');
  const [rows, reload, error] = useLoad(() => api(`/api/registrar/grade-changes${qs({ status })}`), [status]);
  const [form, setForm] = useState({ enrollmentId: '', proposedGrade: '', reason: '' });
  const [msg, setMsg] = useState(null);

  const run = async (fn, okText) => {
    setMsg(null);
    try { await fn(); setMsg({ type: 'ok', text: okText }); reload(); }
    catch (e) { setMsg({ type: 'err', text: errText(e) }); }
  };
  const create = (e) => { e.preventDefault(); run(async () => {
    await api('/api/registrar/grade-changes', { method: 'POST',
      body: { enrollmentId: Number(form.enrollmentId), proposedGrade: Number(form.proposedGrade), reason: form.reason } });
    setForm({ enrollmentId: '', proposedGrade: '', reason: '' });
  }, 'Request submitted: a different registrar must approve it'); };

  return (
    <>
      <div className="card">
        <h2>Request a change to a closed grade</h2>
        <form onSubmit={create} className="row">
          <label>Enrolment ID<input type="number" value={form.enrollmentId} onChange={(e) => setForm({ ...form, enrollmentId: e.target.value })} required /></label>
          <label>Proposed grade<input type="number" min="0" max="100" step="0.01" value={form.proposedGrade} onChange={(e) => setForm({ ...form, proposedGrade: e.target.value })} required /></label>
          <label>Reason (required)<input style={{ width: 320 }} value={form.reason} onChange={(e) => setForm({ ...form, reason: e.target.value })} minLength={5} maxLength={400} required /></label>
          <button>Submit request</button>
        </form>
        <Msg msg={msg} />
      </div>
      <div className="card">
        <div className="row"><label>Show
          <select value={status} onChange={(e) => setStatus(e.target.value)}>
            <option value="">All</option><option>PENDING</option><option>APPROVED</option><option>REJECTED</option>
          </select></label></div>
        {error && <div className="msg err">{error}</div>}
        <table>
          <thead><tr><th>#</th><th>Student</th><th>Course</th><th>Current</th><th>Proposed</th><th>Reason</th><th>Requested by</th><th>Status</th><th></th></tr></thead>
          <tbody>
            {(rows || []).map((r) => (
              <tr key={r.requestId}>
                <td>{r.requestId}</td><td>{r.studentName}</td><td>{r.courseCode}</td><td>{r.currentGrade ?? '-'}</td><td>{r.proposedGrade}</td>
                <td>{r.reason}</td><td>{r.requestedBy}<br /><span className="muted">{fmtTime(r.requestedAt)}</span></td>
                <td><span className="badge">{r.status}</span>{r.reviewedBy && <><br /><span className="muted">by {r.reviewedBy}</span></>}</td>
                <td>{r.status === 'PENDING' && <>
                  <button onClick={() => run(() => api(`/api/registrar/grade-changes/${r.requestId}/approve`, { method: 'POST', body: {} }), 'Approved and applied')}>Approve</button>{' '}
                  <button className="danger" onClick={() => run(() => api(`/api/registrar/grade-changes/${r.requestId}/reject`, { method: 'POST', body: {} }), 'Rejected')}>Reject</button>
                </>}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </>
  );
}

/* ------------------------------------------------------------------ accounts */
function AccountsTab({ me }) {
  const [q, setQ] = useState('');
  const [role, setRole] = useState('');
  const [page, setPage] = useState(0);
  const [data, reload, error] = useLoad(() => api(`/api/registrar/users${qs({ q, role, page, size: 15 })}`), [q, role, page]);
  const [msg, setMsg] = useState(null);

  const toggle = async (u) => {
    setMsg(null);
    try { await api(`/api/registrar/users/${u.userId}/active`, { method: 'PATCH', body: { active: !u.active } }); reload(); }
    catch (e) { setMsg({ type: 'err', text: errText(e) }); }
  };

  return (
    <div className="card">
      <div className="row">
        <label>Username starts with<input value={q} onChange={(e) => { setQ(e.target.value); setPage(0); }} maxLength={50} /></label>
        <label>Role
          <select value={role} onChange={(e) => { setRole(e.target.value); setPage(0); }}>
            <option value="">All</option><option>STUDENT</option><option>LECTURER</option><option>REGISTRAR</option><option>AUDITOR</option>
          </select></label>
      </div>
      {error && <div className="msg err">{error}</div>}
      <Msg msg={msg} />
      <table>
        <thead><tr><th>Username</th><th>Role</th><th>Active</th><th>Failed logins</th><th>Locked until</th><th></th></tr></thead>
        <tbody>
          {data && data.items.map((u) => (
            <tr key={u.userId}>
              <td>{u.username}</td><td>{u.role}</td><td>{u.active ? 'yes' : 'no'}</td><td>{u.failedAttempts}</td><td>{fmtTime(u.lockedUntil)}</td>
              <td>{u.userId !== me.userId && <button className={u.active ? 'danger' : ''} onClick={() => toggle(u)}>{u.active ? 'Disable' : 'Enable'}</button>}</td>
            </tr>
          ))}
        </tbody>
      </table>
      {data && <Pager page={data.page} size={data.size} total={data.total} onPage={setPage} />}
    </div>
  );
}
