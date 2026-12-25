"use strict";

/*
 * Bistro Reserve — browser client.
 *
 * The UI is intentionally "thin": it only sends HTTP requests to the REST API and renders
 * the responses. Every business rule and validation lives on the server, so errors
 * (including ErrorResponse.fieldErrors) are displayed exactly as the server returns them.
 */

/* ================================ Constants ================================ */

const API = Object.freeze({
    ME: "/api/auth/me",
    REGISTER: "/api/auth/register",
    AVAILABLE_TABLES: "/api/tables/available",
    RESERVATIONS: "/api/reservations",
    MY_RESERVATIONS: "/api/reservations/my",
    ADMIN_TABLES: "/api/admin/tables",
    ADMIN_RESERVATIONS: "/api/admin/reservations"
});

const STORAGE_KEYS = Object.freeze({
    AUTH_HEADER: "bistroReserve.authHeader",
    USER: "bistroReserve.user"
});

const VIEW_IDS = Object.freeze(["auth-view", "client-view", "admin-view"]);
const ROLE_ADMIN = "ADMIN";
const STATUS_FILTER_ALL = "ALL";

const HTTP_STATUS = Object.freeze({
    NETWORK_ERROR: 0,
    NO_CONTENT: 204,
    UNAUTHORIZED: 401
});

const FALLBACK_ERROR_MESSAGES = Object.freeze({
    0: "Cannot reach the server. Please check your connection and try again.",
    401: "Invalid email or password.",
    403: "You do not have permission to perform this action.",
    404: "The requested resource was not found.",
    500: "An unexpected server error occurred. Please try again later."
});
const GENERIC_ERROR_MESSAGE = "Something went wrong. Please try again.";

const TOAST_DURATION_MS = 5000;
const ERROR_TOAST_DURATION_MS = 9000;
const TOAST_EXIT_ANIMATION_MS = 200;

const MILLIS_PER_HOUR = 60 * 60 * 1000;
const DEFAULT_SEARCH_START_OFFSET_HOURS = 2;
const DEFAULT_SEARCH_DURATION_HOURS = 2;

const ADMIN_RESERVATION_COLUMN_COUNT = 8;
const ADMIN_TABLE_COLUMN_COUNT = 6;
const EMPTY_VALUE = "—";

const DATE_TIME_FORMAT = new Intl.DateTimeFormat("en-GB", {
    weekday: "short",
    day: "numeric",
    month: "short",
    year: "numeric",
    hour: "2-digit",
    minute: "2-digit"
});
const TIME_FORMAT = new Intl.DateTimeFormat("en-GB", { hour: "2-digit", minute: "2-digit" });

/* ================================== State ================================== */

const state = {
    user: null,
    tablesById: new Map(),
    adminStatusFilter: STATUS_FILTER_ALL,
    lastSearch: null
};

/* =========================== Credentials storage =========================== */

const authStore = {
    getAuthHeader() {
        return sessionStorage.getItem(STORAGE_KEYS.AUTH_HEADER);
    },
    save(authHeader, user) {
        sessionStorage.setItem(STORAGE_KEYS.AUTH_HEADER, authHeader);
        sessionStorage.setItem(STORAGE_KEYS.USER, JSON.stringify(user));
    },
    clear() {
        sessionStorage.removeItem(STORAGE_KEYS.AUTH_HEADER);
        sessionStorage.removeItem(STORAGE_KEYS.USER);
    }
};

/** Builds an HTTP Basic header; credentials are UTF-8 encoded so non-ASCII passwords work. */
function encodeBasicCredentials(email, password) {
    const bytes = new TextEncoder().encode(`${email}:${password}`);
    const binary = Array.from(bytes, (byte) => String.fromCharCode(byte)).join("");
    return `Basic ${btoa(binary)}`;
}

/* ================================ API client =============================== */

class ApiError extends Error {
    constructor(status, message, fieldErrors = {}, reason = null) {
        super(message);
        this.name = "ApiError";
        this.status = status;
        this.fieldErrors = fieldErrors;
        this.reason = reason;
    }
}

async function apiRequest(path, { method = "GET", body, query, authHeader = authStore.getAuthHeader() } = {}) {
    const headers = {
        Accept: "application/json",
        // Makes Spring Security answer 401 without "WWW-Authenticate", so the browser
        // does not open its native Basic Auth popup over our own login form.
        "X-Requested-With": "XMLHttpRequest"
    };
    if (authHeader) {
        headers.Authorization = authHeader;
    }
    if (body !== undefined) {
        headers["Content-Type"] = "application/json";
    }

    let response;
    try {
        response = await fetch(buildUrl(path, query), {
            method,
            headers,
            body: body === undefined ? undefined : JSON.stringify(body)
        });
    } catch (networkError) {
        throw new ApiError(HTTP_STATUS.NETWORK_ERROR, FALLBACK_ERROR_MESSAGES[HTTP_STATUS.NETWORK_ERROR],
            {}, networkError.message);
    }

    if (response.status === HTTP_STATUS.NO_CONTENT) {
        return null;
    }
    const payload = await readJsonBody(response);
    if (!response.ok) {
        throw toApiError(response.status, payload);
    }
    return payload;
}

function buildUrl(path, query) {
    if (!query) {
        return path;
    }
    const params = new URLSearchParams();
    Object.entries(query)
        .filter(([, value]) => value !== null && value !== undefined)
        .forEach(([key, value]) => params.append(key, value));
    const queryString = params.toString();
    return queryString ? `${path}?${queryString}` : path;
}

/** Security-layer errors (401/403) may come without a JSON body, so only JSON is parsed. */
async function readJsonBody(response) {
    const contentType = response.headers.get("Content-Type") ?? "";
    return contentType.includes("application/json") ? response.json() : null;
}

function toApiError(status, payload) {
    const message = payload?.message || FALLBACK_ERROR_MESSAGES[status] || GENERIC_ERROR_MESSAGE;
    return new ApiError(status, message, payload?.fieldErrors ?? {}, payload?.error ?? null);
}

/* =============================== DOM helpers =============================== */

const byId = (id) => document.getElementById(id);

function createElement(tag, { className, text, dataset, attrs } = {}, children = []) {
    const element = document.createElement(tag);
    if (className) {
        element.className = className;
    }
    if (text !== undefined && text !== null) {
        element.textContent = String(text);
    }
    if (dataset) {
        Object.assign(element.dataset, dataset);
    }
    if (attrs) {
        Object.entries(attrs).forEach(([name, value]) => element.setAttribute(name, value));
    }
    // Strings are appended as text nodes, which keeps server data safe from HTML injection.
    children
        .filter((child) => child !== null && child !== undefined && child !== false)
        .forEach((child) => element.append(typeof child === "number" ? String(child) : child));
    return element;
}

function createEmptyState(message) {
    return createElement("div", { className: "empty-state", text: message });
}

function createEmptyRow(columnCount, message) {
    return createElement("tr", {}, [
        createElement("td", { className: "empty-state", text: message, attrs: { colspan: columnCount } })
    ]);
}

function createCell(content, className) {
    return createElement("td", { className }, [content]);
}

function createStatusBadge(status) {
    return createElement("span", { className: `badge badge--${status.toLowerCase()}`, text: status });
}

function createActivityBadge(active) {
    return active
        ? createElement("span", { className: "badge badge--active", text: "ACTIVE" })
        : createElement("span", { className: "badge badge--inactive", text: "INACTIVE" });
}

function createActionButton(label, action, id, variant) {
    return createElement("button", {
        className: `btn btn--small ${variant}`,
        text: label,
        attrs: { type: "button" },
        dataset: { action, id }
    });
}

function createMetaItem(label, value) {
    return createElement("li", {}, [createElement("strong", { text: label }), value]);
}

/* ================================ Formatting =============================== */

function formatDateTime(isoValue) {
    return isoValue ? DATE_TIME_FORMAT.format(new Date(isoValue)) : EMPTY_VALUE;
}

function formatTimeRange(startIso, endIso) {
    const start = new Date(startIso);
    const end = new Date(endIso);
    const endText = start.toDateString() === end.toDateString()
        ? TIME_FORMAT.format(end)
        : DATE_TIME_FORMAT.format(end);
    return `${DATE_TIME_FORMAT.format(start)} – ${endText}`;
}

function formatGuests(count) {
    return `${count} ${Number(count) === 1 ? "guest" : "guests"}`;
}

function humanizeIdentifier(identifier) {
    const spaced = identifier
        .replace(/_/g, " ")
        .replace(/([a-z])([A-Z])/g, "$1 $2")
        .toLowerCase();
    return spaced.charAt(0).toUpperCase() + spaced.slice(1);
}

/** Converts a "datetime-local" value (browser local time) into an ISO-8601 instant for the API. */
function toIsoInstant(localValue) {
    return localValue ? new Date(localValue).toISOString() : "";
}

function toLocalInputValue(date) {
    const pad = (value) => String(value).padStart(2, "0");
    return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`
        + `T${pad(date.getHours())}:${pad(date.getMinutes())}`;
}

/** Empty inputs are sent as null so the server can report them as missing. */
function toNumberOrNull(value) {
    return String(value).trim() === "" ? null : Number(value);
}

function emptyToNull(value) {
    return value === "" ? null : value;
}

/* ================================== Toasts ================================= */

function showToast(type, title, message, details = []) {
    const closeButton = createElement("button", {
        className: "icon-btn",
        text: "×",
        attrs: { type: "button", "aria-label": "Dismiss notification" }
    });
    const body = createElement("div", { className: "toast__body" }, [
        createElement("p", { className: "toast__title", text: title }),
        message ? createElement("p", { className: "toast__message", text: message }) : null,
        details.length > 0
            ? createElement("ul", { className: "toast__details" },
                details.map((detail) => createElement("li", { text: detail })))
            : null
    ]);
    const toast = createElement("div", {
        className: `toast toast--${type}`,
        attrs: { role: type === "error" ? "alert" : "status" }
    }, [body, closeButton]);

    closeButton.addEventListener("click", () => dismissToast(toast));
    byId("toast-container").append(toast);
    setTimeout(() => dismissToast(toast), type === "error" ? ERROR_TOAST_DURATION_MS : TOAST_DURATION_MS);
}

function dismissToast(toast) {
    if (!toast.isConnected || toast.classList.contains("toast--leaving")) {
        return;
    }
    toast.classList.add("toast--leaving");
    setTimeout(() => toast.remove(), TOAST_EXIT_ANIMATION_MS);
}

function notifySuccess(message) {
    showToast("success", "Success", message);
}

/* ============================== Error handling ============================= */

function clearFieldErrors(container) {
    container.querySelectorAll("[data-error-for]").forEach((errorElement) => {
        errorElement.textContent = "";
        errorElement.closest(".field")?.classList.remove("has-error");
    });
}

function displayFieldErrors(container, fieldErrors) {
    Object.entries(fieldErrors).forEach(([field, message]) => {
        const errorElement = container.querySelector(`[data-error-for="${CSS.escape(field)}"]`);
        if (errorElement) {
            errorElement.textContent = message;
            errorElement.closest(".field")?.classList.add("has-error");
        }
    });
}

function handleError(error, fieldErrorContainer) {
    if (!(error instanceof ApiError)) {
        console.error(error);
        showToast("error", "Error", GENERIC_ERROR_MESSAGE);
        return;
    }
    if (error.status === HTTP_STATUS.UNAUTHORIZED && state.user) {
        endSession();
        showToast("error", "Session expired", "Your credentials are no longer valid. Please sign in again.");
        return;
    }
    if (fieldErrorContainer) {
        displayFieldErrors(fieldErrorContainer, error.fieldErrors);
    }
    const details = Object.entries(error.fieldErrors)
        .map(([field, message]) => `${humanizeIdentifier(field)}: ${message}`);
    const title = error.reason ?? (error.status ? `Error ${error.status}` : "Connection error");
    showToast("error", title, error.message, details);
}

/** Runs a UI action with the trigger disabled while the request is in flight. */
async function runAction(trigger, task, fieldErrorContainer) {
    if (trigger) {
        trigger.disabled = true;
    }
    try {
        await task();
    } catch (error) {
        handleError(error, fieldErrorContainer);
    } finally {
        if (trigger) {
            trigger.disabled = false;
        }
    }
}

function submitForm(form, task) {
    clearFieldErrors(form);
    return runAction(form.querySelector('[type="submit"]'), task, form);
}

async function loadList({ showPlaceholder, request, render }) {
    showPlaceholder("Loading...");
    try {
        render(await request());
    } catch (error) {
        showPlaceholder("Could not load data.");
        handleError(error);
    }
}

/* ============================ Views and session ============================ */

function showView(viewId) {
    VIEW_IDS.forEach((id) => {
        byId(id).hidden = id !== viewId;
    });
}

function activateTab(tabButton) {
    tabButton.closest(".tabs").querySelectorAll(".tab").forEach((tab) => {
        const isActive = tab === tabButton;
        tab.classList.toggle("is-active", isActive);
        tab.setAttribute("aria-selected", String(isActive));
        byId(tab.dataset.tabTarget).hidden = !isActive;
    });
}

function renderUserPanel(user) {
    byId("user-name").textContent = user.fullName;
    const roleBadge = byId("user-role");
    roleBadge.textContent = user.role;
    roleBadge.className = `role-badge role-badge--${user.role.toLowerCase()}`;
    byId("user-panel").hidden = false;
}

function startSession(user) {
    state.user = user;
    renderUserPanel(user);
    if (user.role === ROLE_ADMIN) {
        showView("admin-view");
        loadAdminReservations();
        loadAdminTables();
    } else {
        showView("client-view");
        initSearchDefaults();
        loadMyReservations();
    }
}

function endSession() {
    authStore.clear();
    state.user = null;
    state.tablesById = new Map();
    state.lastSearch = null;
    byId("user-panel").hidden = true;
    resetDynamicContent();
    showView("auth-view");
}

/** Removes data rendered for the previous user so it never leaks to the next one. */
function resetDynamicContent() {
    document.querySelectorAll("dialog[open]").forEach((dialog) => dialog.close());
    document.querySelectorAll(".tabs").forEach((tabs) => activateTab(tabs.querySelector(".tab")));
    ["available-tables", "my-reservations", "admin-reservations", "admin-tables", "notifications-list"]
        .forEach((id) => byId(id).replaceChildren());
    byId("available-section").hidden = true;
    byId("reservation-comment").value = "";
}

async function restoreSession() {
    const authHeader = authStore.getAuthHeader();
    if (!authHeader) {
        showView("auth-view");
        return;
    }
    try {
        const user = await apiRequest(API.ME, { authHeader });
        authStore.save(authHeader, user);
        startSession(user);
    } catch (error) {
        endSession();
        if (!(error instanceof ApiError && error.status === HTTP_STATUS.UNAUTHORIZED)) {
            handleError(error);
        }
    }
}

/* ================================== Auth =================================== */

async function signIn(email, password) {
    const authHeader = encodeBasicCredentials(email, password);
    const user = await apiRequest(API.ME, { authHeader });
    authStore.save(authHeader, user);
    startSession(user);
    return user;
}

function handleLoginSubmit(event) {
    event.preventDefault();
    const form = event.currentTarget;
    const { email, password } = form.elements;
    submitForm(form, async () => {
        const user = await signIn(email.value, password.value);
        form.reset();
        notifySuccess(`Welcome back, ${user.fullName}!`);
    });
}

function handleRegisterSubmit(event) {
    event.preventDefault();
    const form = event.currentTarget;
    const { fullName, email, password } = form.elements;
    submitForm(form, async () => {
        const createdUser = await apiRequest(API.REGISTER, {
            method: "POST",
            authHeader: null,
            body: { email: email.value, password: password.value, fullName: fullName.value }
        });
        // Sign in with the email exactly as the server stored it.
        await signIn(createdUser.email, password.value);
        form.reset();
        notifySuccess(`Account created. Welcome, ${createdUser.fullName}!`);
    });
}

function logout() {
    endSession();
    notifySuccess("You have been logged out.");
}

/* ================================ Client view ============================== */

function initSearchDefaults() {
    const { startTime, endTime } = byId("search-form").elements;
    const start = new Date();
    start.setMinutes(0, 0, 0);
    start.setTime(start.getTime() + DEFAULT_SEARCH_START_OFFSET_HOURS * MILLIS_PER_HOUR);
    const end = new Date(start.getTime() + DEFAULT_SEARCH_DURATION_HOURS * MILLIS_PER_HOUR);
    startTime.value = toLocalInputValue(start);
    endTime.value = toLocalInputValue(end);
}

function handleSearchSubmit(event) {
    event.preventDefault();
    const form = event.currentTarget;
    const { startTime, endTime, guestCount } = form.elements;
    const criteria = {
        startTime: toIsoInstant(startTime.value),
        endTime: toIsoInstant(endTime.value),
        guestCount: guestCount.value
    };
    submitForm(form, () => searchAvailableTables(criteria));
}

async function searchAvailableTables(criteria) {
    const tables = await apiRequest(API.AVAILABLE_TABLES, { query: criteria });
    state.lastSearch = criteria;
    renderAvailableTables(tables, criteria);
}

function renderAvailableTables(tables, criteria) {
    byId("available-section").hidden = false;
    byId("search-summary").textContent =
        `${formatTimeRange(criteria.startTime, criteria.endTime)} · ${formatGuests(criteria.guestCount)}`;

    const cards = tables.map((table) => createElement("div", { className: "table-card" }, [
        createElement("span", { className: "table-card__name", text: table.tableName }),
        createElement("span", { className: "muted", text: `Seats up to ${table.capacity}` }),
        createActionButton("Reserve this table", "reserve-table", table.id, "btn--primary")
    ]));
    byId("available-tables").replaceChildren(
        ...(cards.length > 0
            ? cards
            : [createEmptyState("No tables are available for the selected time and party size.")])
    );
}

function reserveTable(button) {
    const criteria = state.lastSearch;
    const section = byId("available-section");
    const commentInput = byId("reservation-comment");
    clearFieldErrors(section);
    return runAction(button, async () => {
        const reservation = await apiRequest(API.RESERVATIONS, {
            method: "POST",
            body: {
                tableId: Number(button.dataset.id),
                startTime: criteria.startTime,
                endTime: criteria.endTime,
                guestCount: toNumberOrNull(criteria.guestCount),
                comment: emptyToNull(commentInput.value)
            }
        });
        commentInput.value = "";
        notifySuccess(`Reservation #${reservation.id} at ${reservation.tableName} was created `
            + `with status ${reservation.status}.`);
        await Promise.all([searchAvailableTables(criteria), loadMyReservations()]);
    }, section);
}

function loadMyReservations() {
    const container = byId("my-reservations");
    return loadList({
        showPlaceholder: (message) => container.replaceChildren(createEmptyState(message)),
        request: () => apiRequest(API.MY_RESERVATIONS),
        render: (reservations) => container.replaceChildren(
            ...(reservations.length > 0
                ? reservations.map(createMyReservationCard)
                : [createEmptyState("You have no reservations yet. Book a table to get started!")])
        )
    });
}

function createMyReservationCard(reservation) {
    return createElement("article", {
        className: `reservation-card reservation-card--${reservation.status.toLowerCase()}`
    }, [
        createElement("div", { className: "reservation-card__header" }, [
            createElement("h3", { className: "reservation-card__title", text: reservation.tableName }),
            createStatusBadge(reservation.status)
        ]),
        createElement("ul", { className: "reservation-card__meta" }, [
            createMetaItem("When", formatTimeRange(reservation.startTime, reservation.endTime)),
            createMetaItem("Guests", reservation.guestCount),
            createMetaItem("Comment", reservation.comment || EMPTY_VALUE),
            createMetaItem("Booking", `#${reservation.id}`)
        ]),
        createElement("div", { className: "button-group" }, [
            createActionButton("Notifications", "show-notifications", reservation.id, "btn--ghost"),
            createActionButton("Cancel reservation", "cancel-my-reservation", reservation.id, "btn--danger")
        ])
    ]);
}

function cancelMyReservation(button) {
    const reservationId = button.dataset.id;
    if (!window.confirm(`Cancel reservation #${reservationId}?`)) {
        return Promise.resolve();
    }
    return runAction(button, async () => {
        const reservation = await apiRequest(`${API.RESERVATIONS}/${reservationId}/cancel`, { method: "PATCH" });
        notifySuccess(`Reservation #${reservation.id} is now ${reservation.status}.`);
        await loadMyReservations();
    });
}

function showNotifications(button) {
    const reservationId = button.dataset.id;
    return runAction(button, async () => {
        const notifications = await apiRequest(`${API.RESERVATIONS}/${reservationId}/notifications`);
        renderNotifications(reservationId, notifications);
        byId("notifications-dialog").showModal();
    });
}

function renderNotifications(reservationId, notifications) {
    byId("notifications-title").textContent = `Notifications for reservation #${reservationId}`;
    const items = notifications.map((notification) => createElement("li", {
        className: notification.read ? "notification-item" : "notification-item notification-item--unread"
    }, [
        createElement("div", { className: "notification-item__header" }, [
            createElement("span", { text: humanizeIdentifier(notification.eventType) }),
            createElement("span", { text: formatDateTime(notification.createdAt) })
        ]),
        createElement("p", { className: "notification-item__message", text: notification.message })
    ]));
    byId("notifications-list").replaceChildren(
        ...(items.length > 0
            ? items
            : [createElement("li", { className: "empty-state", text: "No notifications for this reservation yet." })])
    );
}

/* ========================= Admin view: reservations ======================== */

function loadAdminReservations() {
    const tableBody = byId("admin-reservations");
    const status = state.adminStatusFilter === STATUS_FILTER_ALL ? null : state.adminStatusFilter;
    return loadList({
        showPlaceholder: (message) =>
            tableBody.replaceChildren(createEmptyRow(ADMIN_RESERVATION_COLUMN_COUNT, message)),
        request: () => apiRequest(API.ADMIN_RESERVATIONS, { query: { status } }),
        render: (reservations) => tableBody.replaceChildren(
            ...(reservations.length > 0
                ? reservations.map(createAdminReservationRow)
                : [createEmptyRow(ADMIN_RESERVATION_COLUMN_COUNT, "No reservations match this filter.")])
        )
    });
}

function createAdminReservationRow(reservation) {
    return createElement("tr", {}, [
        createCell(`#${reservation.id}`),
        createCell(reservation.userFullName),
        createCell(reservation.tableName),
        createCell(formatTimeRange(reservation.startTime, reservation.endTime)),
        createCell(reservation.guestCount),
        createCell(reservation.comment || EMPTY_VALUE, "data-table__comment"),
        createCell(createStatusBadge(reservation.status)),
        createCell(createElement("div", { className: "button-group" }, [
            createActionButton("Confirm", "admin-confirm", reservation.id, "btn--success"),
            createActionButton("Reject", "admin-reject", reservation.id, "btn--danger"),
            createActionButton("Cancel", "admin-cancel", reservation.id, "btn--ghost"),
            createActionButton("Notifications", "show-notifications", reservation.id, "btn--ghost")
        ]), "data-table__actions")
    ]);
}

function applyStatusFilter(chip) {
    state.adminStatusFilter = chip.dataset.status;
    chip.parentElement.querySelectorAll(".chip").forEach((other) => {
        other.classList.toggle("is-active", other === chip);
    });
    return loadAdminReservations();
}

/**
 * Sends a lifecycle action to the server. All buttons are always offered: whether a transition
 * is allowed is decided solely by the backend State Pattern, which answers 409 when it is not.
 */
function changeReservationStatus(button, transition, confirmationMessage) {
    const reservationId = button.dataset.id;
    if (confirmationMessage && !window.confirm(`${confirmationMessage} #${reservationId}?`)) {
        return Promise.resolve();
    }
    return runAction(button, async () => {
        const reservation = await apiRequest(`${API.ADMIN_RESERVATIONS}/${reservationId}/${transition}`, {
            method: "PATCH"
        });
        notifySuccess(`Reservation #${reservation.id} is now ${reservation.status}.`);
        await loadAdminReservations();
    });
}

/* ============================ Admin view: tables =========================== */

function loadAdminTables() {
    const tableBody = byId("admin-tables");
    return loadList({
        showPlaceholder: (message) => tableBody.replaceChildren(createEmptyRow(ADMIN_TABLE_COLUMN_COUNT, message)),
        request: () => apiRequest(API.ADMIN_TABLES),
        render: (tables) => {
            state.tablesById = new Map(tables.map((table) => [String(table.id), table]));
            tableBody.replaceChildren(
                ...(tables.length > 0
                    ? tables.map(createAdminTableRow)
                    : [createEmptyRow(ADMIN_TABLE_COLUMN_COUNT, "No tables yet. Add the first one above.")])
            );
        }
    });
}

function createAdminTableRow(table) {
    return createElement("tr", {}, [
        createCell(`#${table.id}`),
        createCell(table.tableName),
        createCell(table.capacity),
        createCell(createActivityBadge(table.active)),
        createCell(formatDateTime(table.createdAt)),
        createCell(createElement("div", { className: "button-group" }, [
            createActionButton("Edit", "edit-table", table.id, "btn--ghost"),
            createActionButton(table.active ? "Deactivate" : "Activate", "toggle-table", table.id,
                table.active ? "btn--ghost" : "btn--success"),
            createActionButton("Delete", "delete-table", table.id, "btn--danger")
        ]), "data-table__actions")
    ]);
}

function updateTable(tableId, body) {
    return apiRequest(`${API.ADMIN_TABLES}/${tableId}`, { method: "PUT", body });
}

function handleCreateTableSubmit(event) {
    event.preventDefault();
    const form = event.currentTarget;
    const { tableName, capacity, active } = form.elements;
    submitForm(form, async () => {
        const table = await apiRequest(API.ADMIN_TABLES, {
            method: "POST",
            body: { tableName: tableName.value, capacity: toNumberOrNull(capacity.value), active: active.checked }
        });
        form.reset();
        notifySuccess(`Table "${table.tableName}" was created.`);
        await loadAdminTables();
    });
}

function openEditTableDialog(button) {
    const table = state.tablesById.get(button.dataset.id);
    const form = byId("edit-table-form");
    const { id, tableName, capacity, active } = form.elements;
    clearFieldErrors(form);
    id.value = table.id;
    tableName.value = table.tableName;
    capacity.value = table.capacity;
    active.checked = table.active;
    byId("edit-table-dialog").showModal();
}

function handleEditTableSubmit(event) {
    event.preventDefault();
    const form = event.currentTarget;
    const { id, tableName, capacity, active } = form.elements;
    submitForm(form, async () => {
        const table = await updateTable(id.value, {
            tableName: tableName.value,
            capacity: toNumberOrNull(capacity.value),
            active: active.checked
        });
        byId("edit-table-dialog").close();
        notifySuccess(`Table "${table.tableName}" was updated.`);
        await loadAdminTables();
    });
}

function toggleTableActive(button) {
    const table = state.tablesById.get(button.dataset.id);
    return runAction(button, async () => {
        const updated = await updateTable(table.id, {
            tableName: table.tableName,
            capacity: table.capacity,
            active: !table.active
        });
        notifySuccess(`Table "${updated.tableName}" is now ${updated.active ? "active" : "inactive"}.`);
        await loadAdminTables();
    });
}

function deleteTable(button) {
    const table = state.tablesById.get(button.dataset.id);
    if (!window.confirm(`Delete table "${table.tableName}"? This cannot be undone.`)) {
        return Promise.resolve();
    }
    return runAction(button, async () => {
        await apiRequest(`${API.ADMIN_TABLES}/${table.id}`, { method: "DELETE" });
        notifySuccess(`Table "${table.tableName}" was deleted.`);
        await loadAdminTables();
    });
}

/* ============================== Event wiring =============================== */

const CLICK_ACTIONS = Object.freeze({
    "logout": logout,
    "switch-tab": activateTab,
    "close-dialog": (button) => button.closest("dialog").close(),
    "reserve-table": reserveTable,
    "cancel-my-reservation": cancelMyReservation,
    "show-notifications": showNotifications,
    "refresh-my-reservations": loadMyReservations,
    "filter-status": applyStatusFilter,
    "refresh-admin-reservations": loadAdminReservations,
    "admin-confirm": (button) => changeReservationStatus(button, "confirm"),
    "admin-reject": (button) => changeReservationStatus(button, "reject", "Reject reservation"),
    "admin-cancel": (button) => changeReservationStatus(button, "cancel", "Cancel reservation"),
    "refresh-tables": loadAdminTables,
    "edit-table": openEditTableDialog,
    "toggle-table": toggleTableActive,
    "delete-table": deleteTable
});

function handleDocumentClick(event) {
    const trigger = event.target.closest("[data-action]");
    const handler = trigger ? CLICK_ACTIONS[trigger.dataset.action] : undefined;
    if (handler) {
        handler(trigger);
    }
}

function init() {
    document.addEventListener("click", handleDocumentClick);
    byId("login-form").addEventListener("submit", handleLoginSubmit);
    byId("register-form").addEventListener("submit", handleRegisterSubmit);
    byId("search-form").addEventListener("submit", handleSearchSubmit);
    byId("create-table-form").addEventListener("submit", handleCreateTableSubmit);
    byId("edit-table-form").addEventListener("submit", handleEditTableSubmit);
    restoreSession();
}

document.addEventListener("DOMContentLoaded", init);
