// Over Chrome's local debugging port: how long each page takes to read its own data again.
const pages = (await (await fetch('http://127.0.0.1:9222/json')).json()).filter(t => t.url.includes('page.html'));
console.log('pages alive ' + pages.length);
for (const page of pages) {
    const ms = await new Promise(done => {
        const ws = new WebSocket(page.webSocketDebuggerUrl);
        const timer = setTimeout(() => done('timeout'), 60000);
        ws.onopen = () => ws.send(JSON.stringify({id: 1, method: 'Runtime.evaluate',
            params: {expression: 'typeof touch === "function" ? touch() : "reloaded"', returnByValue: true}}));
        ws.onmessage = m => { clearTimeout(timer); done(JSON.parse(m.data).result?.result?.value); ws.close(); };
        ws.onerror = () => done('error');
    });
    console.log('chrome_wake_ms ' + ms);
}
process.exit(0);
