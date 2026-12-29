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
const badge = status => html`<span class="badge ${status.toLowerCase()}">${titleCase(status)}</span>`;

// ----- page shell -----

const NAV = {
    DONOR: [
        ['donor_dash.html', 'Dashboard'],
        ['request_page.html', 'Find requests'],
        ['track_donations.html', 'Track donations'],
        ['donation_calendar.html', 'Donation calendar'],
        ['matches.html', 'Matches'],
        ['recipients.html', 'Recipients'],
        ['profile_page.html', 'Profile']
    ],
    RECIPIENT: [
        ['recipient_dash.html', 'Dashboard'],
        ['requests.html', 'Create request'],
        ['request_track.html', 'Request update'],
        ['request_hist.html', 'Request history'],
        ['matches.html', 'Matches'],
        ['donors.html', 'Donors'],
        ['profile_page.html', 'Profile']
    ]
};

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
        <h2>OneDrop</h2>
        ${NAV[role].map(([href, label]) => html`<a href="${href}" class="${href === current ? 'active' : ''}">${label}</a>`)}
        <a href="#" id="logout">Logout</a>`.text;
    sidebar.querySelector('#logout').addEventListener('click', e => {
        e.preventDefault();
        Session.logout();
    });
    document.querySelector('.layout').prepend(sidebar);
    return role;
}

/** Loads rows into a table body, with loading, empty and error states. */
async function fillTable(tbody, columns, load, emptyText, row) {
    const note = text => html`<tr><td class="empty" colspan="${columns}">${text}</td></tr>`.text;
    tbody.innerHTML = note('Loading...');
    try {
        const items = await load();
        tbody.innerHTML = items.length ? items.map(item => row(item).text).join('') : note(emptyText);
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

/** A card for an open request, as donors see it. */
function requestCard(request, canAccept) {
    return html`
        <div class="card">
            <h3>${request.hospital || 'Unknown hospital'}</h3>
            <p><strong>Patient:</strong> ${request.patientName}</p>
            <p><strong>Blood type:</strong> ${request.bloodType}</p>
            <p><strong>City:</strong> ${request.city || '-'}</p>
            <p><strong>Needed by:</strong> ${formatDate(request.requiredBy)}</p>
            <p><strong>Urgency:</strong> ${titleCase(request.urgency)}</p>
            ${request.distanceKm == null ? '' : html`<p><strong>Distance:</strong> ${request.distanceKm.toFixed(1)} km</p>`}
            ${canAccept ? html`<button class="btn" data-accept="${request.id}">Accept request</button>` : ''}
        </div>`;
}

/** Runs an action from a button, then refreshes. Errors are shown to the user. */
async function runAction(button, path, method, refresh, confirmText) {
    if (confirmText && !confirm(confirmText)) return;
    button.disabled = true;
    try {
        await api(path, { method });
    } catch (error) {
        alert(error.message);
    }
    await refresh();
}
