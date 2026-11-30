/*
 * Kitchen timers: found in recipe steps ("bake 25 minutes"), started with a
 * tap, shown at the top of every screen, and an alarm when they finish.
 * Plain ES2017 for older Tizen browsers.
 */
var Timers = (function () {
  "use strict";

  var running = []; // { id, label, endsAt, ringing }
  var listeners = [];
  var nextId = 1;
  var audio = null;
  var beepTimer = null;

  // "25 minutes", "1 hour", "9 to 11 minutes", "30-40 mins", "1 1/2 hours", "90 seconds"
  var DURATION = /(\d+(?:\s+1\/2|\.\d+)?|½)(?:\s*(?:-|–|to)\s*(\d+))?\s*(hours?|hrs?|minutes?|mins?|seconds?|secs?)\b/gi;

  function toNumber(s) {
    if (s === "½") return 0.5;
    var m = /^(\d+)\s+1\/2$/.exec(s);
    if (m) return parseInt(m[1], 10) + 0.5;
    return parseFloat(s);
  }

  /** Durations mentioned in a step, in seconds, with a short label. Uses the shorter time of a range so you check early. */
  function find(text) {
    var out = [];
    var seen = {};
    var m;
    DURATION.lastIndex = 0;
    while ((m = DURATION.exec(text)) !== null) {
      var n = toNumber(m[1]);
      var unit = m[3].toLowerCase();
      var secs = unit.charAt(0) === "h" ? n * 3600 : unit.charAt(0) === "m" ? n * 60 : n;
      secs = Math.round(secs);
      if (secs < 5 || secs > 24 * 3600 || seen[secs]) continue;
      seen[secs] = true;
      out.push({ seconds: secs, label: describe(secs) });
    }
    return out;
  }

  function describe(secs) {
    if (secs % 3600 === 0) return (secs / 3600) + (secs === 3600 ? " hour" : " hours");
    if (secs >= 3600) return Math.floor(secs / 3600) + " hr " + Math.round((secs % 3600) / 60) + " min";
    if (secs % 60 === 0) return (secs / 60) + " min";
    if (secs > 60) return Math.floor(secs / 60) + " min " + (secs % 60) + " sec";
    return secs + " sec";
  }

  function pad(n) { return n < 10 ? "0" + n : String(n); }

  function clock(secsLeft) {
    var s = Math.max(0, Math.ceil(secsLeft));
    var h = Math.floor(s / 3600), m = Math.floor((s % 3600) / 60), r = s % 60;
    return h ? h + ":" + pad(m) + ":" + pad(r) : m + ":" + pad(r);
  }

  function start(seconds, label) {
    unlockAudio();
    running.push({ id: nextId++, label: label, endsAt: Date.now() + seconds * 1000, ringing: false });
    changed();
  }

  function stop(id) {
    running = running.filter(function (t) { return t.id !== id; });
    if (!running.some(function (t) { return t.ringing; })) stopBeeping();
    changed();
  }

  function stopRinging() {
    running = running.filter(function (t) { return !t.ringing; });
    stopBeeping();
    changed();
  }

  function tick() {
    var now = Date.now();
    var newlyDone = [];
    running.forEach(function (t) {
      if (!t.ringing && t.endsAt <= now) { t.ringing = true; newlyDone.push(t); }
    });
    if (newlyDone.length) startBeeping();
    changed(newlyDone);
  }

  // ---------- Sound ----------
  // Browsers only allow sound after a tap, so the audio is unlocked when a timer is started.
  function unlockAudio() {
    if (audio) return;
    var Ctx = window.AudioContext || window.webkitAudioContext;
    if (!Ctx) return;
    try { audio = new Ctx(); } catch (e) { audio = null; }
  }

  function beep() {
    if (!audio) return;
    try {
      if (audio.resume) audio.resume();
      [0, 0.25, 0.5].forEach(function (offset) {
        var o = audio.createOscillator();
        var g = audio.createGain();
        o.type = "sine";
        o.frequency.value = 880;
        g.gain.setValueAtTime(0.0001, audio.currentTime + offset);
        g.gain.exponentialRampToValueAtTime(0.4, audio.currentTime + offset + 0.02);
        g.gain.exponentialRampToValueAtTime(0.0001, audio.currentTime + offset + 0.2);
        o.connect(g); g.connect(audio.destination);
        o.start(audio.currentTime + offset);
        o.stop(audio.currentTime + offset + 0.22);
      });
    } catch (e) { /* no sound available */ }
  }

  function startBeeping() {
    if (beepTimer) return;
    beep();
    beepTimer = setInterval(beep, 1500);
  }

  function stopBeeping() {
    if (beepTimer) clearInterval(beepTimer);
    beepTimer = null;
  }

  function changed(newlyDone) {
    listeners.forEach(function (fn) { fn(running.slice(), newlyDone || []); });
  }

  setInterval(tick, 500);

  return {
    find: find,
    describe: describe,
    clock: clock,
    start: start,
    stop: stop,
    stopRinging: stopRinging,
    running: function () { return running.slice(); },
    onChange: function (fn) { listeners.push(fn); }
  };
})();
