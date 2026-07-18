const dpPreview = document.getElementById("dpPreview");
const dpInput = document.getElementById("dpInput");
const changeDpBtn = document.getElementById("changeDpBtn");
const settingsForm = document.getElementById("settingsForm");
const saveStatus = document.getElementById("saveStatus");

let selectedDpFile = null;

changeDpBtn.onclick = function () {
    dpInput.click();
};

dpInput.addEventListener("change", function () {

    const file = dpInput.files[0];

    if (!file) return;

    selectedDpFile = file;

    const reader = new FileReader();

    reader.onload = function (e) {
        dpPreview.src = e.target.result;
    };

    reader.readAsDataURL(file);

});

settingsForm.addEventListener("submit", async function (e) {

    e.preventDefault();

    const formData = new FormData();

    formData.append("firstName", document.getElementById("firstName").value);
    formData.append("lastName", document.getElementById("lastName").value);
    formData.append("about", document.getElementById("about").value);
    formData.append("phone", document.getElementById("phone").value);

    if (selectedDpFile) {
        formData.append("profileImage", selectedDpFile);
    }

    saveStatus.innerText = "Saving...";
    saveStatus.className = "save-status";

    try {

        const response = await fetch("/api/me/update", {
            method: "POST",
            body: formData
        });

        if (!response.ok) {
            const text = await response.text();
            saveStatus.innerText = text || "Failed to save changes.";
            saveStatus.className = "save-status error";
            return;
        }

        saveStatus.innerText = "Saved successfully!";
        saveStatus.className = "save-status success";

    } catch (err) {

        saveStatus.innerText = "Failed to save: " + err.message;
        saveStatus.className = "save-status error";

    }

});

// ============================================================================
// SETTINGS TABS + APPEARANCE / NOTIFICATIONS / PRIVACY / BLOCKED USERS
// Appended below the existing profile-save logic above, which is untouched.
// ============================================================================

function escapeHtmlLocal(text) {
    const div = document.createElement("div");
    div.innerText = text == null ? "" : text;
    return div.innerHTML;
}

async function settingsApi(url, options) {

    const res = await fetch(url, Object.assign({
        headers: { "Content-Type": "application/json" }
    }, options || {}));

    if (!res.ok) {
        let message = "Request failed";
        try {
            const data = await res.json();
            message = data.message || message;
        } catch (ignored) { /* no json body */ }
        throw new Error(message);
    }

    const text = await res.text();
    return text ? JSON.parse(text) : null;

}

// ---------------- TAB SWITCHING ----------------

document.querySelectorAll(".settings-tab-btn").forEach(tabBtn => {
    tabBtn.addEventListener("click", function () {

        document.querySelectorAll(".settings-tab-btn").forEach(b => b.classList.remove("active"));
        document.querySelectorAll(".settings-panel").forEach(p => p.classList.remove("active"));

        tabBtn.classList.add("active");
        document.getElementById("panel-" + tabBtn.dataset.panel).classList.add("active");

        if (tabBtn.dataset.panel === "blocked") {
            loadBlockedUsers();
        }

    });
});

// ---------------- LOAD CURRENT SETTINGS ----------------

let currentSettings = null;

function selectOption(containerId, value) {

    document.querySelectorAll(`#${containerId} .option-card`).forEach(card => {
        card.classList.toggle("selected", card.dataset.value === value);
    });

}

async function loadSettings() {

    try {

        currentSettings = await settingsApi("/api/settings");

        selectOption("themeOptions", currentSettings.theme);

        if (currentSettings.wallpaper && currentSettings.wallpaper.startsWith("/uploads/")) {
            applyCustomWallpaperPreview(currentSettings.wallpaper);
            selectOption("wallpaperOptions", "custom");
        } else {
            selectOption("wallpaperOptions", currentSettings.wallpaper);
        }

        selectOption("fontSizeOptions", currentSettings.fontSize);
        document.getElementById("languageSelect").value = currentSettings.language || "en";

        document.getElementById("notificationSoundToggle").checked = currentSettings.notificationSound;
        document.getElementById("desktopNotificationsToggle").checked = currentSettings.desktopNotifications;
        document.getElementById("messagePreviewToggle").checked = currentSettings.messagePreviewInNotification;

        document.getElementById("lastSeenSelect").value = currentSettings.lastSeenVisibility;
        document.getElementById("profilePhotoSelect").value = currentSettings.profilePhotoVisibility;
        document.getElementById("aboutSelect").value = currentSettings.aboutVisibility;
        document.getElementById("readReceiptsToggle").checked = currentSettings.readReceiptsEnabled;

    } catch (e) {
        // leave defaults in the markup if settings can't be loaded
    }

}

loadSettings();

async function saveSettingsPatch(patch, statusElId) {

    const statusEl = statusElId ? document.getElementById(statusElId) : null;

    if (statusEl) { statusEl.innerText = "Saving..."; statusEl.className = "save-status"; }

    try {

        currentSettings = await settingsApi("/api/settings", {
            method: "PUT",
            body: JSON.stringify(patch)
        });

        if (statusEl) { statusEl.innerText = "Saved."; statusEl.className = "save-status success"; }

        // theme/wallpaper/font-size changes apply live everywhere, including
        // the dashboard, since it re-reads /api/settings on next load; also
        // reflect the choice on this page's body immediately if relevant
        if (patch.theme) {
            localStorage.setItem("chatconnect-dark", patch.theme === "dark");
        }

    } catch (e) {
        if (statusEl) { statusEl.innerText = e.message || "Could not save."; statusEl.className = "save-status error"; }
    }

}

// ---------------- APPEARANCE ----------------

document.querySelectorAll("#themeOptions .option-card").forEach(card => {
    card.onclick = function () {
        selectOption("themeOptions", card.dataset.value);
        saveSettingsPatch({ theme: card.dataset.value }, "appearanceStatus");
    };
});

const wallpaperCustomCard = document.getElementById("wallpaperCustomCard");
const wallpaperFileInput = document.getElementById("wallpaperFileInput");

document.querySelectorAll("#wallpaperOptions .option-card").forEach(card => {
    if (card === wallpaperCustomCard) return;
    card.onclick = function () {
        selectOption("wallpaperOptions", card.dataset.value);
        saveSettingsPatch({ wallpaper: card.dataset.value }, "appearanceStatus");
    };
});

wallpaperCustomCard.onclick = function () {
    wallpaperFileInput.click();
};

wallpaperFileInput.addEventListener("change", async function () {

    const file = wallpaperFileInput.files[0];

    if (!file) return;

    const statusEl = document.getElementById("appearanceStatus");
    if (statusEl) { statusEl.innerText = "Uploading..."; statusEl.className = "save-status"; }

    try {

        const formData = new FormData();
        formData.append("file", file);

        const response = await fetch("/api/settings/wallpaper", {
            method: "POST",
            body: formData
        });

        if (!response.ok) {
            const err = await response.json().catch(() => ({}));
            throw new Error(err || "Upload failed");
        }

        const result = await response.json();

        currentSettings.wallpaper = result.wallpaper;
        applyCustomWallpaperPreview(result.wallpaper);
        selectOption("wallpaperOptions", "custom");

        if (statusEl) { statusEl.innerText = "Saved."; statusEl.className = "save-status success"; }

    } catch (e) {
        if (statusEl) { statusEl.innerText = e.message || "Could not upload wallpaper."; statusEl.className = "save-status error"; }
    } finally {
        wallpaperFileInput.value = "";
    }

});

function applyCustomWallpaperPreview(url) {
    wallpaperCustomCard.style.backgroundImage = `url('${url}')`;
    wallpaperCustomCard.querySelector("span").innerText = "Custom photo";
}

document.querySelectorAll("#fontSizeOptions .option-card").forEach(card => {
    card.onclick = function () {
        selectOption("fontSizeOptions", card.dataset.value);
        saveSettingsPatch({ fontSize: card.dataset.value }, "appearanceStatus");
    };
});

document.getElementById("languageSelect").addEventListener("change", function () {
    saveSettingsPatch({ language: this.value }, "appearanceStatus");
});

// ---------------- NOTIFICATIONS ----------------

document.getElementById("notificationSoundToggle").addEventListener("change", function () {
    saveSettingsPatch({ notificationSound: this.checked }, "notificationsStatus");
});

document.getElementById("desktopNotificationsToggle").addEventListener("change", async function () {

    if (this.checked && typeof Notification !== "undefined" && Notification.permission === "default") {
        await Notification.requestPermission();
    }

    saveSettingsPatch({ desktopNotifications: this.checked }, "notificationsStatus");

});

document.getElementById("messagePreviewToggle").addEventListener("change", function () {
    saveSettingsPatch({ messagePreviewInNotification: this.checked }, "notificationsStatus");
});

// ---------------- PRIVACY ----------------

document.getElementById("lastSeenSelect").addEventListener("change", function () {
    saveSettingsPatch({ lastSeenVisibility: this.value }, "privacyStatus");
});

document.getElementById("profilePhotoSelect").addEventListener("change", function () {
    saveSettingsPatch({ profilePhotoVisibility: this.value }, "privacyStatus");
});

document.getElementById("aboutSelect").addEventListener("change", function () {
    saveSettingsPatch({ aboutVisibility: this.value }, "privacyStatus");
});

document.getElementById("readReceiptsToggle").addEventListener("change", function () {
    saveSettingsPatch({ readReceiptsEnabled: this.checked }, "privacyStatus");
});

// ---------------- BLOCKED USERS ----------------

async function loadBlockedUsers() {

    const listEl = document.getElementById("blockedUsersList");

    listEl.innerHTML = `<div class="blocked-empty">Loading...</div>`;

    let blocked;

    try {
        blocked = await settingsApi("/api/settings/blocked");
    } catch (e) {
        listEl.innerHTML = `<div class="blocked-empty">Couldn't load blocked contacts.</div>`;
        return;
    }

    if (!blocked.length) {
        listEl.innerHTML = `<div class="blocked-empty">You haven't blocked anyone.</div>`;
        return;
    }

    listEl.innerHTML = "";

    blocked.forEach(bu => {

        const row = document.createElement("div");
        row.className = "blocked-user-row";

        row.innerHTML = `
            <img src="${bu.profileImage}">
            <div>
                <div class="bu-name">${escapeHtmlLocal(bu.firstName + " " + bu.lastName)}</div>
                <div class="bu-sub">Blocked on ${bu.blockedAt}</div>
            </div>
        `;

        const unblockBtn = document.createElement("button");
        unblockBtn.className = "bu-unblock";
        unblockBtn.innerText = "Unblock";

        unblockBtn.onclick = async function () {

            try {
                await settingsApi(`/api/users/${bu.userId}/block`, { method: "DELETE" });
                loadBlockedUsers();
            } catch (e) {
                alert(e.message || "Could not unblock this contact.");
            }

        };

        row.appendChild(unblockBtn);

        listEl.appendChild(row);

    });

}
