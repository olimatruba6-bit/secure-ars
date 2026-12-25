import { api } from '../api.js';
import { Status, useLoad } from '../ui.jsx';

export default function Student() {
  const [profile] = useLoad(() => api('/api/students/me'));
  const [rows, , error] = useLoad(() => api('/api/students/me/enrollments'));

  return (
    <main>
      <h1>My records</h1>
      {profile && (
        <div className="card">
          <h2>Profile</h2>
          <table><tbody>
            <tr><th>Student ID</th><td>{profile.studentId}</td></tr>
            <tr><th>Name</th><td>{profile.fullName}</td></tr>
            <tr><th>National ID</th><td>{profile.nationalId}</td></tr>
            <tr><th>Date of birth</th><td>{profile.dob}</td></tr>
            <tr><th>Phone</th><td>{profile.phone}</td></tr>
          </tbody></table>
        </div>
      )}
      <div className="card">
        <h2>My enrolments and published grades</h2>
        {error && <div className="msg err">{error}</div>}
        <table>
          <thead><tr><th>Course</th><th>Title</th><th>Credits</th><th>Term</th><th>Section status</th><th>Grade</th></tr></thead>
          <tbody>
            {(rows || []).map((r) => (
              <tr key={r.enrollmentId}>
                <td>{r.courseCode}</td><td>{r.courseTitle}</td><td>{r.creditHours}</td><td>{r.term}</td>
                <td><Status s={r.status} /></td>
                <td>{r.status === 'PUBLISHED' ? r.grade : <span className="muted">not published</span>}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </main>
  );
}
