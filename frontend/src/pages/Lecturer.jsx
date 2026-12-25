import { useState } from 'react';
import { api } from '../api.js';
import { Msg, Status, errText, useLoad } from '../ui.jsx';

export default function Lecturer() {
  const [offerings, reloadOfferings, error] = useLoad(() => api('/api/lecturer/offerings'));
  const [selected, setSelected] = useState(null);
  const [msg, setMsg] = useState(null);
  const [students, reloadStudents] = useLoad(
    () => (selected ? api(`/api/lecturer/offerings/${selected.offeringId}/students`) : Promise.resolve(null)),
    [selected && selected.offeringId]);
  const [edits, setEdits] = useState({});

  const open = selected && selected.status === 'OPEN';

  const save = async (enrollmentId) => {
    setMsg(null);
    try {
      await api(`/api/lecturer/offerings/${selected.offeringId}/grades`, {
        method: 'POST', body: { enrollmentId, grade: Number(edits[enrollmentId]) } });
      setMsg({ type: 'ok', text: 'Grade saved' });
      setEdits((e) => { const n = { ...e }; delete n[enrollmentId]; return n; });
      reloadStudents(); reloadOfferings();
    } catch (e) { setMsg({ type: 'err', text: errText(e) }); }
  };

  const submitSection = async () => {
    setMsg(null);
    try {
      await api(`/api/lecturer/offerings/${selected.offeringId}/submit`, { method: 'POST', body: {} });
      setMsg({ type: 'ok', text: 'Section submitted: direct edits are now closed' });
      const list = await api('/api/lecturer/offerings');
      setSelected(list.find((o) => o.offeringId === selected.offeringId));
      reloadOfferings();
    } catch (e) { setMsg({ type: 'err', text: errText(e) }); }
  };

  return (
    <main>
      <h1>My sections</h1>
      {error && <div className="msg err">{error}</div>}
      <div className="card">
        <table>
          <thead><tr><th>Course</th><th>Title</th><th>Term</th><th>Status</th><th>Graded</th><th></th></tr></thead>
          <tbody>
            {(offerings || []).map((o) => (
              <tr key={o.offeringId}>
                <td>{o.courseCode}</td><td>{o.courseTitle}</td><td>{o.term}</td>
                <td><Status s={o.status} /></td><td>{o.graded} / {o.enrolled}</td>
                <td><button className="secondary" onClick={() => { setSelected(o); setMsg(null); setEdits({}); }}>Students</button></td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>

      {selected && (
        <div className="card">
          <h2>{selected.courseCode} {selected.courseTitle} <Status s={selected.status} /></h2>
          {!open && <p className="muted">Grades are closed. Changes now require a registrar-approved request.</p>}
          <Msg msg={msg} />
          <table>
            <thead><tr><th>Student ID</th><th>Name</th><th>Grade</th>{open && <th>New grade (0-100)</th>}</tr></thead>
            <tbody>
              {(students || []).map((s) => (
                <tr key={s.enrollmentId}>
                  <td>{s.studentId}</td><td>{s.fullName}</td><td>{s.grade ?? <span className="muted">-</span>}</td>
                  {open && (
                    <td>
                      <input type="number" min="0" max="100" step="0.01" style={{ width: 90 }}
                        value={edits[s.enrollmentId] ?? ''}
                        onChange={(e) => setEdits({ ...edits, [s.enrollmentId]: e.target.value })} />{' '}
                      <button disabled={edits[s.enrollmentId] === undefined || edits[s.enrollmentId] === ''}
                        onClick={() => save(s.enrollmentId)}>Save</button>
                    </td>
                  )}
                </tr>
              ))}
            </tbody>
          </table>
          {open && <p><button onClick={submitSection}>Submit section (close grade entry)</button></p>}
        </div>
      )}
    </main>
  );
}
