// Shared by every page. The frontend is served by the API itself, so all URLs are relative.
'use strict';

const BLOOD_TYPES = ['A+', 'A-', 'B+', 'B-', 'AB+', 'AB-', 'O+', 'O-'];

// ----- safe HTML: every ${value} is escaped unless it is itself the result of html`` -----

class SafeHtml {
    constructor(text) { this.text = text; }
    toString() { return this.text; }
}

function escapeHtml(value) {
    return String(value ?? '').replace(/[&<>"']/g,
        c => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
}

function html(strings, ...values) {
    const render = v => Array.isArray(v) ? v.map(render).join('') : v instanceof SafeHtml ? v.text : escapeHtml(v);
    return new SafeHtml(strings.reduce((out, s, i) => out + s + (i < values.length ? render(values[i]) : ''), ''));
}

// ----- session -----

const Session = {
    get token() { return localStorage.getItem('authToken'); },

    // The role comes from the token itself, so the two can never disagree.
    get role() {
        try {
            const payload = this.token.split('.')[1].replace(/-/g, '+').replace(/_/g, '/');
            const claims = JSON.parse(atob(payload));
            return claims.exp * 1000 > Date.now() ? claims.role : null;
        } catch {
            return null;
        }
    },

    start(token) { localStorage.setItem('authToken', token); },
    clear() { localStorage.removeItem('authToken'); },

    home(role = this.role) {
        return role === 'DONOR' ? 'donor_dash.html' : role === 'RECIPIENT' ? 'recipient_dash.html' : 'login.html';
    },

    logout() {
        this.clear();
        location.href = 'index.html';
    }
};

// ----- API -----

async function api(path, { method = 'GET', body } = {}) {
    const headers = {};
    if (body !== undefined) headers['Content-Type'] = 'application/json';
    if (Session.role) headers['Authorization'] = `Bearer ${Session.token}`;

    const response = await fetch(`/api${path}`, {
        method,
        headers,
        body: body === undefined ? undefined : JSON.stringify(body)
    });

    // An expired or rejected session goes back to the login page (but a failed login does not).
    if (response.status === 401 && !path.startsWith('/auth/')) {
        Session.clear();
        location.href = 'login.html';
        throw new Error('Please log in again');
    }
    const data = response.status === 204 ? null : await response.json().catch(() => null);
    if (!response.ok) {
        throw new Error(data?.message || `Request failed (${response.status})`);
    }
    return data;
}

// ----- formatting -----

// A bare "yyyy-mm-dd" would be read as UTC, so give it a local time.
const toDate = value => new Date(value.length === 10 ? `${value}T00:00` : value);
const formatDate = value => value ? toDate(value).toLocaleDateString(undefined, { dateStyle: 'medium' }) : '-';
const titleCase = value => value ? value.charAt(0) + value.slice(1).toLowerCase() : '-';
const STATUS_NAMES = { PENDING: 'Waiting', MATCHED: 'Donor found', FULFILLED: 'Donated', CANCELLED: 'Cancelled', EXPIRED: 'Expired' };
const badge = status => html`<span class="badge ${status.toLowerCase()}">${STATUS_NAMES[status] || status}</span>`;

// ----- blood groups -----

/** Red cell rule: a donor may not carry an antigen (A, B or Rh) that the recipient lacks. */
function canDonate(from, to) {
    return ['A', 'B', '+'].every(antigen => !from.includes(antigen) || to.includes(antigen));
}

/** "Needed today", "Needed in 3 days" and so on. */
function dueText(requiredBy) {
    const days = Math.round((toDate(requiredBy.slice(0, 10)) - new Date().setHours(0, 0, 0, 0)) / 86400000);
    if (days < 0) return `Was needed ${formatDate(requiredBy)}`;
    if (days === 0) return 'Needed today';
    if (days === 1) return 'Needed tomorrow';
    return days <= 14 ? `Needed in ${days} days` : `Needed by ${formatDate(requiredBy)}`;
}

// ----- page shell -----

const NAV = {
    DONOR: [
        ['donor_dash.html', 'Home'],
        ['request_page.html', 'Find requests'],
        ['track_donations.html', 'My donations'],
        ['donation_calendar.html', 'Calendar'],
        ['matches.html', 'Matches'],
        ['recipients.html', 'Recipients'],
        ['profile_page.html', 'Profile']
    ],
    RECIPIENT: [
        ['recipient_dash.html', 'Home'],
        ['requests.html', 'Request blood'],
        ['request_track.html', 'Open requests'],
        ['request_hist.html', 'History'],
        ['matches.html', 'Matches'],
        ['donors.html', 'Donors'],
        ['profile_page.html', 'Profile']
    ]
};

const BRAND = html`<a class="brand" href="index.html"><img src="assets/favicon.svg" alt="">OneDrop</a>`;

/** Guards a signed-in page and draws its sidebar. Returns the role, or null after redirecting. */
function setupPage(...allowed) {
    const role = Session.role;
    if (!role || !allowed.includes(role)) {
        location.replace(Session.home(role));
        return null;
    }
    const current = location.pathname.split('/').pop();
    const sidebar = document.createElement('aside');
    sidebar.className = 'sidebar';
    sidebar.innerHTML = html`
        ${BRAND}
        <nav aria-label="Main">${NAV[role].map(([href, label]) =>
            html`<a href="${href}" class="${href === current ? 'active' : ''}">${label}</a>`)}</nav>
        <button type="button" class="logout">Log out</button>`.text;
    sidebar.querySelector('.logout').addEventListener('click', () => Session.logout());
    document.querySelector('.layout').prepend(sidebar);

    // Keep the current page visible in the scrolling menu on phones.
    const nav = sidebar.querySelector('nav');
    const active = nav.querySelector('.active');
    if (active) nav.scrollLeft = active.offsetLeft - nav.offsetLeft - 40;
    return role;
}

/** Loads rows into a table body, with loading, empty and error states. */
async function fillTable(tbody, columns, load, emptyText, row) {
    const note = text => html`<tr><td class="empty" colspan="${columns}">${text}</td></tr>`.text;
    tbody.innerHTML = note('Loading...');
    try {
        const items = await load();
        tbody.innerHTML = items.length ? items.map(item => row(item).text).join('') : note(emptyText);
        // Column names are repeated on each cell for the stacked phone layout.
        const headings = [...tbody.closest('table').querySelectorAll('th')].map(th => th.textContent);
        if (items.length) {
            tbody.querySelectorAll('tr').forEach(tr =>
                [...tr.cells].forEach((cell, i) => cell.dataset.label = headings[i]));
        }
        return items;
    } catch (error) {
        tbody.innerHTML = note(error.message);
        return [];
    }
}

function showMessage(text, isError = false) {
    const element = document.getElementById('message');
    element.textContent = text;
    element.classList.toggle('error', isError);
}

// ----- request tickets -----

function ticketLabel(type, note, style = '') {
    return html`<div class="ticket-label ${style}"><strong>${type}</strong>${note ? html`<span>${note}</span>` : ''}</div>`;
}

/** An open request, as donors see it. */
function requestCard(request, canAccept) {
    const urgency = request.urgency;
    return html`
        <article class="ticket">
            ${ticketLabel(request.bloodType, urgency && titleCase(urgency), (urgency || '').toLowerCase())}
            <div class="ticket-body">
                <h3>${request.hospital || 'Unknown hospital'}</h3>
                <p class="due">${dueText(request.requiredBy)}</p>
                <p class="muted">${request.city || '-'}${request.distanceKm == null ? '' : `, ${request.distanceKm.toFixed(1)} km away`}</p>
                <p>Patient: ${request.patientName}</p>
                ${canAccept ? html`<button class="btn small" data-accept="${request.id}">Accept request</button>` : ''}
            </div>
        </article>`;
}

/** One of the recipient's own open requests, with its progress and actions. */
function ownRequestCard(r) {
    const matched = r.status === 'MATCHED';
    return html`
        <article class="ticket">
            ${ticketLabel(r.bloodType, r.urgency && titleCase(r.urgency), (r.urgency || '').toLowerCase())}
            <div class="ticket-body">
                <h3>${r.hospital}</h3>
                <p class="due">${dueText(r.requiredBy)}</p>
                <p>Patient: ${r.patientName}</p>
                <ol class="steps" aria-label="Progress">
                    <li class="done">Posted</li>
                    <li class="${matched ? 'done' : ''}">Donor found</li>
                    <li>Donated</li>
                </ol>
                ${matched
                    ? html`<p><strong>${r.donorName}</strong> is donating. Call <a href="tel:${r.donorPhone}">${r.donorPhone}</a></p>`
                    : html`<p class="muted">Waiting for a compatible donor to accept.</p>`}
                ${matched && dueText(r.requiredBy).startsWith('Was needed')
                    ? html`<p class="muted">Did the donation happen? Confirm within 3 days of that date, or this request closes.</p>` : ''}
                <div class="actions">
                    ${matched ? html`<button class="btn small" data-complete="${r.id}">Mark as donated</button>` : ''}
                    <button class="btn small quiet" data-cancel="${r.id}">Cancel request</button>
                </div>
            </div>
        </article>`;
}

/** Draws the recipient's open requests into a .cards box and wires up their buttons. */
function setupOpenRequests(box, onLoad = () => {}) {
    async function refresh() {
        try {
            const all = await api('/requests/mine');
            const open = all.filter(r => r.status === 'PENDING' || r.status === 'MATCHED');
            box.innerHTML = open.length
                ? open.map(r => ownRequestCard(r).text).join('')
                : '<div class="empty">You have no open requests.<br><a class="btn" href="requests.html">Request blood</a></div>';
            onLoad(all);
        } catch (error) {
            box.innerHTML = html`<p class="empty">${error.message}</p>`.text;
        }
    }
    box.addEventListener('click', e => {
        const { complete, cancel } = e.target.dataset;
        if (complete) runAction(e.target, `/requests/${complete}/complete`, 'PUT', refresh, 'Has the donation taken place?', 'Marked as donated');
        if (cancel) runAction(e.target, `/requests/${cancel}/cancel`, 'PUT', refresh, 'Cancel this request?', 'Request cancelled');
    });
    refresh();
}

// ----- dialogs and actions -----

function toast(text, isError = false) {
    document.querySelector('.toast')?.remove();
    const element = document.createElement('div');
    element.className = isError ? 'toast error' : 'toast';
    element.setAttribute('role', 'status');
    element.textContent = text;
    document.body.append(element);
    setTimeout(() => element.remove(), 4000);
}

function ask(question, confirmLabel) {
    const dialog = document.createElement('dialog');
    dialog.innerHTML = html`
        <form method="dialog">
            <h2>${question}</h2>
            <div class="actions">
                <button class="btn quiet" value="no">Go back</button>
                <button class="btn" value="yes">${confirmLabel}</button>
            </div>
        </form>`.text;
    document.body.append(dialog);
    dialog.showModal();
    return new Promise(resolve => dialog.addEventListener('close', () => {
        resolve(dialog.returnValue === 'yes');
        dialog.remove();
    }));
}

/** Runs an action from a button after confirming it, then refreshes. */
async function runAction(button, path, method, refresh, question, done) {
    const label = button.textContent.trim();
    if (question && !await ask(question, label)) return;
    button.disabled = true;
    try {
        await api(path, { method });
        if (done) toast(done);
    } catch (error) {
        toast(error.message, true);
    }
    await refresh();
}
