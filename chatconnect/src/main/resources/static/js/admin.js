const AdminDashboard = (function () {

    let messagesChart = null;
    let rolesChart = null;
    let searchDebounce = null;
    let pendingConfirmAction = null;

    // ===================== INIT =====================

    function init() {

        initDarkMode();
        initMobileSidebar();
        initNav();
        initConfirmModal();
        initUserSearch();
        initProfilePhoto();

        refreshAll();

        // keep "online now" and counts reasonably fresh without hammering the server
        setInterval(loadStats, 20000);

    }

    function refreshAll() {

        const btn = document.querySelector('.admin-refresh-btn');
        if (btn) btn.classList.add('spinning');

        Promise.all([
            loadStats(),
            loadUsers(),
            loadGroups(),
            loadReports(),
            loadActivity()
        ]).finally(() => {
            if (btn) btn.classList.remove('spinning');
        });

    }

    // ===================== DARK MODE =====================

    function initDarkMode() {

        if (localStorage.getItem('chatconnect-dark') === 'true') {
            document.body.classList.add('dark');
        }

        const toggle = () => {
            document.body.classList.toggle('dark');
            localStorage.setItem('chatconnect-dark', document.body.classList.contains('dark'));
        };

        document.getElementById('adminDarkToggle').onclick = toggle;

        const mobileToggle = document.getElementById('adminDarkToggleMobile');
        if (mobileToggle) mobileToggle.onclick = toggle;

    }

    function initProfilePhoto() {

        const wrap = document.getElementById('adminDpWrap');
        const input = document.getElementById('adminDpInput');
        const img = document.getElementById('adminProfileImg');

        if (!wrap || !input || !img) return;

        wrap.onclick = function () {
            input.click();
        };

        input.addEventListener('change', async function () {

            const file = input.files[0];

            if (!file) return;

            const preview = new FileReader();
            preview.onload = e => { img.src = e.target.result; };
            preview.readAsDataURL(file);

            const formData = new FormData();

            // /api/me/update belongs to whoever is logged in - it works the
            // same for an admin account as it does for a regular user, so
            // reuse it here rather than adding a second endpoint.
            formData.append('firstName', document.querySelector('.admin-profile strong').innerText.split(' ')[0] || '');
            formData.append('lastName', document.querySelector('.admin-profile strong').innerText.split(' ').slice(1).join(' ') || '');
            formData.append('profileImage', file);

            try {

                const res = await fetch('/api/me/update', { method: 'POST', body: formData });

                if (!res.ok) throw new Error('Upload failed');

                const updated = await res.json();
                img.src = updated.profileImage;

                showToast('Profile photo updated.', 'success');

            } catch (e) {
                showToast('Could not update your photo.', 'error');
            } finally {
                input.value = '';
            }

        });

    }

    // ===================== MOBILE SIDEBAR =====================

    function initMobileSidebar() {

        const sidebar = document.getElementById('adminSidebar');
        const backdrop = document.getElementById('adminSidebarBackdrop');
        const hamburger = document.getElementById('adminHamburgerBtn');

        function open() {
            sidebar.classList.add('open');
            backdrop.classList.add('show');
        }

        function close() {
            sidebar.classList.remove('open');
            backdrop.classList.remove('show');
        }

        if (hamburger) hamburger.onclick = open;
        if (backdrop) backdrop.onclick = close;

        document.querySelectorAll('.admin-nav-btn').forEach(btn => {
            btn.addEventListener('click', close);
        });

    }

    // ===================== NAVIGATION =====================

    function initNav() {

        document.querySelectorAll('.admin-nav-btn').forEach(btn => {

            btn.addEventListener('click', () => {

                document.querySelectorAll('.admin-nav-btn').forEach(b => b.classList.remove('active'));
                btn.classList.add('active');

                document.querySelectorAll('.admin-section').forEach(s => s.classList.remove('active'));
                document.getElementById('section-' + btn.dataset.section).classList.add('active');

            });

        });

    }

    // ===================== STATS =====================

    function loadStats() {

        return fetch('/admin/api/stats')
            .then(r => r.json())
            .then(renderStats)
            .catch(() => showToast('Could not load stats.', 'error'));

    }

    function renderStats(stats) {

        const cards = [
            { icon: 'fa-users', color: 'linear-gradient(135deg,#6C5CE7,#8B7FF0)', label: 'Total Users', value: stats.totalUsers, sub: '+' + stats.newUsersToday + ' today' },
            { icon: 'fa-circle-dot', color: 'linear-gradient(135deg,#2ECC71,#17D9C4)', label: 'Online Now', value: stats.onlineUsers, sub: 'live' },
            { icon: 'fa-people-group', color: 'linear-gradient(135deg,#FFC145,#FF9F45)', label: 'Total Groups', value: stats.totalGroups, sub: '+' + stats.newGroupsToday + ' today' },
            { icon: 'fa-message', color: 'linear-gradient(135deg,#FF6584,#FF8AA1)', label: 'Messages Today', value: stats.messagesToday, sub: (stats.totalDirectMessages + stats.totalGroupMessages) + ' all-time' },
            { icon: 'fa-user-slash', color: 'linear-gradient(135deg,#5B5F73,#9598B2)', label: 'Disabled Users', value: stats.disabledUsers, sub: 'blocked from login' },
            { icon: 'fa-flag', color: 'linear-gradient(135deg,#FF6584,#FFC145)', label: 'Open Reports', value: stats.openReports, sub: 'need review' },
            { icon: 'fa-ban', color: 'linear-gradient(135deg,#5B5F73,#171923)', label: 'Blocks', value: stats.blockedRelationships, sub: 'user-to-user' },
            { icon: 'fa-user-shield', color: 'linear-gradient(135deg,#6C5CE7,#17D9C4)', label: 'Admins', value: stats.adminCount, sub: 'with full access' }
        ];

        document.getElementById('statsGrid').innerHTML = cards.map(c => `
            <div class="stat-card">
                <div class="stat-card-top">
                    <div class="stat-icon" style="background:${c.color}"><i class="fa-solid ${c.icon}"></i></div>
                </div>
                <div class="stat-value">${c.value}</div>
                <div class="stat-label">${c.label}</div>
                <div class="stat-sub">${c.sub}</div>
            </div>
        `).join('');

        document.getElementById('reportsNavBadge').style.display = stats.openReports > 0 ? 'inline-flex' : 'none';
        document.getElementById('reportsNavBadge').textContent = stats.openReports;

        renderMessagesChart(stats);
        renderRolesChart(stats);

    }

    function renderMessagesChart(stats) {

        const ctx = document.getElementById('messagesChart');
        if (!ctx || typeof Chart === 'undefined') return;

        const data = {
            labels: ['Direct Messages', 'Group Messages'],
            datasets: [{
                label: 'All-time',
                data: [stats.totalDirectMessages, stats.totalGroupMessages],
                backgroundColor: ['#6C5CE7', '#17D9C4'],
                borderRadius: 10,
                maxBarThickness: 60
            }]
        };

        if (messagesChart) {
            messagesChart.data = data;
            messagesChart.update();
            return;
        }

        messagesChart = new Chart(ctx, {
            type: 'bar',
            data,
            options: {
                plugins: { legend: { display: false } },
                scales: { y: { beginAtZero: true, ticks: { precision: 0 } } }
            }
        });

    }

    function renderRolesChart(stats) {

        const ctx = document.getElementById('rolesChart');
        if (!ctx || typeof Chart === 'undefined') return;

        const regularUsers = Math.max(stats.totalUsers - stats.adminCount, 0);

        const data = {
            labels: ['Admins', 'Members'],
            datasets: [{
                data: [stats.adminCount, regularUsers],
                backgroundColor: ['#6C5CE7', '#FFC145'],
                borderWidth: 0
            }]
        };

        if (rolesChart) {
            rolesChart.data = data;
            rolesChart.update();
            return;
        }

        rolesChart = new Chart(ctx, {
            type: 'doughnut',
            data,
            options: { plugins: { legend: { position: 'bottom' } }, cutout: '65%' }
        });

    }

    // ===================== ACTIVITY =====================

    function loadActivity() {

        return fetch('/admin/api/activity?limit=12')
            .then(r => r.json())
            .then(renderActivity)
            .catch(() => showToast('Could not load activity.', 'error'));

    }

    function renderActivity(items) {

        const feed = document.getElementById('activityFeed');

        if (!items.length) {
            feed.innerHTML = '<div class="admin-empty"><i class="fa-regular fa-clock"></i><br>No activity yet.</div>';
            return;
        }

        feed.innerHTML = items.map(a => `
            <div class="activity-item">
                <div class="activity-icon"><i class="fa-solid ${a.icon}"></i></div>
                <div>
                    <div class="activity-text">${escapeHtml(a.description)}</div>
                    <div class="activity-time">${escapeHtml(a.timeAgo)}</div>
                </div>
            </div>
        `).join('');

    }

    // ===================== USERS =====================

    function initUserSearch() {

        const input = document.getElementById('userSearchInput');

        input.addEventListener('input', () => {
            clearTimeout(searchDebounce);
            searchDebounce = setTimeout(() => loadUsers(input.value), 300);
        });

    }

    function loadUsers(search) {

        const query = search ? '?search=' + encodeURIComponent(search) : '';

        return fetch('/admin/api/users' + query)
            .then(r => r.json())
            .then(renderUsers)
            .catch(() => showToast('Could not load users.', 'error'));

    }

    function renderUsers(users) {

        const body = document.getElementById('usersTableBody');

        if (!users.length) {
            body.innerHTML = '<tr><td colspan="6"><div class="admin-empty">No users match your search.</div></td></tr>';
            return;
        }

        body.innerHTML = users.map(u => `
            <tr>
                <td>
                    <div class="table-user">
                        <img class="table-avatar" src="${u.profileImage}" alt="">
                        <div>
                            <div class="table-user-name">${escapeHtml(u.fullName)}</div>
                            <div class="table-user-email">${escapeHtml(u.email)}</div>
                        </div>
                    </div>
                </td>
                <td><span class="badge-pill ${u.role === 'ADMIN' ? 'badge-admin' : 'badge-user'}">${u.role}</span></td>
                <td>
                    <span class="badge-pill ${u.online ? 'badge-online' : 'badge-offline'}">${u.online ? 'Online' : 'Offline'}</span>
                    <span class="badge-pill ${u.enabled ? 'badge-enabled' : 'badge-disabled'}">${u.enabled ? 'Active' : 'Disabled'}</span>
                </td>
                <td>${escapeHtml(u.lastSeen)}</td>
                <td>${escapeHtml(u.joinedOn)}</td>
                <td>
                    <div class="table-actions">
                        ${u.enabled
                            ? `<button class="icon-btn danger" title="Disable" onclick="AdminDashboard.confirmUserAction(${u.id},'DISABLE','Disable ${escapeAttr(u.fullName)}?','They will not be able to log in until re-enabled.')"><i class="fa-solid fa-user-slash"></i></button>`
                            : `<button class="icon-btn success" title="Enable" onclick="AdminDashboard.userAction(${u.id},'ENABLE')"><i class="fa-solid fa-user-check"></i></button>`
                        }
                        ${u.role === 'ADMIN'
                            ? `<button class="icon-btn primary" title="Demote to member" onclick="AdminDashboard.confirmUserAction(${u.id},'DEMOTE','Remove admin access from ${escapeAttr(u.fullName)}?','They will become a regular member.')"><i class="fa-solid fa-user-minus"></i></button>`
                            : `<button class="icon-btn primary" title="Promote to admin" onclick="AdminDashboard.confirmUserAction(${u.id},'PROMOTE','Make ${escapeAttr(u.fullName)} an admin?','They will get full access to this dashboard.')"><i class="fa-solid fa-user-shield"></i></button>`
                        }
                        <button class="icon-btn danger" title="Delete user" onclick="AdminDashboard.confirmDeleteUser(${u.id}, '${escapeAttr(u.fullName)}')"><i class="fa-solid fa-trash"></i></button>
                    </div>
                </td>
            </tr>
        `).join('');

    }

    function confirmDeleteUser(userId, name) {

        openConfirm(
            'Delete "' + name + '"?',
            'This permanently deletes their account, messages, and group memberships. This cannot be undone.',
            () => deleteUser(userId)
        );

    }

    function deleteUser(userId) {

        fetch('/admin/api/users/' + userId, { method: 'DELETE' })
            .then(r => r.json().then(body => ({ ok: r.ok, body })))
            .then(({ ok, body }) => {

                if (!ok) {
                    showToast(body.message || 'Could not delete user.', 'error');
                    return;
                }

                showToast('User deleted.', 'success');
                loadUsers(document.getElementById('userSearchInput').value);
                loadStats();

            })
            .catch(() => showToast('Network error.', 'error'));

    }

    function userAction(userId, action) {

        fetch('/admin/api/users/' + userId + '/action', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json' },
            body: JSON.stringify({ action })
        })
            .then(r => r.json().then(body => ({ ok: r.ok, body })))
            .then(({ ok, body }) => {

                if (!ok) {
                    showToast(body.message || 'Action failed.', 'error');
                    return;
                }

                showToast('Done.', 'success');
                loadUsers(document.getElementById('userSearchInput').value);
                loadStats();

            })
            .catch(() => showToast('Network error.', 'error'));

    }

    function confirmUserAction(userId, action, title, message) {

        openConfirm(title, message, () => userAction(userId, action));

    }

    // ===================== GROUPS =====================

    function loadGroups() {

        return fetch('/admin/api/groups')
            .then(r => r.json())
            .then(renderGroups)
            .catch(() => showToast('Could not load groups.', 'error'));

    }

    function renderGroups(groups) {

        const body = document.getElementById('groupsTableBody');

        if (!groups.length) {
            body.innerHTML = '<tr><td colspan="5"><div class="admin-empty">No groups yet.</div></td></tr>';
            return;
        }

        body.innerHTML = groups.map(g => `
            <tr>
                <td>
                    <div class="table-user">
                        <img class="table-avatar" src="${g.groupImage}" alt="">
                        <div class="table-user-name">${escapeHtml(g.name)}</div>
                    </div>
                </td>
                <td>${escapeHtml(g.createdBy)}</td>
                <td>${g.memberCount}</td>
                <td>${escapeHtml(g.createdOn)}</td>
                <td>
                    <div class="table-actions">
                        <button class="icon-btn danger" title="Delete group" onclick="AdminDashboard.confirmDeleteGroup(${g.id}, '${escapeAttr(g.name)}')"><i class="fa-solid fa-trash"></i></button>
                    </div>
                </td>
            </tr>
        `).join('');

    }

    function confirmDeleteGroup(groupId, name) {

        openConfirm(
            'Delete "' + name + '"?',
            'This permanently deletes the group, its messages, and memberships.',
            () => deleteGroup(groupId)
        );

    }

    function deleteGroup(groupId) {

        fetch('/admin/api/groups/' + groupId, { method: 'DELETE' })
            .then(r => r.json().then(body => ({ ok: r.ok, body })))
            .then(({ ok, body }) => {

                if (!ok) {
                    showToast(body.message || 'Could not delete group.', 'error');
                    return;
                }

                showToast('Group deleted.', 'success');
                loadGroups();
                loadStats();

            })
            .catch(() => showToast('Network error.', 'error'));

    }

    // ===================== REPORTS =====================

    function loadReports() {

        return fetch('/admin/api/reports')
            .then(r => r.json())
            .then(renderReports)
            .catch(() => showToast('Could not load reports.', 'error'));

    }

    function renderReports(reports) {

        const body = document.getElementById('reportsTableBody');

        if (!reports.length) {
            body.innerHTML = '<tr><td colspan="5"><div class="admin-empty">No reports. Nice and clean.</div></td></tr>';
            return;
        }

        body.innerHTML = reports.map(r => `
            <tr>
                <td>${escapeHtml(r.reportedName)}</td>
                <td>${escapeHtml(r.reporterName)}</td>
                <td>${escapeHtml(r.reason || '-')}</td>
                <td>${escapeHtml(r.reportedOn)}</td>
                <td>
                    <div class="table-actions">
                        ${r.reportedUserId ? (r.reportedUserEnabled
                            ? `<button class="icon-btn danger" title="Disable reported user" onclick="AdminDashboard.confirmUserAction(${r.reportedUserId},'DISABLE','Disable ${escapeAttr(r.reportedName)}?','They will not be able to log in until re-enabled.')"><i class="fa-solid fa-user-slash"></i></button>`
                            : `<button class="icon-btn success" title="Re-enable user" onclick="AdminDashboard.userAction(${r.reportedUserId},'ENABLE')"><i class="fa-solid fa-user-check"></i></button>`
                        ) : ''}
                        <button class="icon-btn primary" title="Dismiss report" onclick="AdminDashboard.dismissReport(${r.id})"><i class="fa-solid fa-check"></i></button>
                    </div>
                </td>
            </tr>
        `).join('');

    }

    function dismissReport(reportId) {

        fetch('/admin/api/reports/' + reportId, { method: 'DELETE' })
            .then(() => {
                showToast('Report dismissed.', 'success');
                loadReports();
                loadStats();
            })
            .catch(() => showToast('Network error.', 'error'));

    }

    // ===================== CONFIRM MODAL =====================

    function initConfirmModal() {

        document.getElementById('adminConfirmCancel').onclick = closeConfirm;

        document.getElementById('adminConfirmOk').onclick = () => {
            const action = pendingConfirmAction;
            closeConfirm();
            if (action) action();
        };

    }

    function openConfirm(title, message, onConfirm) {

        document.getElementById('adminConfirmTitle').textContent = title;
        document.getElementById('adminConfirmMessage').textContent = message;
        pendingConfirmAction = onConfirm;
        document.getElementById('adminConfirmBackdrop').classList.add('show');

    }

    function closeConfirm() {

        document.getElementById('adminConfirmBackdrop').classList.remove('show');
        pendingConfirmAction = null;

    }

    // ===================== HELPERS =====================

    let toastTimer = null;

    function showToast(message, type) {

        const toast = document.getElementById('adminToast');
        toast.textContent = message;
        toast.className = 'admin-toast show' + (type ? ' ' + type : '');

        clearTimeout(toastTimer);
        toastTimer = setTimeout(() => toast.classList.remove('show'), 3000);

    }

    function escapeHtml(str) {
        if (str === null || str === undefined) return '';
        return String(str)
            .replace(/&/g, '&amp;')
            .replace(/</g, '&lt;')
            .replace(/>/g, '&gt;')
            .replace(/"/g, '&quot;');
    }

    function escapeAttr(str) {
        return escapeHtml(str).replace(/'/g, '&#39;');
    }

    document.addEventListener('DOMContentLoaded', init);

    return {
        refreshAll,
        userAction,
        confirmUserAction,
        confirmDeleteUser,
        confirmDeleteGroup,
        dismissReport
    };

})();
