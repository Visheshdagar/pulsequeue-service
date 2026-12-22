const CAPACITY = 5;
const REFILL_MS = 2500;
let tokens = CAPACITY;
let nextId = 1;
let jobs = [];
const byIdemKey = new Map();

function backoffSec(attempt) {
  return Math.min(300, 5 * Math.pow(2, Math.max(0, attempt - 1)));
}

function updateBucketUI() {
  const badge = document.getElementById("bucket-badge");
  badge.textContent = `Tokens: ${tokens} / ${CAPACITY}`;
  badge.className = tokens === 0 ? "badge badge-bad" : "badge";
  document.getElementById("bucket-fill").style.width = `${(tokens / CAPACITY) * 100}%`;
}

function statusBadgeClass(status) {
  if (status === "COMPLETED") return "badge";
  if (status === "DEAD_LETTER") return "badge badge-bad";
  if (status === "FAILED") return "badge badge-warn";
  return "badge badge-muted";
}

function renderStats() {
  const counts = { PENDING: 0, COMPLETED: 0, FAILED: 0, DEAD_LETTER: 0 };
  for (const j of jobs) counts[j.status] = (counts[j.status] || 0) + 1;
  document.getElementById("stats-row").innerHTML = `
    <div class="stat-chip"><strong>${jobs.length}</strong>total</div>
    <div class="stat-chip"><strong>${counts.PENDING}</strong>pending</div>
    <div class="stat-chip"><strong>${counts.FAILED}</strong>retrying</div>
    <div class="stat-chip"><strong>${counts.COMPLETED}</strong>completed</div>
    <div class="stat-chip"><strong>${counts.DEAD_LETTER}</strong>dead-letter</div>
  `;
}

function renderQueue() {
  renderStats();
  const el = document.getElementById("queue-list");
  if (!jobs.length) {
    el.innerHTML = `<div class="job-meta">Queue is empty. Click "Send POST /v1/jobs" to enqueue a job.</div>`;
    return;
  }
  el.innerHTML = jobs
    .map((j) => {
      const actions = [];
      if (j.status === "PENDING" || j.status === "FAILED") {
        actions.push(`<button class="btn-secondary btn-xs" onclick="completeJob(${j.id})">Complete</button>`);
        actions.push(`<button class="btn-secondary btn-xs" onclick="failJob(${j.id})">Simulate Failure</button>`);
      }
      if (j.status === "FAILED" || j.status === "DEAD_LETTER") {
        actions.push(`<button class="btn-primary btn-xs" onclick="replayJob(${j.id})">Replay</button>`);
      }
      const errNote = j.lastError ? ` · ${j.lastError}` : "";
      return `
        <div class="job-item">
          <div class="job-top">
            <span class="job-title">#${j.id} · ${j.jobType}</span>
            <span class="${statusBadgeClass(j.status)}">${j.status}</span>
          </div>
          <div class="job-meta">key=${j.idempotencyKey} · attempts=${j.attempts}/${j.maxRetries}${errNote}</div>
          <div class="job-actions">${actions.join("")}</div>
        </div>`;
    })
    .join("");
}

function logResp(status, headers, body) {
  document.getElementById("response-log").textContent = JSON.stringify({ status, headers, body }, null, 2);
}

function enqueueOnce(keyOverride) {
  const key = (keyOverride || document.getElementById("idem-key").value).trim();
  const jobType = document.getElementById("job-type").value;
  const maxRetries = parseInt(document.getElementById("max-retries").value, 10);

  if (tokens < 1) {
    logResp(429, { "Retry-After": "3", "X-RateLimit-Remaining": "0" }, {
      code: "RATE_LIMIT_EXCEEDED",
      message: "Token bucket exhausted. Wait 2.5s for refill.",
    });
    return;
  }
  tokens -= 1;
  updateBucketUI();

  if (byIdemKey.has(key)) {
    const existing = byIdemKey.get(key);
    logResp(200, { "X-Idempotent-Replay": "true", "X-RateLimit-Remaining": String(tokens) }, { ...existing, duplicate: true });
    return;
  }

  const job = { id: nextId++, jobType, idempotencyKey: key, status: "PENDING", attempts: 0, maxRetries, lastError: null };
  byIdemKey.set(key, job);
  jobs.unshift(job);
  logResp(201, { "X-Idempotent-Replay": "false", "X-RateLimit-Remaining": String(tokens) }, { ...job, duplicate: false });
  renderQueue();
}

window.completeJob = (id) => {
  const j = jobs.find((x) => x.id === id);
  if (!j) return;
  j.attempts = Math.max(1, j.attempts + 1);
  j.status = "COMPLETED";
  j.lastError = null;
  logResp(200, {}, j);
  renderQueue();
};

window.failJob = (id) => {
  const j = jobs.find((x) => x.id === id);
  if (!j) return;
  j.attempts += 1;
  if (j.attempts >= j.maxRetries) {
    j.status = "DEAD_LETTER";
    j.lastError = "exhausted retries -> moved to DLQ";
  } else {
    j.status = "FAILED";
    j.lastError = `retry in ${backoffSec(j.attempts)}s`;
  }
  logResp(200, {}, j);
  renderQueue();
};

window.replayJob = (id) => {
  const j = jobs.find((x) => x.id === id);
  if (!j) return;
  j.attempts = 0;
  j.status = "PENDING";
  j.lastError = null;
  logResp(200, {}, j);
  renderQueue();
};

document.getElementById("enqueue-btn").addEventListener("click", () => enqueueOnce());
document.getElementById("new-key-btn").addEventListener("click", () => {
  document.getElementById("idem-key").value = `order-inv-${900 + nextId}`;
});
document.getElementById("burst-btn").addEventListener("click", () => {
  for (let i = 0; i < 4; i++) enqueueOnce(`burst-${Date.now()}-${i}`);
});

setInterval(() => {
  if (tokens < CAPACITY) {
    tokens += 1;
    updateBucketUI();
  }
}, REFILL_MS);

updateBucketUI();
renderQueue();
