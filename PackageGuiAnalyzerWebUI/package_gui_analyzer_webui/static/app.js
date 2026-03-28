const snapshotListEl = document.getElementById("snapshot-list");
const snapshotMetaEl = document.getElementById("snapshot-meta");
const screenMapEl = document.getElementById("screen-map");
const treeRootEl = document.getElementById("tree-root");
const searchInputEl = document.getElementById("search-input");
const filterTextareaEl = document.getElementById("filter-textarea");
const filterStatusEl = document.getElementById("filter-status");
const nodeTemplate = document.getElementById("node-template");

const ACCESSIBILITY_ACTION_NAMES = {
  1: "FOCUS",
  2: "CLEAR_FOCUS",
  4: "SELECT",
  8: "CLEAR_SELECTION",
  16: "CLICK",
  32: "LONG_CLICK",
  64: "ACCESSIBILITY_FOCUS",
  128: "CLEAR_ACCESSIBILITY_FOCUS",
  256: "NEXT_AT_MOVEMENT_GRANULARITY",
  512: "PREVIOUS_AT_MOVEMENT_GRANULARITY",
  1024: "NEXT_HTML_ELEMENT",
  2048: "PREVIOUS_HTML_ELEMENT",
  4096: "SCROLL_FORWARD",
  8192: "SCROLL_BACKWARD",
  16384: "COPY",
  32768: "PASTE",
  65536: "CUT",
  131072: "SET_SELECTION",
  262144: "EXPAND",
  524288: "COLLAPSE",
  1048576: "DISMISS",
  2097152: "SET_TEXT",
  16908342: "SHOW_ON_SCREEN",
  16908343: "SCROLL_TO_POSITION",
  16908344: "SCROLL_UP",
  16908345: "SCROLL_LEFT",
  16908346: "SCROLL_DOWN",
  16908347: "SCROLL_RIGHT",
  16908348: "CONTEXT_CLICK",
  16908349: "SET_PROGRESS",
  16908354: "MOVE_WINDOW",
  16908356: "SHOW_TOOLTIP",
  16908357: "HIDE_TOOLTIP",
  16908358: "PAGE_UP",
  16908359: "PAGE_DOWN",
  16908360: "PAGE_LEFT",
  16908361: "PAGE_RIGHT",
  16908362: "PRESS_AND_HOLD",
  16908372: "IME_ENTER",
  16908382: "DRAG_START",
  16908383: "DRAG_DROP",
  16908384: "DRAG_CANCEL",
  16908389: "SHOW_TEXT_SUGGESTIONS",
};

let selectedSnapshotId = null;
let selectedSnapshot = null;
let activeFilterText = "";
let activeNodeId = null;
let hoveredNodeId = null;
let screenMapState = {
  canvasEl: null,
  nodes: [],
};

async function fetchJson(url, options = undefined) {
  const response = await fetch(url, options);
  if (!response.ok) {
    throw new Error(`Request failed: ${response.status}`);
  }
  return response.json();
}

async function loadSnapshotList() {
  const payload = await fetchJson("/api/snapshots");
  const items = payload.items || [];
  renderSnapshotList(items);
  if (selectedSnapshotId === null && items.length > 0) {
    await loadSnapshot(items[0].id);
  }
}

async function loadFilterConfig() {
  try {
    const payload = await fetchJson("/api/config/filter");
    activeFilterText = payload.value || "";
  } catch (error) {
    activeFilterText = "";
  }
  filterTextareaEl.value = activeFilterText;
  setFilterStatus("Loaded saved filter.");
}

function renderSnapshotList(items) {
  snapshotListEl.innerHTML = "";
  if (items.length === 0) {
    snapshotListEl.innerHTML = '<div class="placeholder">No snapshots yet.</div>';
    return;
  }

  items.forEach((item) => {
    const button = document.createElement("button");
    button.type = "button";
    button.className = "snapshot-item";
    if (item.id === selectedSnapshotId) {
      button.classList.add("selected");
    }
    const formattedTime = new Date(item.timestamp).toLocaleString();
    button.innerHTML = `
      <div class="snapshot-item-id">${item.id}</div>
      <div class="snapshot-item-meta">${formattedTime}</div>
      <div class="snapshot-item-meta">${item.package_name || ""} ${item.root_class_name || ""}</div>
      <div class="snapshot-item-meta">nodes=${item.node_count} complete=${item.complete ? "yes" : "no"}</div>
    `;
    button.addEventListener("click", async () => {
      await loadSnapshot(item.id);
    });
    snapshotListEl.appendChild(button);
  });
}

async function loadSnapshot(snapshotId) {
  selectedSnapshotId = snapshotId;
  selectedSnapshot = await fetchJson(`/api/snapshots/${snapshotId}`);
  renderCurrentSnapshot();
  const listPayload = await fetchJson("/api/snapshots");
  renderSnapshotList(listPayload.items || []);
}

function renderCurrentSnapshot() {
  if (!selectedSnapshot) {
    snapshotMetaEl.innerHTML = "";
    screenMapEl.innerHTML = "";
    treeRootEl.innerHTML = "";
    screenMapState = {canvasEl: null, nodes: []};
    return;
  }

  const directives = parseFilterDirectives(activeFilterText);
  renderSnapshotMeta(selectedSnapshot, directives);
  renderScreenMap(selectedSnapshot.nodes || []);
  renderTree(selectedSnapshot.nodes || [], directives);
  syncActiveSelection();
  applySearch(searchInputEl.value);
}

function renderSnapshotMeta(snapshot, directives) {
  const meta = {
    id: snapshot.id,
    timestamp: new Date(snapshot.timestamp).toLocaleString(),
    packageName: snapshot.package_name,
    rootClassName: snapshot.root_class_name,
    nodeCount: snapshot.node_count,
    complete: Boolean(snapshot.complete),
    eventId: snapshot.event_id,
    eventTypeName: snapshot.event_type_name,
    eventClassName: snapshot.event_class_name,
    windowId: snapshot.window_id,
    eventText: snapshot.event_text,
    eventContentDescription: snapshot.event_content_description,
  };
  const filteredMeta = applyDisplayFilter(meta, directives);
  snapshotMetaEl.innerHTML = `<pre>${escapeHtml(JSON.stringify(filteredMeta, null, 2))}</pre>`;
}

function renderTree(rawNodes, directives) {
  treeRootEl.innerHTML = "";
  if (rawNodes.length === 0) {
    treeRootEl.innerHTML = '<div class="placeholder">Snapshot has no nodes.</div>';
    return;
  }

  const byParent = new Map();
  rawNodes.forEach((node) => {
    const parentId = node.parentId ?? null;
    if (!byParent.has(parentId)) {
      byParent.set(parentId, []);
    }
    byParent.get(parentId).push(node);
  });

  const roots = byParent.get(null) || byParent.get(-1) || [];
  roots.forEach((node) => {
    treeRootEl.appendChild(renderNode(node, byParent, directives));
  });
}

function renderNode(rawNode, byParent, directives) {
  const fragment = nodeTemplate.content.cloneNode(true);
  const detailsEl = fragment.querySelector(".node");
  const summaryEl = fragment.querySelector(".node-summary");
  const propertiesEl = fragment.querySelector(".node-properties");
  const childrenEl = fragment.querySelector(".node-children");
  const displayNode = applyDisplayFilter(rawNode, directives);

  const summaryParts = [
    `#${rawNode.id}`,
    rawNode.className || "<no class>",
    rawNode.viewIdResourceName || "",
    rawNode.text || "",
    rawNode.contentDescription ? `cd=${rawNode.contentDescription}` : "",
  ].filter(Boolean);

  detailsEl.dataset.nodeId = String(rawNode.id);
  summaryEl.textContent = summaryParts.join(" | ");
  propertiesEl.textContent = JSON.stringify(displayNode, null, 2);
  detailsEl.dataset.search = JSON.stringify(rawNode).toLowerCase();
  detailsEl.open = rawNode.depth < 2;
  summaryEl.addEventListener("click", () => {
    // Let the native <details>/<summary> toggle complete first.
    window.requestAnimationFrame(() => {
      activeNodeId = rawNode.id;
      syncActiveSelection();
    });
  });
  detailsEl.addEventListener("mouseenter", () => {
    hoveredNodeId = rawNode.id;
    syncActiveSelection();
  });
  detailsEl.addEventListener("mouseleave", () => {
    if (hoveredNodeId === rawNode.id) {
      hoveredNodeId = null;
      syncActiveSelection();
    }
  });

  const children = byParent.get(rawNode.id) || [];
  children.forEach((child) => {
    childrenEl.appendChild(renderNode(child, byParent, directives));
  });

  return fragment;
}

function applySearch(rawQuery) {
  const query = rawQuery.trim().toLowerCase();
  const nodes = treeRootEl.querySelectorAll(".node");
  nodes.forEach((nodeEl) => {
    nodeEl.classList.remove("match");
    if (!query) {
      return;
    }
    const haystack = nodeEl.dataset.search || "";
    if (haystack.includes(query)) {
      nodeEl.classList.add("match");
      expandAncestors(nodeEl);
    }
  });
}

function expandAncestors(nodeEl) {
  let current = nodeEl.parentElement;
  while (current) {
    if (current.tagName === "DETAILS") {
      current.open = true;
    }
    current = current.parentElement;
  }
}

function setAllExpanded(expanded) {
  treeRootEl.querySelectorAll("details.node").forEach((nodeEl) => {
    nodeEl.open = expanded;
  });
}

function renderScreenMap(rawNodes) {
  screenMapEl.innerHTML = "";
  if (rawNodes.length === 0) {
    screenMapEl.innerHTML = '<div class="screen-map-placeholder">Snapshot has no nodes.</div>';
    return;
  }

  const screenBounds = getScreenBounds(rawNodes);
  if (screenBounds.width <= 0 || screenBounds.height <= 0) {
    screenMapEl.innerHTML = '<div class="screen-map-placeholder">Bounds are not available for this snapshot.</div>';
    return;
  }

  const deviceEl = document.createElement("div");
  deviceEl.className = "screen-device";
  const canvasEl = document.createElement("div");
  canvasEl.className = "screen-canvas";
  const canvasWidth = 320;
  const canvasHeight = Math.max(180, Math.round(canvasWidth * (screenBounds.height / screenBounds.width)));
  const scaleX = canvasWidth / screenBounds.width;
  const scaleY = canvasHeight / screenBounds.height;
  canvasEl.style.width = `${canvasWidth}px`;
  canvasEl.style.height = `${canvasHeight}px`;

  const nodes = rawNodes
    .filter((node) => node.boundsInScreen && Number.isFinite(node.boundsInScreen.right) && Number.isFinite(node.boundsInScreen.bottom))
    .slice()
    .sort((left, right) => left.depth - right.depth || left.id - right.id);
  const mapNodes = [];

  canvasEl.addEventListener("click", (event) => {
    const targetNodeId = findSmallestNodeAtPoint(event, canvasEl, mapNodes);
    if (targetNodeId !== null) {
      highlightNode(targetNodeId, {scrollTree: true, flashTree: true});
    }
  });

  nodes.forEach((node) => {
    const rectEl = document.createElement("button");
    rectEl.type = "button";
    rectEl.className = "screen-node";
    rectEl.dataset.nodeId = String(node.id);
    const bounds = normalizeNodeBounds(node.boundsInScreen, screenBounds);
    const width = Math.max(2, Math.round((bounds.right - bounds.left) * scaleX));
    const height = Math.max(2, Math.round((bounds.bottom - bounds.top) * scaleY));
    const left = Math.round(bounds.left * scaleX);
    const top = Math.round(bounds.top * scaleY);
    rectEl.style.left = `${left}px`;
    rectEl.style.top = `${top}px`;
    rectEl.style.width = `${width}px`;
    rectEl.style.height = `${height}px`;
    rectEl.style.setProperty("--node-color", colorForNode(node));
    rectEl.title = buildNodeTooltip(node);

    const label = buildMapLabel(node, width, height);
    if (label) {
      const labelEl = document.createElement("div");
      labelEl.className = "screen-node-label";
      if (isCompactMapLabel(node, width, height)) {
        labelEl.classList.add("compact");
      }
      labelEl.textContent = label;
      rectEl.appendChild(labelEl);
    }

    mapNodes.push({
      nodeId: node.id,
      depth: node.depth || 0,
      left,
      top,
      width,
      height,
      area: width * height,
    });
    canvasEl.appendChild(rectEl);
  });

  screenMapState = {
    canvasEl,
    nodes: mapNodes,
  };
  deviceEl.appendChild(canvasEl);
  screenMapEl.appendChild(deviceEl);
}

function getScreenBounds(rawNodes) {
  const rootNode = rawNodes.find((node) => node.parentId === null || node.parentId === -1);
  if (rootNode?.boundsInScreen) {
    return {
      left: rootNode.boundsInScreen.left || 0,
      top: rootNode.boundsInScreen.top || 0,
      width: Math.max(1, (rootNode.boundsInScreen.right || 0) - (rootNode.boundsInScreen.left || 0)),
      height: Math.max(1, (rootNode.boundsInScreen.bottom || 0) - (rootNode.boundsInScreen.top || 0)),
    };
  }

  const maxRight = Math.max(...rawNodes.map((node) => node.boundsInScreen?.right || 0));
  const maxBottom = Math.max(...rawNodes.map((node) => node.boundsInScreen?.bottom || 0));
  return {left: 0, top: 0, width: maxRight || 1, height: maxBottom || 1};
}

function normalizeNodeBounds(bounds, screenBounds) {
  return {
    left: Math.max(0, (bounds.left || 0) - screenBounds.left),
    top: Math.max(0, (bounds.top || 0) - screenBounds.top),
    right: Math.max(0, (bounds.right || 0) - screenBounds.left),
    bottom: Math.max(0, (bounds.bottom || 0) - screenBounds.top),
  };
}

function buildNodeTooltip(node) {
  return [
    `#${node.id}`,
    node.viewIdResourceName || node.className || "<node>",
    node.text ? `text=${node.text}` : "",
    node.hintText ? `hint=${node.hintText}` : "",
    node.contentDescription ? `cd=${node.contentDescription}` : "",
  ].filter(Boolean).join("\n");
}

function buildMapLabel(node, width, height) {
  const preferredText = node.text || node.hintText || node.contentDescription || "";
  if (preferredText) {
    return preferredText;
  }

  if (width < 56 || height < 20) {
    return "";
  }
  return shortNodeName(node);
}

function isCompactMapLabel(node, width, height) {
  const preferredText = node.text || node.hintText || node.contentDescription || "";
  return Boolean(preferredText) && (width < 56 || height < 20);
}

function findSmallestNodeAtPoint(event, canvasEl, mapNodes) {
  const rect = canvasEl.getBoundingClientRect();
  const x = event.clientX - rect.left;
  const y = event.clientY - rect.top;

  const hits = mapNodes.filter((node) => {
    return x >= node.left &&
      x <= node.left + node.width &&
      y >= node.top &&
      y <= node.top + node.height;
  });

  if (hits.length === 0) {
    return null;
  }

  hits.sort((left, right) => left.area - right.area || right.depth - left.depth || right.nodeId - left.nodeId);
  return hits[0].nodeId;
}

function shortNodeName(node) {
  if (node.viewIdResourceName) {
    const parts = node.viewIdResourceName.split("/");
    return parts[parts.length - 1];
  }
  if (node.className) {
    const parts = node.className.split(".");
    return parts[parts.length - 1];
  }
  return `#${node.id}`;
}

function colorForNode(node) {
  const key = node.viewIdResourceName || node.className || `node-${node.id}`;
  const hue = hashString(key) % 360;
  return `hsl(${hue} 78% 56%)`;
}

function hashString(value) {
  let hash = 0;
  for (let index = 0; index < value.length; index += 1) {
    hash = ((hash << 5) - hash + value.charCodeAt(index)) | 0;
  }
  return Math.abs(hash);
}

function highlightNode(nodeId, options = {}) {
  activeNodeId = nodeId;
  const {scrollTree = false, flashTree = false} = options;
  const nodeEl = treeRootEl.querySelector(`.node[data-node-id="${CSS.escape(String(nodeId))}"]`);
  if (nodeEl) {
    expandNodeAndParents(nodeEl);
    if (scrollTree) {
      nodeEl.scrollIntoView({behavior: "smooth", block: "center"});
    }
    if (flashTree) {
      nodeEl.classList.remove("flash");
      void nodeEl.offsetWidth;
      nodeEl.classList.add("flash");
      window.setTimeout(() => {
        nodeEl.classList.remove("flash");
      }, 1400);
    }
  }
  syncActiveSelection();
}

function expandNodeAndParents(nodeEl) {
  if (nodeEl.tagName === "DETAILS") {
    nodeEl.open = true;
  }
  let current = nodeEl.parentElement;
  while (current) {
    if (current.tagName === "DETAILS") {
      current.open = true;
    }
    current = current.parentElement;
  }
}

function syncActiveSelection() {
  treeRootEl.querySelectorAll(".node.active").forEach((nodeEl) => {
    nodeEl.classList.remove("active");
  });
  treeRootEl.querySelectorAll(".node.hover").forEach((nodeEl) => {
    nodeEl.classList.remove("hover");
  });
  screenMapEl.querySelectorAll(".screen-node.active").forEach((nodeEl) => {
    nodeEl.classList.remove("active");
  });
  screenMapEl.querySelectorAll(".screen-node.hover").forEach((nodeEl) => {
    nodeEl.classList.remove("hover");
  });

  if (activeNodeId !== null) {
    const treeNode = treeRootEl.querySelector(`.node[data-node-id="${CSS.escape(String(activeNodeId))}"]`);
    if (treeNode) {
      treeNode.classList.add("active");
    }

    const mapNode = screenMapEl.querySelector(`.screen-node[data-node-id="${CSS.escape(String(activeNodeId))}"]`);
    if (mapNode) {
      mapNode.classList.add("active");
    }
  }

  if (hoveredNodeId !== null) {
    const hoveredTreeNode = treeRootEl.querySelector(`.node[data-node-id="${CSS.escape(String(hoveredNodeId))}"]`);
    if (hoveredTreeNode) {
      hoveredTreeNode.classList.add("hover");
    }

    const hoveredMapNode = screenMapEl.querySelector(`.screen-node[data-node-id="${CSS.escape(String(hoveredNodeId))}"]`);
    if (hoveredMapNode) {
      hoveredMapNode.classList.add("hover");
    }
  }
}

function parseFilterDirectives(text) {
  const rules = [];
  const lines = text.split("\n");
  lines.forEach((line) => {
    const trimmed = line.trim();
    if (!trimmed || trimmed.startsWith("#")) {
      return;
    }
    if (!trimmed.startsWith("-")) {
      return;
    }
    const removeOnlyIfNull = trimmed.startsWith("-?");
    const path = trimmed.slice(removeOnlyIfNull ? 2 : 1).trim();
    if (!path) {
      return;
    }
    const segments = path
      .split(".")
      .map((segment) => segment.trim())
      .filter(Boolean);
    if (segments.length > 0) {
      rules.push({type: removeOnlyIfNull ? "remove_if_null" : "remove", segments});
    }
  });
  return rules;
}

function applyDisplayFilter(value, directives) {
  if (value === null || value === undefined) {
    return value;
  }
  const clone = normalizeForDisplay(deepClone(value));
  directives.forEach((directive) => {
    if (directive.type === "remove") {
      removePath(clone, directive.segments, false);
    }
    if (directive.type === "remove_if_null") {
      removePath(clone, directive.segments, true);
    }
  });
  return clone;
}

function deepClone(value) {
  if (value === null || value === undefined) {
    return value;
  }
  return JSON.parse(JSON.stringify(value));
}

function normalizeForDisplay(value) {
  if (Array.isArray(value)) {
    return value.map((item) => normalizeForDisplay(item));
  }

  if (!value || typeof value !== "object") {
    return value;
  }

  Object.keys(value).forEach((key) => {
    if (key === "availableActions" && Array.isArray(value[key])) {
      value[key] = value[key].map((action) => formatAccessibilityAction(action));
    } else {
      value[key] = normalizeForDisplay(value[key]);
    }
  });

  return value;
}

function formatAccessibilityAction(action) {
  if (typeof action !== "string") {
    return String(action);
  }

  const parts = action.split(":", 2);
  const actionId = Number(parts[0]);
  const knownName = ACCESSIBILITY_ACTION_NAMES[actionId];

  if (!knownName) {
    return action;
  }

  if (parts.length === 2 && parts[1]) {
    return `${knownName}:${parts[1]}`;
  }

  return knownName;
}

function removePath(target, segments, onlyIfNull) {
  if (!target || segments.length === 0) {
    return;
  }

  const [head, ...tail] = segments;
  if (Array.isArray(target)) {
    target.forEach((item) => removePath(item, segments, onlyIfNull));
    return;
  }

  if (typeof target !== "object") {
    return;
  }

  if (!(head in target)) {
    return;
  }

  if (tail.length === 0) {
    if (!onlyIfNull || target[head] === null) {
      delete target[head];
    }
    return;
  }

  removePath(target[head], tail, onlyIfNull);
}

async function saveFilterConfig() {
  const nextValue = filterTextareaEl.value;
  const payload = await fetchJson("/api/config/filter", {
    method: "PUT",
    headers: {
      "Content-Type": "application/json",
    },
    body: JSON.stringify({value: nextValue}),
  });
  activeFilterText = payload.value || "";
  setFilterStatus("Filter applied and saved.");
  renderCurrentSnapshot();
}

function setFilterStatus(message) {
  filterStatusEl.textContent = message;
}

function escapeHtml(value) {
  return value
    .replaceAll("&", "&amp;")
    .replaceAll("<", "&lt;")
    .replaceAll(">", "&gt;");
}

document.getElementById("refresh-list").addEventListener("click", () => {
  loadSnapshotList().catch(reportError);
});

document.getElementById("expand-all").addEventListener("click", () => {
  setAllExpanded(true);
});

document.getElementById("collapse-all").addEventListener("click", () => {
  setAllExpanded(false);
});

document.getElementById("apply-filter").addEventListener("click", () => {
  saveFilterConfig().catch(reportError);
});

filterTextareaEl.addEventListener("keydown", (event) => {
  if (event.key === "Enter" && event.ctrlKey) {
    event.preventDefault();
    saveFilterConfig().catch(reportError);
  }
});

searchInputEl.addEventListener("input", () => {
  applySearch(searchInputEl.value);
});

function reportError(error) {
  const message = String(error);
  snapshotMetaEl.innerHTML = `<pre>${escapeHtml(message)}</pre>`;
  setFilterStatus(message);
}

Promise.all([loadFilterConfig(), loadSnapshotList()])
  .then(() => {
    renderCurrentSnapshot();
  })
  .catch(reportError);
setInterval(() => {
  loadSnapshotList().catch(reportError);
}, 5000);
