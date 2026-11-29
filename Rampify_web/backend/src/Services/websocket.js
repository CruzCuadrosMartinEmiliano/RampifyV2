// Notificaciones en tiempo real por WebSocket (librería "ws").
// - El navegador pide un token corto (60 s) por HTTP con su cookie de sesión y lo usa para abrir el WebSocket.
//   Así funciona igual si el frontend está en Render o en Vercel (otro dominio no recibe la cookie).
// - Todas las conexiones viven en el mismo proceso: Node atiende a muchos clientes a la vez con su ciclo de eventos
//   (sin bloquear), y emitir() hace multidifusión (broadcast) a los que correspondan por rol.
const express = require('express');
const jwt = require('jsonwebtoken');
const { WebSocketServer } = require('ws');
const { requireAuth } = require('./sesion');

const ADM = 'Administrador del sistema', EMP = 'Empleado de la asociación';
const PLATAFORMA = [ADM, EMP];
const clientes = new Map();            // socket -> { id, rol }
const LATIDO_MS = 30000;               // Render corta conexiones inactivas: se mandan pings periódicos

// ---------- Rutas HTTP ----------
const router = express.Router();
router.get('/token', requireAuth(...PLATAFORMA), (req, res) => {
  const token = jwt.sign({ id: req.usuario.id, rol: req.usuario.rol, uso: 'ws' }, process.env.JWT_SECRET, { expiresIn: 60 });
  res.json({ ok: true, token });
});
router.get('/estado', requireAuth(ADM), (req, res) => res.json({ ok: true, conectados: clientes.size }));

// ---------- Servidor WebSocket ----------
function iniciar(servidorHttp) {
  const wss = new WebSocketServer({ server: servidorHttp, path: '/ws' });

  wss.on('connection', (socket, req) => {
    let datos;
    try {
      const token = new URL(req.url, 'http://localhost').searchParams.get('token');
      datos = jwt.verify(token, process.env.JWT_SECRET);
      if (datos.uso !== 'ws') throw new Error('token inválido');
    } catch { return socket.close(4401, 'UNAUTHENTICATED'); }

    clientes.set(socket, { id: datos.id, rol: datos.rol });
    socket.vivo = true;
    console.log(`[ws] Cliente conectado (${datos.rol}). Total de clientes: ${clientes.size}`);
    socket.on('pong', () => { socket.vivo = true; });
    socket.on('error', () => {});
    socket.on('close', () => {
      clientes.delete(socket);
      console.log(`[ws] Cliente desconectado. Total de clientes: ${clientes.size}`);
    });
    socket.send(JSON.stringify({ tipo: 'conectado', mensaje: 'Conexión en tiempo real establecida', datos: {}, fecha: new Date().toISOString() }));
  });

  const latido = setInterval(() => {
    for (const socket of clientes.keys()) {
      if (!socket.vivo) { socket.terminate(); continue; }   // no respondió al ping anterior
      socket.vivo = false; socket.ping();
    }
  }, LATIDO_MS);
  wss.on('close', () => clearInterval(latido));
  return wss;
}

// Multidifusión: envía el evento a todos los clientes conectados cuyo rol esté en "roles".
// Nunca lanza error: una falla del socket no debe romper la petición HTTP que la originó.
function emitir(tipo, mensaje, datos = {}, roles = PLATAFORMA) {
  try {
    const payload = JSON.stringify({ tipo, mensaje, datos, fecha: new Date().toISOString() });
    let enviados = 0;
    for (const [socket, info] of clientes) {
      if (socket.readyState === socket.OPEN && roles.includes(info.rol)) { socket.send(payload); enviados += 1; }
    }
    console.log(`[ws] ${tipo}: enviado a ${enviados} de ${clientes.size} cliente(s)`);
    return enviados;
  } catch (e) { console.error('[ws] error al emitir:', e.message); return 0; }
}

module.exports = { router, iniciar, emitir };