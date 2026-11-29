/* ===== socket.js — notificaciones en tiempo real (WebSocket) para las pantallas internas ===== */
Rampify.socket = (() => {
  const { API_BASE_URL, WS_URL } = Rampify.CONFIG;
  let ws = null, intentos = 0, detenido = false;

  /* Indicador "En vivo" y avisos emergentes (todo con textContent: no se inserta HTML de nadie) */
  const estilo = (el, css) => { el.style.cssText = css; return el; };
  const indicador = estilo(document.createElement('div'),
    'position:fixed;left:12px;bottom:12px;z-index:9999;padding:4px 10px;border-radius:999px;font:600 12px system-ui,sans-serif;background:#fff;border:1px solid #ccc;color:#666');
  indicador.setAttribute('aria-live', 'polite');
  const pila = estilo(document.createElement('div'), 'position:fixed;right:12px;bottom:12px;z-index:9999;display:flex;flex-direction:column;gap:8px;max-width:320px');
  pila.setAttribute('role', 'status');
  document.body.append(indicador, pila);

  function estado(conectado) {
    indicador.textContent = conectado ? '● En vivo' : '○ Sin conexión en vivo';
    indicador.style.color = conectado ? '#1a7f37' : '#666';
  }
  function aviso(texto) {
    const t = estilo(document.createElement('div'), 'padding:10px 14px;border-radius:10px;background:#1f2937;color:#fff;font:500 14px system-ui,sans-serif;box-shadow:0 4px 14px rgba(0,0,0,.25)');
    t.textContent = texto;
    pila.appendChild(t);
    setTimeout(() => t.remove(), 6000);
  }

  function urlSocket(token) {
    const base = WS_URL || ((location.protocol === 'https:' ? 'wss://' : 'ws://') + location.host);
    return `${base}/ws?token=${encodeURIComponent(token)}`;
  }
  async function pedirToken() {
    const res = await fetch(`${API_BASE_URL}/api/ws/token`, { credentials: 'include' });
    if (res.status === 401 || res.status === 403) { detenido = true; return null; }   // sin sesión: no insistir
    if (!res.ok) return null;
    return (await res.json()).token;
  }
  function reconectar() {                       // reintento con espera creciente: 2, 4, 8... máx. 30 s
    if (detenido) return;
    intentos += 1;
    setTimeout(conectar, Math.min(30000, 1000 * 2 ** intentos));
  }
  async function conectar() {
    if (detenido) return;
    let token = null;
    try { token = await pedirToken(); } catch { /* red caída: se reintenta */ }
    if (!token) return reconectar();
    ws = new WebSocket(urlSocket(token));
    ws.addEventListener('open', () => { intentos = 0; estado(true); });
    ws.addEventListener('message', (event) => {
      let msg; try { msg = JSON.parse(event.data); } catch { return; }
      if (msg.tipo === 'conectado') return;
      aviso(msg.mensaje);
      // Cada pantalla decide qué refrescar escuchando este evento
      window.dispatchEvent(new CustomEvent('rampify:evento', { detail: msg }));
    });
    ws.addEventListener('close', (e) => { estado(false); if (e.code === 4401) detenido = true; reconectar(); });
  }

  estado(false);
  Rampify.ready.then(conectar).catch(() => {});
  return { cerrar() { detenido = true; if (ws) ws.close(); } };
})();