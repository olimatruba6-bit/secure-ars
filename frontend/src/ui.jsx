import { useCallback, useEffect, useState } from 'react';

export function Msg({ msg }) {
  if (!msg) return null;
  return <div className={`msg ${msg.type}`}>{msg.text}</div>;
}

export const errText = (e) => (e && e.message) || 'Request failed';

/** Loads data with a function; returns [data, reload, error]. */
export function useLoad(fn, deps = []) {
  const [data, setData] = useState(null);
  const [error, setError] = useState(null);
  // eslint-disable-next-line react-hooks/exhaustive-deps
  const reload = useCallback(() => {
    setError(null);
    return fn().then(setData).catch((e) => setError(errText(e)));
  }, deps);
  useEffect(() => { reload(); }, [reload]);
  return [data, reload, error];
}

export function Pager({ page, size, total, onPage }) {
  const pages = Math.max(1, Math.ceil(total / size));
  return (
    <div className="pager">
      <button className="secondary" disabled={page <= 0} onClick={() => onPage(page - 1)}>Previous</button>
      <span>Page {page + 1} of {pages} ({total} records)</span>
      <button className="secondary" disabled={page + 1 >= pages} onClick={() => onPage(page + 1)}>Next</button>
    </div>
  );
}

export const fmtTime = (t) => (t ? t.replace('T', ' ').slice(0, 19) : '');
export const Status = ({ s }) => <span className={`badge ${s}`}>{s}</span>;
