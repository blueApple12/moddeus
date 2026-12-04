// Claude Code asks once per folder "Is this a project you created or one you trust?". Since ~2.1.33x it lists
// "No, exit" first and preselects it, so the first key the bridge typed (the player's message + Enter, or voice's Esc)
// quit every chat of a fresh jar install: "Claude Code didn't start because this folder isn't trusted" (Modrinth, 100%).
// The bridge only runs Claude in its own workspace (the folder this mod unpacked; its code already runs as the mod),
// so it answers yes. Pointer is ❯, or > when Claude Code has no Unicode console (the jar's bridge, started by the game).
// Returns the key to press now (move toward "Yes", or Enter once it is selected), or null when no trust prompt shows.
// Strict match (the dialog's own question + a full option line): a file or tool output Claude shows mid-chat that merely
// contains the words must never make the bridge press keys (Enter could answer a real permission prompt).
export function trustKey(lines) {
  if (!lines.some(l => /Is this a project you created or one you trust\?/.test(l))) return null;
  const yes = lines.findIndex(l => /^\s*([❯>]\s*)?(\d\.\s*)?Yes, I trust this folder\s*$/.test(l));
  if (yes < 0) return null;
  const sel = lines.findIndex(l => /^\s*[❯>]\s*(\d\.\s*)?(Yes|No)\b/i.test(l));
  return sel === yes ? '\r' : sel > yes ? '\x1b[A' : '\x1b[B';
}

// Call every ~150 ms with the screen. Presses one key per SETTLED screen change: the screen lags keys under load, and a
// second arrow sent off a stale screen pressed "move" twice (seen live) and could wrap the pointer back onto "No".
// st = per-terminal scratch object. Returns true while the prompt shows.
export function answerTrust(st, lines, press) {
  const k = trustKey(lines);
  if (!k) { st.seen = null; return false; }
  const snap = lines.join('\n'), settled = snap === st.seen;
  st.seen = snap;
  if (settled && (snap !== st.sent || Date.now() - (st.sentAt || 0) > 3000)) { st.sent = snap; st.sentAt = Date.now(); press(k); }
  return true;
}
