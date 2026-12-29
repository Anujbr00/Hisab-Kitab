// Inject into the WebView on https://desktop.khatabook.com AFTER the user has logged in.
// Read-only: it sends GET requests only. The token never leaves the WebView.
(async () => {
  const API = 'https://api.khatabook.com';
  const send = (msg) => {
    const s = JSON.stringify(msg);
    if (window.ReactNativeWebView) window.ReactNativeWebView.postMessage(s);
    else if (window.flutter_inappwebview) window.flutter_inappwebview.callHandler('khata', s);
    else if (window.LenaDena) window.LenaDena.onMessage(s); // Android @JavascriptInterface
    else {
      // Browser console (phone testing): log a short summary and save the data as a file.
      if (msg.type !== 'done') return console.log(msg.type, msg.book || msg.message || '');
      const people = msg.books.flatMap((b) => b.people);
      console.log('done', people.length, 'people', people.reduce((n, p) => n + p.entries.length, 0), 'entries');
      const sum = (xs) => xs.reduce((n, p) => n + p.balancePaise, 0) / 100;
      console.log('You will give', sum(people.filter((p) => p.balancePaise > 0)),
        '| You will get', -sum(people.filter((p) => p.balancePaise < 0)));
      const a = document.createElement('a');
      a.href = URL.createObjectURL(new Blob([s], { type: 'application/json' }));
      a.download = 'khatabook-export.json';
      document.body.appendChild(a);
      a.click();
      a.remove();
    }
  };
  const req = (r) => new Promise((ok, no) => { r.onsuccess = () => ok(r.result); r.onerror = () => no(r.error); });

  // The web app keeps {user_id, token, phone} in IndexedDB.
  async function findToken() {
    for (const { name } of await indexedDB.databases()) {
      const db = await req(indexedDB.open(name));
      try {
        for (const store of db.objectStoreNames) {
          const rows = await req(db.transaction(store).objectStore(store).getAll(null, 5));
          const u = rows.find((r) => r && r.token && r.user_id);
          if (u) return u.token;
        }
      } finally { db.close(); }
    }
    throw new Error('Not logged in yet');
  }

  async function get(path, params, token) {
    const res = await fetch(`${API}${path}?${new URLSearchParams(params)}`, { headers: {
      'x-khatabook-token': token, 'x-kb-app-name': 'khatabook', 'x-kb-app-version': '040843',
      'x-kb-app-locale': 'en', 'x-kb-platform': 'web' } });
    if (!res.ok) throw new Error(`${path} failed: ${res.status}`);
    return res.json();
  }

  // Cursor paging on server_seq, same stop rule as Khatabook's own sync.
  async function pull(path, extra, idKey, token) {
    const rows = new Map();
    let seq = '0';
    for (;;) {
      let body = await get(path, { ...extra, server_seq: seq, limit: '100' }, token);
      if (body.status === 200 && body.data) body = body.data;
      const items = body.items || body.data;
      if (!Array.isArray(items)) throw new Error(`${path}: unexpected response`);
      if (!items.length) break;
      for (const it of items) rows.set(it[idKey], it); // latest version wins
      const next = String(items[items.length - 1].server_seq);
      if (body.returned === Number(body.total)) break;
      if (next === seq) throw new Error(`${path}: cursor stuck`);
      seq = next;
    }
    return [...rows.values()];
  }

  const live = (x) => !x.deleted && !x.is_deleted && !x.permanently_deleted;

  try {
    const token = await findToken();
    const books = (await pull('/v2/books/sync/', {}, 'book_id', token)).filter(live);
    const result = [];
    for (const b of books) {
      const q = { book_id: b.book_id };
      send({ type: 'progress', book: b.business_name });
      const people = (await pull('/v1/customers/sync/', q, 'customer_id', token)).filter(live);
      const txns = (await pull('/v1/transactions/sync/', q, 'transaction_id', token)).filter(live);
      const byPerson = new Map(people.map((p) => [p.customer_id,
        { id: p.customer_id, name: p.name, phone: p.phone || null, raw: p, entries: [], balancePaise: 0 }]));
      let orphans = 0;
      for (const t of txns) {
        const p = byPerson.get(t.customer_id);
        if (!p) { orphans++; continue; }
        const signed = Math.round(Number(t.amount) * 100);
        p.balancePaise += signed;
        p.entries.push({ id: t.transaction_id, date: t.date, amountPaise: Math.abs(signed),
          direction: signed < 0 ? 'gave' : 'got', raw: t });
      }
      result.push({ id: b.book_id, name: b.business_name, people: [...byPerson.values()], orphans });
    }
    send({ type: 'done', books: result });
  } catch (e) {
    send({ type: 'error', message: e.message });
  }
})();
