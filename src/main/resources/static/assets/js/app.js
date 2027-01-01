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

const HOMES = { DONOR: 'donor_dash.html', RECIPIENT: 'recipient_dash.html', STAFF: 'staff.html', ADMIN: 'admin.html' };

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
        return HOMES[role] || 'login.html';
    },

    logout() {
        this.clear();
        location.href = 'index.html';
    }
};

// ----- API -----

async function api(path, { method = 'GET', body } = {}) {
    const headers = {};
    const upload = body instanceof FormData; // the browser sets its own content type for files
    if (body !== undefined && !upload) headers['Content-Type'] = 'application/json';
    if (Session.role) headers['Authorization'] = `Bearer ${Session.token}`;

    const response = await fetch(`/api${path}`, {
        method,
        headers,
        body: body === undefined || upload ? body : JSON.stringify(body)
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

const DIRECTORY = ['directory.html', 'Hospitals and banks'];
const ALERTS = ['alerts.html', 'Alerts'];
const NAV = {
    DONOR: [
        ['donor_dash.html', 'Home'],
        ['request_page.html', 'Find requests'],
        ['track_donations.html', 'My donations'],
        ['donation_calendar.html', 'Calendar'],
        ['matches.html', 'Matches'],
        ['recipients.html', 'Recipients'],
        DIRECTORY,
        ALERTS,
        ['profile_page.html', 'Profile']
    ],
    RECIPIENT: [
        ['recipient_dash.html', 'Home'],
        ['requests.html', 'Request blood'],
        ['request_track.html', 'Open requests'],
        ['request_hist.html', 'History'],
        ['matches.html', 'Matches'],
        ['donors.html', 'Donors'],
        DIRECTORY,
        ALERTS,
        ['profile_page.html', 'Profile']
    ],
    STAFF: [['staff.html', 'Our needs'], DIRECTORY, ALERTS],
    ADMIN: [['admin.html', 'Manage']]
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
    if (role !== 'ADMIN') watchAlerts();
    return role;
}

// ----- alerts -----

function showUnread(count) {
    const link = document.querySelector('.sidebar a[href="alerts.html"]');
    if (!link) return;
    link.querySelector('.count')?.remove();
    if (count) link.insertAdjacentHTML('beforeend', html` <span class="count">${count}<span class="sr-only"> unread</span></span>`.text);
}

/** Checks for news every 20 seconds. A new alert pops up and tells the page to reload its data. */
function watchAlerts() {
    let newest = null;
    async function check() {
        if (document.hidden) return;
        try {
            const { unread, items } = await api('/notifications');
            showUnread(unread);
            const latest = items[0];
            if (newest !== null && latest && latest.id > newest) {
                toast(latest.message);
                document.dispatchEvent(new Event('onedrop:alert'));
            }
            newest = latest ? latest.id : 0;
        } catch { /* try again next time */ }
    }
    check();
    setInterval(check, 20000);
    document.addEventListener('visibilitychange', check);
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

// ----- people and places -----

const KINDS = { INDIVIDUAL: 'Person', HOSPITAL: 'Hospital', BLOOD_BANK: 'Blood bank' };
const kindTag = type => html`<span class="kind ${type.toLowerCase()}">${KINDS[type]}</span>`;

/** The score counts confirmed donations and receipts. It is not an identity or health check. */
function trustBadge(trust) {
    if (!trust) return '';
    return html`<span class="trust" title="Confirmed: ${trust.donations} given, ${trust.received} received">Trust ${trust.score}, ${trust.level.toLowerCase()}</span>`;
}

const HEALTH_FIELDS = [
    ['age', 'Age'], ['weightKg', 'Weight', ' kg'], ['hemoglobin', 'Hemoglobin', ' g/dL'], ['bloodPressure', 'Blood pressure'],
    ['lastCheckup', 'Last check-up'], ['conditions', 'Conditions'], ['medications', 'Medicines'], ['allergies', 'Allergies']];

/** The short medical summary the other side of an active match may see. */
function healthSummary(health, whose) {
    if (!health) return '';
    const rows = HEALTH_FIELDS.filter(([key]) => health[key] != null).map(([key, label, unit = '']) => html`
        <dt>${label}</dt><dd>${key === 'lastCheckup' ? formatDate(health[key]) : health[key]}${unit}</dd>`);
    return html`<details class="health"><summary>${whose} health summary</summary>
        <dl class="details">${rows}</dl><p class="hint">Entered by them. OneDrop has not checked it.</p></details>`;
}

const callLink = phone => html`<a href="tel:${phone}">${phone}</a>`;

/** A hospital or blood bank in the directory. */
function orgCard(o) {
    const groups = BLOOD_TYPES.filter(type => o.stock[type] > 0);
    return html`
        <article class="org">
            ${kindTag(o.type)}
            <h3>${o.name}</h3>
            <p class="muted">${[o.address, o.city].filter(Boolean).join(', ')}</p>
            <p>Phone ${callLink(o.phone)}</p>
            ${o.type !== 'BLOOD_BANK' ? '' : groups.length
                ? html`<p class="stock" aria-label="Units in stock">${groups.map(type => html`<span><strong>${type}</strong> ${o.stock[type]}</span>`)}</p>
                       <p class="hint">Units in stock as of ${formatDate(o.stockUpdatedAt)}. Phone before you go.</p>`
                : html`<p class="muted">No stock listed.</p>`}
        </article>`;
}

// ----- search -----

/** True when every word typed appears somewhere in the given values. */
function matchesSearch(text, values) {
    const haystack = values.filter(Boolean).join(' ').toLowerCase();
    return text.toLowerCase().split(/\s+/).every(word => haystack.includes(word));
}

/**
 * Shows suggestions under a search box. getChoices returns {label, note} items; picking one puts
 * its label in the box. Works with the mouse, touch, arrow keys, Enter and Escape.
 */
function setupSuggestions(input, getChoices, onChange) {
    const list = document.createElement('ul');
    list.id = `${input.id}-list`;
    list.className = 'suggestions';
    list.setAttribute('role', 'listbox');
    list.hidden = true;
    input.after(list);
    Object.entries({ role: 'combobox', autocomplete: 'off', 'aria-controls': list.id, 'aria-autocomplete': 'list' })
        .forEach(([name, value]) => input.setAttribute(name, value));
    let shown = [], active = -1;

    function close() {
        list.hidden = true;
        active = -1;
        input.setAttribute('aria-expanded', 'false');
        input.removeAttribute('aria-activedescendant');
    }
    function open() {
        const text = input.value.trim();
        const seen = new Set();
        shown = getChoices()
            .filter(c => c.label && !seen.has(c.label.toLowerCase()) && seen.add(c.label.toLowerCase()))
            .filter(c => matchesSearch(text, [c.label, c.note]) && c.label.toLowerCase() !== text.toLowerCase())
            .slice(0, 7);
        list.innerHTML = shown.map((c, i) => html`
            <li id="${list.id}-${i}" role="option" data-index="${i}"><span>${c.label}</span><small>${c.note}</small></li>`.text).join('');
        list.hidden = !shown.length;
        active = -1;
        input.setAttribute('aria-expanded', String(!list.hidden));
    }
    function pick(index) {
        input.value = shown[index].label;
        close();
        onChange();
    }

    input.addEventListener('input', () => { open(); onChange(); });
    input.addEventListener('focus', open);
    input.addEventListener('blur', close);
    input.addEventListener('keydown', e => {
        if (e.key === 'Escape') return close();
        if (list.hidden || !['ArrowDown', 'ArrowUp', 'Enter'].includes(e.key)) return;
        if (e.key === 'Enter') return active >= 0 ? (e.preventDefault(), pick(active)) : close();
        e.preventDefault();
        active = (active + (e.key === 'ArrowDown' ? 1 : -1) + shown.length) % shown.length;
        [...list.children].forEach((li, i) => li.setAttribute('aria-selected', String(i === active)));
        input.setAttribute('aria-activedescendant', `${list.id}-${active}`);
    });
    // pointerdown runs before the box loses focus, which would otherwise close the list first
    list.addEventListener('pointerdown', e => {
        const item = e.target.closest('li');
        if (!item) return;
        e.preventDefault();
        pick(Number(item.dataset.index));
    });
    close();
}

/** A row of category buttons with counts. Returns a function that redraws it. */
function setupTabs(box, tabs, onPick) {
    let current = tabs[0][0];
    box.addEventListener('click', e => {
        const button = e.target.closest('button');
        if (!button) return;
        current = button.dataset.tab;
        onPick();
    });
    return counts => {
        box.innerHTML = tabs.map(([key, label]) => html`
            <button type="button" data-tab="${key}" aria-pressed="${key === current}">${label} <span>${counts[key] ?? 0}</span></button>`.text).join('');
        return current;
    };
}

// ----- request tickets -----

function ticketLabel(type, note, style = '') {
    return html`<div class="ticket-label ${style}"><strong>${type}</strong>${note ? html`<span>${note}</span>` : ''}</div>`;
}

const urgencyLabel = r => ticketLabel(r.bloodType, r.urgency && titleCase(r.urgency), (r.urgency || '').toLowerCase());
const patientLine = r => r.patientName === 'Not specified' ? '' : html`<p>Patient: ${r.patientName}</p>`;

/** A hospital asking for three donors posts three requests; donors see them as one card. */
function groupNeeds(requests) {
    const groups = new Map();
    for (const r of requests) {
        const key = r.requesterType === 'INDIVIDUAL' ? r.id
            : [r.requesterName, r.bloodType, r.urgency, r.requiredBy, r.patientName, r.createdAt.slice(0, 16)].join('|');
        const group = groups.get(key);
        if (group) group.donorsNeeded++;
        else groups.set(key, { ...r, donorsNeeded: 1 });
    }
    return [...groups.values()];
}

/** An open request, as donors see it. */
function requestCard(request, canAccept) {
    return html`
        <article class="ticket">
            ${urgencyLabel(request)}
            <div class="ticket-body">
                ${kindTag(request.requesterType)}
                <h3>${request.hospital || 'Unknown hospital'}</h3>
                <p class="due">${dueText(request.requiredBy)}</p>
                <p class="muted">${request.city || '-'}${request.distanceKm == null ? '' : `, ${request.distanceKm.toFixed(1)} km away`}</p>
                ${patientLine(request)}
                ${request.requesterType === 'INDIVIDUAL'
                    ? html`<p>Posted by ${request.requesterName} ${trustBadge(request.requesterTrust)}</p>` : ''}
                ${request.donorsNeeded > 1 ? html`<p><strong>${request.donorsNeeded} donors needed</strong></p>` : ''}
                ${canAccept ? html`<button class="btn small" data-accept="${request.id}">Accept request</button>` : ''}
            </div>
        </article>`;
}

/** A donation the signed-in donor has accepted. */
function acceptedCard(r) {
    return html`
        <article class="ticket">
            ${urgencyLabel(r)}
            <div class="ticket-body">
                ${kindTag(r.requesterType)}
                <h3>${r.hospital}, ${r.city}</h3>
                <p class="due">${dueText(r.requiredBy)}</p>
                ${patientLine(r)}
                ${r.requesterType === 'INDIVIDUAL'
                    ? html`<p>Posted by ${r.requesterName} ${trustBadge(r.requesterTrust)}</p>` : ''}
                <p>Phone ${callLink(r.contactNumber)} to arrange a time.</p>
                <p class="muted">Donate by the end of ${formatDate(r.requiredBy)}. If it is not confirmed by then, this match expires.</p>
                ${healthSummary(r.requesterHealth, `${r.requesterName}'s`)}
                <button class="btn small quiet" data-withdraw="${r.id}">Withdraw</button>
            </div>
        </article>`;
}

/** An open request, as the person or organization that posted it sees it. */
function ownRequestCard(r) {
    const matched = r.status === 'MATCHED';
    return html`
        <article class="ticket">
            ${urgencyLabel(r)}
            <div class="ticket-body">
                <h3>${r.hospital}</h3>
                <p class="due">${dueText(r.requiredBy)}</p>
                ${patientLine(r)}
                <ol class="steps" aria-label="Progress">
                    <li class="done">Posted</li>
                    <li class="${matched ? 'done' : ''}">Donor found</li>
                    <li>Donated</li>
                </ol>
                ${matched
                    ? html`<p><strong>${r.donorName}</strong> accepted. Phone ${callLink(r.donorPhone)}</p>
                           <p>${trustBadge(r.donorTrust)}</p>
                           ${healthSummary(r.donorHealth, `${r.donorName}'s`)}
                           <p class="muted">Mark it as donated by the end of ${formatDate(r.requiredBy)}, or the match expires.</p>`
                    : html`<p class="muted">Waiting for a compatible donor to accept.</p>`}
                <div class="actions">
                    ${matched ? html`<button class="btn small" data-complete="${r.id}">Mark as donated</button>` : ''}
                    <button class="btn small quiet" data-cancel="${r.id}">Cancel request</button>
                </div>
            </div>
        </article>`;
}

/** Draws the open requests of a recipient (or of an organization) and wires up their buttons. */
function setupOpenRequests(box, onLoad = () => {}, { list = '/requests/mine', base = '/requests', empty } = {}) {
    async function refresh() {
        try {
            const all = await api(list);
            const open = all.filter(r => r.status === 'PENDING' || r.status === 'MATCHED');
            box.innerHTML = open.length
                ? open.map(r => ownRequestCard(r).text).join('')
                : empty || '<div class="empty">You have no open requests.<br><a class="btn" href="requests.html">Request blood</a></div>';
            onLoad(all);
        } catch (error) {
            box.innerHTML = html`<p class="empty">${error.message}</p>`.text;
        }
    }
    box.addEventListener('click', e => {
        const { complete, cancel } = e.target.dataset;
        if (complete) runAction(e.target, `${base}/${complete}/complete`, 'PUT', refresh, 'Has the donation taken place?', 'Marked as donated');
        if (cancel) runAction(e.target, `${base}/${cancel}/cancel`, 'PUT', refresh, 'Cancel this request?', 'Request cancelled');
    });
    document.addEventListener('onedrop:alert', refresh);
    refresh();
    return refresh;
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
