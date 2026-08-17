/**
 * ═══════════════════════════════════════════════════════════════════════════
 * TIKSTICK INTERACTIVE PROTOTYPE ENGINE (v2.0)
 * 8 Navigable Screens + Phone Mockup + Synchronized Presenter Architecture
 * ═══════════════════════════════════════════════════════════════════════════
 */

// ── 1. GLOBAL STATE & STICKERS DATA ──────────────────────────────────────────

const state = {
  currentScreen: 1,
  totalScreens: 8,
  soundEnabled: true,
  isAutoTouring: false,
  tourInterval: null,
  packName: "Virales TikTok 2026 🔥",
  packAuthor: "TikStick • @mariana",
  selectedStickerIds: new Set(),
  currentFilter: 'all',
  extractionTimer: null
};

// 18 Sample stickers with rich metadata, emoji previews, and animations
const STICKERS_DATA = [
  { id: 'st_1', title: 'Capybara Chill', emoji: '🐹', category: 'memes', isAnim: true, animClass: 'anim-wiggle', isNew: true, tags: ['capybara', 'chill'] },
  { id: 'st_2', title: 'Gatito Shock', emoji: '🐱', category: 'memes', isAnim: true, animClass: 'anim-bounce', isNew: true, tags: ['gatos', 'shock'] },
  { id: 'st_3', title: 'Fuego Viral', emoji: '🔥', category: 'reacciones', isAnim: true, animClass: 'anim-pulse', isNew: false, tags: ['hype', 'viral'] },
  { id: 'st_4', title: 'Pepe Dance', emoji: '🐸', category: 'memes', isAnim: true, animClass: 'anim-wiggle', isNew: true, tags: ['pepe', 'dance'] },
  { id: 'st_5', title: 'Brillos Magic', emoji: '✨', category: 'reacciones', isAnim: true, animClass: 'anim-spin-slow', isNew: false, tags: ['magic', 'glitter'] },
  { id: 'st_6', title: 'Perrito Hype', emoji: '🐶', category: 'memes', isAnim: true, animClass: 'anim-bounce', isNew: true, tags: ['perro', 'happy'] },
  { id: 'st_7', title: 'Palta / Avocado', emoji: '🥑', category: 'memes', isAnim: true, animClass: 'anim-pulse', isNew: false, tags: ['food', 'cute'] },
  { id: 'st_8', title: 'Calavera LOL', emoji: '💀', category: 'reacciones', isAnim: true, animClass: 'anim-wiggle', isNew: false, tags: ['dead', 'laugh'] },
  { id: 'st_9', title: 'Pikachu Wow', emoji: '⚡', category: 'reacciones', isAnim: true, animClass: 'anim-bounce', isNew: true, tags: ['bolt', 'shock'] },
  { id: 'st_10', title: 'Alien Dance', emoji: '👽', category: 'memes', isAnim: true, animClass: 'anim-wiggle', isNew: false, tags: ['space', 'groove'] },
  { id: 'st_11', title: 'Corazón Neón', emoji: '💖', category: 'reacciones', isAnim: true, animClass: 'anim-pulse', isNew: false, tags: ['love', 'neon'] },
  { id: 'st_12', title: 'Panda Comilón', emoji: '🐼', category: 'memes', isAnim: true, animClass: 'anim-bounce', isNew: true, tags: ['panda', 'bamboo'] },
  { id: 'st_13', title: 'Llama Fiesta', emoji: '🦙', category: 'memes', isAnim: true, animClass: 'anim-wiggle', isNew: false, tags: ['llama', 'party'] },
  { id: 'st_14', title: 'Cohete Moon', emoji: '🚀', category: 'reacciones', isAnim: true, animClass: 'anim-pulse', isNew: false, tags: ['rocket', 'boost'] },
  { id: 'st_15', title: 'Mono Tapaojos', emoji: '🙈', category: 'reacciones', isAnim: false, animClass: '', isNew: false, tags: ['cringe', 'cute'] },
  { id: 'st_16', title: 'Café Espresso', emoji: '☕', category: 'reacciones', isAnim: false, animClass: '', isNew: false, tags: ['coffee', 'mood'] },
  { id: 'st_17', title: 'Dino Rugido', emoji: '🦖', category: 'memes', isAnim: true, animClass: 'anim-wiggle', isNew: true, tags: ['rawr', 'dino'] },
  { id: 'st_18', title: 'Trofeo Éxito', emoji: '🏆', category: 'reacciones', isAnim: false, animClass: '', isNew: false, tags: ['win', 'champion'] }
];

// Initialize all 18 stickers selected by default
STICKERS_DATA.forEach(s => state.selectedStickerIds.add(s.id));

// ── 2. PRESENTER NOTES & PHILOSOPHY REPOSITORY ───────────────────────────────

const SCREEN_NOTES = {
  1: {
    title: "1. Splash — Identidad Cyber-Neón y Propuesta de Valor",
    purpose: "Generar impacto visual instantáneo alineado con la estética juvenil y vibrante de TikTok, comunicando en menos de 2 segundos qué hace la app.",
    comfortPhilosophy: "Cero fricción inicial: El usuario no tiene que registrarse con formularios ni configurar códecs. 3 promesas claras eliminan toda duda de complejidad.",
    threeTapsStep: "Punto de partida: El botón 'Comenzar Ahora' lleva directamente al selector de origen sin pantallas intermedias innecesarias.",
    techDetails: "Implementado con Jetpack Compose (SplashScreen.kt) usando InfiniteTransition para el pulso de neón y OnboardingPreferences para salto inteligente de bienvenida.",
    codeRef: "com.tikstick.app.ui.splash.SplashScreen.kt"
  },
  2: {
    title: "2. Home — Los 3 Orígenes Claros",
    purpose: "Permitir al usuario elegir de dónde vienen sus stickers con máxima claridad jerárquica: ⭐ Mis Favoritos (Recomendado), 🔗 Desde un Enlace, o 🎬 Crear desde Video.",
    comfortPhilosophy: "Comodidad visual: Se destaca la opción 'Mis Favoritos' como la más rápida (1 toque). Las tarjetas usan iconos grandes, colores distintivos y etiquetas explicativas.",
    threeTapsStep: "Toque 1 de 3: El usuario elige de qué fuente quiere extraer stickers.",
    techDetails: "Mapea con HomeScreen.kt. Soporta Deep Linking mediante Android Intent.ACTION_SEND para cuando el usuario 'Comparte' directamente desde la app de TikTok.",
    codeRef: "com.tikstick.app.MainActivity.kt → handleIncomingIntent()"
  },
  3: {
    title: "3. TikTok WebView Seguro — Privacidad Blindada",
    purpose: "Autenticación segura en la web oficial de TikTok para acceder a la lista privada de stickers marcados como favoritos por el usuario.",
    comfortPhilosophy: "Tranquilidad total: Se destaca prominentemente el escudo de seguridad. La app NUNCA lee contraseñas ni publica nada; solo extrae los stickers favoritos ya guardados.",
    techDetails: "TikTokLoginWebViewContainer usa CookieManager con Keystore local. Detecta automáticamente la aparición de la cookie 'sessionid' para avanzar sin requerir confirmaciones manuales.",
    threeTapsStep: "Toque 1 (Alternativa Favoritos): Iniciar sesión una sola vez y presionar 'Sincronizar mis Favoritos'.",
    codeRef: "com.tikstick.app.ui.favorites.ConnectTikTokScreen.kt"
  },
  4: {
    title: "4. Entrada de Enlace — Extracción por Comentarios",
    purpose: "Permitir pegar cualquier enlace corto o largo de TikTok (vm.tiktok.com o tiktok.com/@user/video/...) para inspeccionar stickers en sus comentarios.",
    comfortPhilosophy: "Detección inteligente: El botón '📋 Pegar' lee el portapapeles con un clic. Muestra de inmediato la tarjeta del video con miniaturas para confirmar que es el video correcto.",
    threeTapsStep: "Toque 1 (Alternativa Enlace): Pegar URL ➔ Botón 'Escanear y Extraer'.",
    techDetails: "Usa TikTokUrlParser.kt con regex para normalizar URLs y resolver redirecciones HTTP 302 de enlaces cortos.",
    codeRef: "com.tikstick.app.core.tiktok.TikTokUrlParser.kt"
  },
  5: {
    title: "5. Extracción Animada — Radar y Pipeline Silencioso",
    purpose: "Ofrecer retroalimentación visual cautivadora durante la descarga y conversión de medios, transformando una espera de red en un momento dinámico.",
    comfortPhilosophy: "El usuario NUNCA ve 'WebP', '500 KB' o '512×512' en el flujo principal: Todo el trabajo pesado de transcodificación FFmpeg y compresión ocurre en un pipeline silencioso en segundo plano.",
    threeTapsStep: "Transición automática: Al llegar al 100% de escaneo, el usuario es transportado directamente al Grid de Selección.",
    techDetails: "TikTokCacheScanner.kt y TikTokFavoritesImporter.kt ejecutan corrutinas en Dispatchers.IO con validación de magic bytes ('WEBP', 'GIF89a') para evitar archivos corruptos.",
    codeRef: "com.tikstick.app.core.tiktok.TikTokCacheScanner.kt"
  },
  6: {
    title: "6. Grid de Selección — 18 Stickers Animados",
    purpose: "Permitir al usuario ver y elegir exactamente cuáles stickers quiere incluir en su pack de WhatsApp con previsualizaciones animadas en tiempo real.",
    comfortPhilosophy: "Interactividad fluida: Stickers con badges 'NUEVO' y 'ANIMADO', botón de 'Seleccionar Todos' instantáneo, y contador en vivo en la barra flotante inferior.",
    threeTapsStep: "Toque 2 de 3: El usuario revisa/desmarca los stickers que desea y pulsa 'Crear Pack 📦'.",
    techDetails: "StickersGrid en Jetpack Compose renderiza previews animados ligeros con LazyVerticalGrid optimizado para 60fps constantes.",
    codeRef: "com.tikstick.app.ui.components.StickerCard.kt"
  },
  7: {
    title: "7. Pack Builder — Tray Icon Automático y Alertas Inteligentes",
    purpose: "Personalización del paquete de stickers antes de enviarlo a WhatsApp con validación inteligente de reglas oficiales.",
    comfortPhilosophy: "Reglas automáticas sin fricción:\n• El Tray Icon se genera solo del primer sticker seleccionado.\n• Si eliges < 3 stickers: te avisa amablemente del mínimo de WhatsApp.\n• Si eliges > 30 stickers: te avisa que dividirá automáticamente en 2 packs sin que tengas que hacerlo a mano.",
    threeTapsStep: "Toque 3 de 3: Pulsar 'Exportar a WhatsApp 📲'.",
    techDetails: "WhatsAppExporter.kt valida requerimientos oficiales (máx 30 por pack, mín 3, icono de bandeja 96x96 PNG <50KB) antes de disparar el Intent.",
    codeRef: "com.tikstick.app.core.whatsapp.WhatsAppExporter.kt"
  },
  8: {
    title: "8. Export / Éxito WhatsApp — Simulación de Chat",
    purpose: "Confirmar el éxito de la exportación mediante una celebración visual (confeti) y una simulación real de los stickers en burbujas de WhatsApp.",
    comfortPhilosophy: "Cierre gratificante: El usuario ve inmediatamente cómo lucen sus nuevos stickers en una conversación real de WhatsApp y puede compartirlos con 1 toque.",
    threeTapsStep: "¡Meta cumplida!: En solo 3 toques, los stickers de TikTok están listos en el teclado de WhatsApp para enviar a cualquier amigo.",
    techDetails: "ContentProvider registrado con la autoridad de Stickers de WhatsApp (ACTION_ENABLE_STICKER_PACK).",
    codeRef: "com.tikstick.app.core.whatsapp.StickerContentProvider.kt"
  }
};

// ── 3. SYNTHESIZED WEB AUDIO FEEDBACK (HAPTIC SOUNDS) ─────────────────────────

class AudioFeedback {
  constructor() {
    this.ctx = null;
  }

  init() {
    if (!this.ctx) {
      const AudioCtx = window.AudioContext || window.webkitAudioContext;
      if (AudioCtx) this.ctx = new AudioCtx();
    }
  }

  playTap() {
    if (!state.soundEnabled) return;
    try {
      this.init();
      if (!this.ctx) return;
      const osc = this.ctx.createOscillator();
      const gain = this.ctx.createGain();
      osc.type = 'sine';
      osc.frequency.setValueAtTime(480, this.ctx.currentTime);
      osc.frequency.exponentialRampToValueAtTime(820, this.ctx.currentTime + 0.05);
      gain.gain.setValueAtTime(0.12, this.ctx.currentTime);
      gain.gain.exponentialRampToValueAtTime(0.01, this.ctx.currentTime + 0.05);
      osc.connect(gain);
      gain.connect(this.ctx.destination);
      osc.start();
      osc.stop(this.ctx.currentTime + 0.05);
    } catch (e) {
      // Audio context policy fallback
    }
  }

  playSuccess() {
    if (!state.soundEnabled) return;
    try {
      this.init();
      if (!this.ctx) return;
      const notes = [523.25, 659.25, 783.99, 1046.50]; // C5, E5, G5, C6
      notes.forEach((freq, idx) => {
        const osc = this.ctx.createOscillator();
        const gain = this.ctx.createGain();
        osc.type = 'triangle';
        osc.frequency.setValueAtTime(freq, this.ctx.currentTime + (idx * 0.08));
        gain.gain.setValueAtTime(0.15, this.ctx.currentTime + (idx * 0.08));
        gain.gain.exponentialRampToValueAtTime(0.001, this.ctx.currentTime + (idx * 0.08) + 0.2);
        osc.connect(gain);
        gain.connect(this.ctx.destination);
        osc.start(this.ctx.currentTime + (idx * 0.08));
        osc.stop(this.ctx.currentTime + (idx * 0.08) + 0.22);
      });
    } catch (e) {}
  }
}

const audio = new AudioFeedback();

// ── 4. NAVIGATION & SYNCHRONIZATION ENGINE ─────────────────────────────────────

function navigateTo(step) {
  if (step < 1 || step > state.totalScreens) return;
  state.currentScreen = step;
  audio.playTap();

  // 1. Update phone screen views
  document.querySelectorAll('.screen-view').forEach(view => {
    view.classList.remove('active');
  });
  const activeView = document.getElementById(`screen-${step}`);
  if (activeView) {
    activeView.classList.add('active');
    activeView.scrollTop = 0;
  }

  // 2. Update quick pills above phone
  document.querySelectorAll('#screen-pills .screen-pill').forEach(pill => {
    const pStep = parseInt(pill.getAttribute('data-screen'));
    if (pStep === step) {
      pill.classList.add('active');
      pill.scrollIntoView({ behavior: 'smooth', inline: 'nearest', block: 'nearest' });
    } else {
      pill.classList.remove('active');
    }
  });

  // 3. Update side panel tab buttons
  document.querySelectorAll('#panel-tabs .panel-tab-btn').forEach(btn => {
    const bStep = parseInt(btn.getAttribute('data-step'));
    if (bStep === step) {
      btn.classList.add('active');
    } else {
      btn.classList.remove('active');
    }
  });

  // 4. Update Presenter Notes Content
  updatePresenterNotes(step);

  // 5. Trigger screen specific lifecycle actions
  if (step === 6) {
    renderStickersGrid();
    updateSelectionMetrics();
  } else if (step === 7) {
    syncPackBuilder();
  } else if (step === 8) {
    triggerConfettiCelebration();
    audio.playSuccess();
  }
}

// Update the synchronized presenter side panel
function updatePresenterNotes(step) {
  const noteData = SCREEN_NOTES[step] || SCREEN_NOTES[1];
  
  // Header updates
  const indicatorEl = document.getElementById('notes-step-indicator');
  const titleEl = document.getElementById('notes-screen-title');
  if (indicatorEl) indicatorEl.textContent = `Paso ${step} de ${state.totalScreens}`;
  if (titleEl) titleEl.textContent = noteData.title;

  // Body content HTML
  const bodyEl = document.getElementById('panel-notes-content');
  if (bodyEl) {
    bodyEl.innerHTML = `
      <!-- Objetivo -->
      <div class="note-section">
        <span class="note-section-title">🎯 Objetivo de la Pantalla</span>
        <div class="note-card">
          <p>${noteData.purpose}</p>
        </div>
      </div>

      <!-- Filosofía Comodidad Primero -->
      <div class="note-section">
        <span class="note-section-title">🧠 Filosofía "Comodidad Primero"</span>
        <div class="note-card">
          <p>${noteData.comfortPhilosophy.replace(/\n/g, '<br>')}</p>
          <div class="highlight-box">
            ⚡ <strong>Regla clave:</strong> ${noteData.threeTapsStep}
          </div>
        </div>
      </div>

      <!-- Arquitectura Android Bajo el Capó -->
      <div class="note-section">
        <span class="note-section-title">⚙️ Bajo el Capó (Android & Kotlin)</span>
        <div class="note-card">
          <p>${noteData.techDetails}</p>
          <p style="margin-top: 8px;">
            <span class="tech-code-pill">${noteData.codeRef}</span>
          </p>
        </div>
      </div>
    `;
  }
}

// ── 5. SCREEN 4 & 5: EXTRACTION PIPELINE & RADAR SIMULATION ───────────────────

function simulatePaste() {
  audio.playTap();
  const input = document.getElementById('tiktok-link-input');
  if (input) {
    input.value = "https://vm.tiktok.com/ZM8xQ91L2/";
    showToast("Enlace de TikTok pegado desde el portapapeles 📋");
  }
}

function startExtraction(sourceType) {
  navigateTo(5);

  const counterEl = document.getElementById('extraction-counter');
  const progressFill = document.getElementById('extraction-progress-bar');
  const percentText = document.getElementById('extraction-percent-text');
  const statusText = document.getElementById('extraction-status-text');
  const logLinesEl = document.getElementById('tech-log-lines');

  if (counterEl) counterEl.textContent = '0';
  if (progressFill) progressFill.style.width = '0%';
  if (percentText) percentText.textContent = '0%';
  if (statusText) statusText.textContent = 'Iniciando escaneo...';

  const techLogs = [
    "[09:41:01] ⚡ Conectando al CDN seguro de TikTok (Akamai Edge)...",
    "[09:41:02] 🔍 Analizando comentarios y extrayendo enlaces de stickers...",
    "[09:41:02] 📦 Descargando 18 recursos multimedia en paralelo (Coroutines Dispatchers.IO)...",
    "[09:41:03] ⚙️ FFMPEG: Transcodificando secuencias a WebP animado (512x512, 30fps)...",
    "[09:41:03] 🛡️ Validando límites de WhatsApp: Tamaño de archivo < 500 KB [PASS]...",
    "[09:41:04] 🎨 Generando Tray Icon oficial de bandeja (96x96 PNG transparente)...",
    "[09:41:04] ✅ 18 stickers validados y listos en memoria caché local!"
  ];

  if (logLinesEl) {
    logLinesEl.innerHTML = `<div class="log-line">${techLogs[0]}</div>`;
  }

  let count = 0;
  const targetCount = 18;
  if (state.extractionTimer) clearInterval(state.extractionTimer);

  state.extractionTimer = setInterval(() => {
    count++;
    const percent = Math.round((count / targetCount) * 100);

    if (counterEl) counterEl.textContent = count;
    if (progressFill) progressFill.style.width = `${percent}%`;
    if (percentText) percentText.textContent = `${percent}%`;

    if (count <= 4) {
      if (statusText) statusText.textContent = 'Extrayendo stickers de TikTok...';
    } else if (count <= 12) {
      if (statusText) statusText.textContent = 'Optimizando formato animado WebP...';
    } else if (count < 18) {
      if (statusText) statusText.textContent = 'Validando compatibilidad con WhatsApp...';
    } else {
      if (statusText) statusText.textContent = '¡18 stickers listos!';
    }

    // Append log line
    const logIdx = Math.floor((count / targetCount) * (techLogs.length - 1));
    if (logLinesEl && techLogs[logIdx]) {
      logLinesEl.innerHTML += `<div class="log-line">${techLogs[logIdx]}</div>`;
      logLinesEl.scrollTop = logLinesEl.scrollHeight;
    }

    if (count >= targetCount) {
      clearInterval(state.extractionTimer);
      state.extractionTimer = null;
      audio.playSuccess();
      setTimeout(() => {
        showToast("¡18 stickers extraídos con éxito! 🎉");
        navigateTo(6);
      }, 700);
    }
  }, 140);
}

function finishExtractionInstantly() {
  if (state.extractionTimer) {
    clearInterval(state.extractionTimer);
    state.extractionTimer = null;
  }
  const counterEl = document.getElementById('extraction-counter');
  const progressFill = document.getElementById('extraction-progress-bar');
  const percentText = document.getElementById('extraction-percent-text');
  if (counterEl) counterEl.textContent = '18';
  if (progressFill) progressFill.style.width = '100%';
  if (percentText) percentText.textContent = '100%';
  audio.playSuccess();
  navigateTo(6);
}

// ── 6. SCREEN 6: STICKERS GRID & MULTI-SELECT ────────────────────────────────

function renderStickersGrid() {
  const container = document.getElementById('stickers-container');
  if (!container) return;

  const filtered = STICKERS_DATA.filter(s => {
    if (state.currentFilter === 'anim') return s.isAnim;
    if (state.currentFilter === 'memes') return s.category === 'memes';
    return true;
  });

  container.innerHTML = filtered.map(sticker => {
    const isSelected = state.selectedStickerIds.has(sticker.id);
    return `
      <div class="sticker-card ${isSelected ? 'selected' : ''}" 
           id="card-${sticker.id}" 
           onclick="toggleSticker('${sticker.id}')">
        ${sticker.isNew ? `<span class="sticker-badge badge-new">NUEVO</span>` : ''}
        ${sticker.isAnim && !sticker.isNew ? `<span class="sticker-badge badge-anim">ANIM</span>` : ''}
        <div class="sticker-checkbox">${isSelected ? '✓' : ''}</div>
        <span class="sticker-emoji-preview ${sticker.animClass}">${sticker.emoji}</span>
        <span class="sticker-name">${sticker.title}</span>
      </div>
    `;
  }).join('');

  updateSelectionMetrics();
}

function toggleSticker(id) {
  audio.playTap();
  if (state.selectedStickerIds.has(id)) {
    state.selectedStickerIds.delete(id);
  } else {
    state.selectedStickerIds.add(id);
  }
  
  const card = document.getElementById(`card-${id}`);
  if (card) {
    const isSel = state.selectedStickerIds.has(id);
    card.classList.toggle('selected', isSel);
    const cb = card.querySelector('.sticker-checkbox');
    if (cb) cb.textContent = isSel ? '✓' : '';
  }

  updateSelectionMetrics();
}

function toggleSelectAll() {
  audio.playTap();
  const allSelected = state.selectedStickerIds.size === STICKERS_DATA.length;
  
  if (allSelected) {
    state.selectedStickerIds.clear();
  } else {
    STICKERS_DATA.forEach(s => state.selectedStickerIds.add(s.id));
  }

  renderStickersGrid();
}

function filterStickers(filterType) {
  audio.playTap();
  state.currentFilter = filterType;
  
  document.querySelectorAll('.selection-actions-bar .btn-filter-pill').forEach(btn => {
    btn.classList.remove('active');
  });
  event?.target?.classList.add('active');

  renderStickersGrid();
}

function updateSelectionMetrics() {
  const count = state.selectedStickerIds.size;
  const badgeEl = document.getElementById('selected-badge-count');
  const splitHintEl = document.getElementById('pack-split-hint');
  const selectAllLbl = document.getElementById('btn-select-all-lbl');
  const proceedBtn = document.getElementById('btn-proceed-pack');

  if (badgeEl) badgeEl.textContent = count;
  
  if (selectAllLbl) {
    selectAllLbl.textContent = count === STICKERS_DATA.length ? 'Deseleccionar' : 'Seleccionar Todos';
  }

  if (splitHintEl) {
    if (count > 30) {
      splitHintEl.textContent = '⚡ Creará 2 paquetes de WhatsApp';
      splitHintEl.style.color = 'var(--neon-pink)';
    } else if (count < 3) {
      splitHintEl.textContent = '⚠️ Mínimo 3 stickers requeridos';
      splitHintEl.style.color = 'var(--neon-amber)';
    } else {
      splitHintEl.textContent = '1 paquete de WhatsApp';
      splitHintEl.style.color = 'var(--text-secondary)';
    }
  }

  if (proceedBtn) {
    if (count < 3) {
      proceedBtn.style.opacity = '0.7';
    } else {
      proceedBtn.style.opacity = '1';
    }
  }
}

// ── 7. SCREEN 7: PACK BUILDER & SMART ALERTS ENGINE ──────────────────────────

function updatePackName(newName) {
  state.packName = newName || "Mi Pack TikStick";
}

function syncPackBuilder() {
  const count = state.selectedStickerIds.size;
  const trayEmojiEl = document.getElementById('tray-icon-emoji');
  const capacityCounter = document.getElementById('capacity-counter-text');
  const capacityBar = document.getElementById('capacity-bar-fill');
  const alertContainer = document.getElementById('smart-alert-container');
  const exportBtn = document.getElementById('btn-export-whatsapp');

  // Generate Tray Icon from first selected sticker
  const firstSelectedId = Array.from(state.selectedStickerIds)[0];
  const firstSticker = STICKERS_DATA.find(s => s.id === firstSelectedId) || STICKERS_DATA[0];
  if (trayEmojiEl) {
    trayEmojiEl.textContent = firstSticker.emoji;
  }

  // Update capacity bar
  if (capacityCounter) {
    capacityCounter.textContent = `${count} / 30 stickers`;
  }

  const percent = Math.min((count / 30) * 100, 100);
  if (capacityBar) {
    capacityBar.style.width = `${percent}%`;
    capacityBar.classList.remove('bar-error', 'bar-split');
    if (count < 3) {
      capacityBar.classList.add('bar-error');
    } else if (count > 30) {
      capacityBar.classList.add('bar-split');
    }
  }

  // Smart Alerts Engine logic
  if (alertContainer) {
    if (count < 3) {
      alertContainer.innerHTML = `
        <div class="alert-item alert-warning">
          <div class="alert-icon">⚠️</div>
          <div class="alert-body">
            <strong>Mínimo 3 stickers requerido por WhatsApp</strong>
            <span>Has seleccionado ${count} sticker(s). Añade al menos ${3 - count} más para poder exportar a WhatsApp.</span>
          </div>
        </div>
      `;
      if (exportBtn) {
        exportBtn.style.opacity = '0.5';
        exportBtn.style.pointerEvents = 'none';
      }
    } else if (count > 30) {
      alertContainer.innerHTML = `
        <div class="alert-item alert-split">
          <div class="alert-icon">💡</div>
          <div class="alert-body">
            <strong>División Inteligente Automática</strong>
            <span>¡Excelente! Seleccionaste ${count} stickers. TikStick creará automáticamente <strong>2 packs</strong> ('Parte 1' de 30 y 'Parte 2' de ${count - 30}) sin ningún esfuerzo adicional.</span>
          </div>
        </div>
      `;
      if (exportBtn) {
        exportBtn.style.opacity = '1';
        exportBtn.style.pointerEvents = 'auto';
      }
    } else {
      alertContainer.innerHTML = `
        <div class="alert-item alert-success">
          <div class="alert-icon">✅</div>
          <div class="alert-body">
            <strong>¡Pack en tamaño ideal!</strong>
            <span>Contiene ${count} stickers (rango óptimo de 3 a 30 por WhatsApp). Tray icon generado y WebP optimizados.</span>
          </div>
        </div>
      `;
      if (exportBtn) {
        exportBtn.style.opacity = '1';
        exportBtn.style.pointerEvents = 'auto';
      }
    }
  }
}

// Test interactive alerts directly
function simulateSelectionCount(targetNum) {
  audio.playTap();
  state.selectedStickerIds.clear();
  
  if (targetNum <= STICKERS_DATA.length) {
    STICKERS_DATA.slice(0, targetNum).forEach(s => state.selectedStickerIds.add(s.id));
  } else {
    // Generate virtual items up to 34
    STICKERS_DATA.forEach(s => state.selectedStickerIds.add(s.id));
    for (let i = STICKERS_DATA.length + 1; i <= targetNum; i++) {
      state.selectedStickerIds.add(`virtual_${i}`);
    }
  }

  syncPackBuilder();
  showToast(`Simulando selección de ${targetNum} stickers 🧪`);
}

function exportToWhatsApp() {
  const count = state.selectedStickerIds.size;
  if (count < 3) {
    showToast("⚠️ Selecciona al menos 3 stickers antes de exportar.");
    return;
  }

  audio.playTap();
  showToast("Exportando paquete a WhatsApp...");
  
  // Set pack title on screen 8
  const packNameInput = document.getElementById('pack-name-input');
  const successTitleEl = document.getElementById('success-pack-name');
  if (packNameInput && successTitleEl) {
    successTitleEl.textContent = packNameInput.value || state.packName;
  }

  setTimeout(() => {
    navigateTo(8);
  }, 400);
}

// ── 8. SCREEN 8: WHATSAPP EXPORT SUCCESS & CONFETTI ───────────────────────────

function triggerConfettiCelebration() {
  const canvas = document.getElementById('confetti-canvas');
  if (!canvas) return;
  
  canvas.innerHTML = '';
  const colors = ['#00f2fe', '#fe2c55', '#25d366', '#ffb703', '#ffffff', '#25f4ee'];

  for (let i = 0; i < 35; i++) {
    const particle = document.createElement('div');
    particle.style.position = 'absolute';
    particle.style.width = `${Math.random() * 8 + 4}px`;
    particle.style.height = `${Math.random() * 8 + 4}px`;
    particle.style.backgroundColor = colors[Math.floor(Math.random() * colors.length)];
    particle.style.borderRadius = Math.random() > 0.5 ? '50%' : '2px';
    particle.style.left = `${Math.random() * 100}%`;
    particle.style.top = `-10px`;
    particle.style.opacity = '1';
    particle.style.transform = `rotate(${Math.random() * 360}deg)`;
    particle.style.transition = `all ${Math.random() * 1.5 + 1.2}s cubic-bezier(0.25, 1, 0.5, 1)`;

    canvas.appendChild(particle);

    setTimeout(() => {
      particle.style.top = `${Math.random() * 90 + 30}%`;
      particle.style.left = `${parseFloat(particle.style.left) + (Math.random() * 40 - 20)}%`;
      particle.style.opacity = '0';
      particle.style.transform = `rotate(${Math.random() * 720}deg)`;
    }, 20);
  }
}

function simulateOpenWhatsApp() {
  audio.playTap();
  showToast("Abriendo WhatsApp y activando paquete de stickers 📲");
}

function sharePackDemo() {
  audio.playTap();
  showToast("Enlace de descarga del pack copiado para compartir 🔗");
}

function startVideoCropDemo() {
  audio.playTap();
  showToast("Iniciando creador de stickers desde video 🎬");
  navigateTo(4);
}

// ── 9. AUTOMATED PRESENTER TOUR & CLOCK ────────────────────────────────────────

function toggleAutoTour() {
  const tourBtn = document.getElementById('btn-auto-tour');
  if (state.isAutoTouring) {
    stopAutoTour();
  } else {
    startAutoTour();
  }
}

function startAutoTour() {
  state.isAutoTouring = true;
  const tourBtn = document.getElementById('btn-auto-tour');
  if (tourBtn) {
    tourBtn.innerHTML = `<span>⏸️</span><span>Pausar Tour</span>`;
    tourBtn.classList.add('glow-accent');
  }

  showToast("Tour Automático Iniciado ▶️");
  let nextStep = state.currentScreen;

  state.tourInterval = setInterval(() => {
    nextStep = (nextStep % state.totalScreens) + 1;
    navigateTo(nextStep);
  }, 4200);
}

function stopAutoTour() {
  state.isAutoTouring = false;
  if (state.tourInterval) {
    clearInterval(state.tourInterval);
    state.tourInterval = null;
  }
  const tourBtn = document.getElementById('btn-auto-tour');
  if (tourBtn) {
    tourBtn.innerHTML = `<span>▶️</span><span>Tour Automático</span>`;
  }
}

function updateDeviceClock() {
  const clockEl = document.getElementById('device-clock');
  if (!clockEl) return;
  const now = new Date();
  const hours = String(now.getHours()).padStart(2, '0');
  const minutes = String(now.getMinutes()).padStart(2, '0');
  clockEl.textContent = `${hours}:${minutes}`;
}

// Toast System
function showToast(msg) {
  const container = document.getElementById('toast-container');
  if (!container) return;

  const toast = document.createElement('div');
  toast.className = 'toast';
  toast.innerHTML = `<span>✨</span><span>${msg}</span>`;
  container.appendChild(toast);

  setTimeout(() => {
    toast.style.opacity = '0';
    toast.style.transform = 'translateX(50px)';
    setTimeout(() => toast.remove(), 300);
  }, 2800);
}

// ── 10. INITIALIZATION & EVENT LISTENERS ──────────────────────────────────────

document.addEventListener('DOMContentLoaded', () => {
  // 1. Initial screen
  navigateTo(1);

  // 2. Real-time device clock
  updateDeviceClock();
  setInterval(updateDeviceClock, 30000);

  // 3. Screen selector pills event delegation
  const pillsContainer = document.getElementById('screen-pills');
  if (pillsContainer) {
    pillsContainer.addEventListener('click', (e) => {
      const target = e.target.closest('.screen-pill');
      if (target) {
        const step = parseInt(target.getAttribute('data-screen'));
        stopAutoTour();
        navigateTo(step);
      }
    });
  }

  // 4. Presenter side tabs event delegation
  const panelTabs = document.getElementById('panel-tabs');
  if (panelTabs) {
    panelTabs.addEventListener('click', (e) => {
      const target = e.target.closest('.panel-tab-btn');
      if (target) {
        const step = parseInt(target.getAttribute('data-step'));
        stopAutoTour();
        navigateTo(step);
      }
    });
  }

  // 5. Header button triggers
  const soundBtn = document.getElementById('btn-sound-toggle');
  if (soundBtn) {
    soundBtn.addEventListener('click', () => {
      state.soundEnabled = !state.soundEnabled;
      soundBtn.querySelector('.btn-lbl').textContent = state.soundEnabled ? 'Audio Háptico' : 'Silenciado';
      soundBtn.querySelector('.btn-icon').textContent = state.soundEnabled ? '🔊' : '🔇';
      showToast(state.soundEnabled ? 'Audio háptico activado' : 'Audio desactivado');
    });
  }

  const tourBtn = document.getElementById('btn-auto-tour');
  if (tourBtn) {
    tourBtn.addEventListener('click', toggleAutoTour);
  }

  const resetBtn = document.getElementById('btn-reset-flow');
  if (resetBtn) {
    resetBtn.addEventListener('click', () => {
      stopAutoTour();
      state.selectedStickerIds.clear();
      STICKERS_DATA.forEach(s => state.selectedStickerIds.add(s.id));
      navigateTo(1);
      showToast("Prototipo reiniciado a Pantalla 1 (Splash)");
    });
  }
});
