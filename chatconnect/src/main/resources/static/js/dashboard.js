const socket = new SockJS("/chat");

const stomp = Stomp.over(socket);

let currentUser = null;

let selectedFriend = null;

let replyingTo = null; // { messageId, sender, text }

let mediaRecorder = null;

let recordedChunks = [];

let recordSeconds = 0;

let recordTimerInterval = null;

const messages = document.getElementById("messages");

const input = document.getElementById("messageInput");

const sendBtn = document.getElementById("sendBtn");

const attachBtn = document.getElementById("attachBtn");

const fileInput = document.getElementById("fileInput");

const uploadToast = document.getElementById("uploadToast");

const recordingToast = document.getElementById("recordingToast");

const recordTimerEl = document.getElementById("recordTimer");

const micBtn = document.getElementById("micBtn");

const emojiBtn = document.getElementById("emojiBtn");

const emojiPicker = document.getElementById("emojiPicker");

const replyBar = document.getElementById("replyBar");

const replyBarSender = document.getElementById("replyBarSender");

const replyBarText = document.getElementById("replyBarText");

const cancelReply = document.getElementById("cancelReply");

const darkToggle = document.getElementById("darkToggle");

let typingTimeout;

const unreadCounts = {};

const lastPreviews = {};

const EMOJIS = ["😀","😂","😍","😊","😉","😎","🤔","😢","😡","👍","👎","🙏","👏","🔥","🎉","❤️","💯","😴","🤝","😘"];

// ---------------- HELPERS ----------------

function escapeHtml(text) {
    const div = document.createElement("div");
    div.innerText = text;
    return div.innerHTML;
}

function linkify(text) {

    const escaped = escapeHtml(text || "");

    const urlRegex = /((https?:\/\/|www\.)[^\s<]+)/gi;

    return escaped.replace(urlRegex, function (url) {

        const href = /^https?:\/\//i.test(url) ? url : "https://" + url;

        return `<a href="${href}" target="_blank" rel="noopener noreferrer" class="chat-link">${url}</a>`;

    });

}

function currentTime() {
    return new Date().toLocaleTimeString([], {
        hour: "2-digit",
        minute: "2-digit"
    });
}

function isImage(fileType) {
    return typeof fileType === "string" && fileType.startsWith("image/");
}

function isAudio(fileType) {
    return typeof fileType === "string" && fileType.startsWith("audio/");
}

function previewTextFor(msg) {
    if (msg.deleted) return "This message was deleted";
    if (msg.snap) return "📸 Snap";
    if (msg.fileUrl) {
        return isImage(msg.fileType) ? "📷 Photo" : isAudio(msg.fileType) ? "🎤 Voice message" : "📎 " + (msg.fileName || "File");
    }
    return msg.content;
}

function updatePreview(friendId, text) {
    lastPreviews[friendId] = text;
    const el = document.getElementById("preview-" + friendId);
    if (el) {
        el.innerText = text;
    }
}

function incrementUnread(friendId) {
    unreadCounts[friendId] = (unreadCounts[friendId] || 0) + 1;
    const badge = document.getElementById("badge-" + friendId);
    if (badge) {
        badge.innerText = unreadCounts[friendId];
        badge.style.display = "flex";
    }
}

function clearUnread(friendId) {
    unreadCounts[friendId] = 0;
    const badge = document.getElementById("badge-" + friendId);
    if (badge) {
        badge.style.display = "none";
    }
}

function sendSeenReceipt(otherUserId) {
    stomp.send(
            "/app/seen",
            {},
            JSON.stringify({
                senderId: currentUser.id,
                receiverId: Number(otherUserId)
            })
    );
}

// ---------------- CURRENT USER ----------------

async function loadCurrentUser() {
    const response = await fetch("/api/me");
    currentUser = await response.json();
    loadInitialPreviews();
    loadAndApplyWallpaper();
}

const WALLPAPER_PRESET_CLASSES = ["wallpaper-teal", "wallpaper-sunset", "wallpaper-dots", "wallpaper-none", "wallpaper-custom"];

function applyWallpaper(value) {

    const panes = [messages, document.getElementById("groupMessages")].filter(Boolean);

    panes.forEach(pane => {

        WALLPAPER_PRESET_CLASSES.forEach(c => pane.classList.remove(c));
        pane.style.backgroundImage = "";

        if (!value || value === "default") {
            return; // default preset = the built-in dotted background already in the CSS
        }

        if (value.startsWith("/uploads/")) {
            pane.classList.add("wallpaper-custom");
            pane.style.backgroundImage = `url('${value}')`;
            return;
        }

        pane.classList.add("wallpaper-" + value);

    });

}

async function loadAndApplyWallpaper() {
    try {
        const response = await fetch("/api/settings");
        const settings = await response.json();
        applyWallpaper(settings.wallpaper);
    } catch (e) {
        // keep the default wallpaper if settings can't be loaded
    }
}

// expose so settings changes made elsewhere (e.g. after a live save) could
// re-apply immediately if this tab is reloaded
window.applyWallpaper = applyWallpaper;

async function loadInitialPreviews() {
    try {
        const response = await fetch(`/api/messages/previews/${currentUser.id}`);
        const previews = await response.json();
        Object.keys(previews).forEach(friendId => {
            updatePreview(friendId, previewTextFor(previews[friendId]));
        });
    } catch (e) {
        // Sidebar simply keeps the default "Say hi" placeholder if this fails.
    }
}

loadCurrentUser();

// ---------------- DARK MODE ----------------

if (localStorage.getItem("chatconnect-dark") === "true") {
    document.body.classList.add("dark");
}

darkToggle.onclick = function () {
    document.body.classList.toggle("dark");
    localStorage.setItem("chatconnect-dark", document.body.classList.contains("dark"));
};

// ---------------- EMOJI PICKER ----------------

EMOJIS.forEach(emoji => {
    const span = document.createElement("span");
    span.className = "emoji-option";
    span.innerText = emoji;
    span.onclick = function () {
        input.value += emoji;
        input.focus();
    };
    emojiPicker.appendChild(span);
});

emojiBtn.onclick = function () {
    emojiPicker.style.display = emojiPicker.style.display === "none" ? "grid" : "none";
};

document.addEventListener("click", function (e) {
    if (!emojiPicker.contains(e.target) && e.target !== emojiBtn) {
        emojiPicker.style.display = "none";
    }
});

// ---------------- REPLY ----------------

function startReply(messageId, sender, text) {
    replyingTo = { messageId, sender, text };
    replyBarSender.innerText = sender;
    replyBarText.innerText = text;
    replyBar.style.display = "flex";
    input.focus();
}

cancelReply.onclick = function () {
    replyingTo = null;
    replyBar.style.display = "none";
};

// ---------------- CONNECT WEBSOCKET ----------------

stomp.connect({}, function () {

    console.log("Connected Successfully");

    // ---------------- RECEIVE MESSAGES / SEEN / DELETE ----------------

    stomp.subscribe("/user/queue/messages", function (response) {

        const chat = JSON.parse(response.body);

        if (chat.type === "SEEN") {

            if (selectedFriend != null && chat.senderId == selectedFriend) {
                document.querySelectorAll(".my-message .msg-meta i").forEach(i => {
                    i.classList.remove("fa-check");
                    i.classList.add("fa-solid", "fa-check-double", "seen-tick");
                });
            }

            return;

        }

        if (chat.type === "DELETE") {

            const el = document.querySelector(`[data-message-id="${chat.messageId}"]`);

            if (el) {
                el.querySelector(".bubble-body").innerHTML =
                        '<div class="chat-text deleted-text"><i class="fa-solid fa-ban"></i> This message was deleted</div>';
            }

            return;

        }

        if (chat.type === "EDIT") {

            const el = document.querySelector(`[data-message-id="${chat.messageId}"]`);

            if (el) {

                const textEl = el.querySelector(".chat-text");

                if (textEl) textEl.innerHTML = linkify(chat.content || "");

                const meta = el.querySelector(".msg-meta");

                if (meta && !meta.querySelector(".edited-tag")) {
                    const tag = document.createElement("span");
                    tag.className = "edited-tag";
                    tag.innerText = "(edited)";
                    meta.prepend(tag);
                }

            }

            return;

        }

        if (chat.type === "REACTION") {

            const el = document.querySelector(`[data-message-id="${chat.messageId}"]`);

            if (el) {
                renderReactionPills(el, chat.reactions || {});
            }

            return;

        }

        if (chat.type === "PIN" || chat.type === "UNPIN") {

            const el = document.querySelector(`[data-message-id="${chat.messageId}"]`);

            if (el) {

                el.dataset.pinned = chat.type === "PIN" ? "true" : "false";

                setPinnedUi(el, chat.type === "PIN");

            }

            return;

        }

        if (chat.type === "SNAP_VIEWED") {

            const el = document.querySelector(`[data-message-id="${chat.messageId}"]`);

            if (el) {
                const bubble = el.querySelector(".snap-bubble.sent");
                if (bubble) {
                    bubble.innerHTML = `<i class="fa-solid fa-camera-retro"></i> Snap · Opened`;
                }
            }

            return;

        }

        const otherPartyId = chat.senderId == currentUser.id
                ? chat.receiverId
                : chat.senderId;

        const previewText = previewTextFor(chat);

        updatePreview(otherPartyId, previewText);

        const isOpenChat =
                selectedFriend != null &&
                (chat.senderId == selectedFriend || chat.receiverId == selectedFriend);

        if (isOpenChat) {

            addMessage({
                id: chat.messageId,
                content: chat.content,
                fileUrl: chat.fileUrl,
                fileName: chat.fileName,
                fileType: chat.fileType,
                time: chat.time,
                replyToContent: chat.replyToContent,
                replyToSender: chat.replyToSender,
                forwarded: chat.forwarded,
                snap: chat.snap,
                snapOpened: chat.snapOpened
            }, chat.senderId == currentUser.id);

            if (chat.senderId != currentUser.id) {
                sendSeenReceipt(chat.senderId);
            }

        } else if (chat.senderId != currentUser.id) {

            incrementUnread(chat.senderId);

        }

    });

    // ---------------- ONLINE STATUS ----------------

    stomp.subscribe("/topic/status", function (response) {

        const status = JSON.parse(response.body);

        const label = document.getElementById("status-" + status.userId);

        if (label) {
            label.innerHTML = status.online ? "🟢 Online" : "⚫ Last Seen " + status.lastSeen;
        }

        if (selectedFriend != null && status.userId == selectedFriend) {
            document.getElementById("chatStatus").innerHTML =
                    status.online ? "🟢 Online" : "⚫ Last Seen " + status.lastSeen;
        }

    });

    // ---------------- TYPING INDICATOR ----------------

    stomp.subscribe("/topic/typing", function (response) {

        const typing = JSON.parse(response.body);

        if (selectedFriend == null) return;

        if (typing.senderId == selectedFriend && typing.receiverId == currentUser.id) {
            const label = document.getElementById("typing");
            label.innerHTML = typing.typing ? typing.senderName + " is typing..." : "";
        }

    });

    // let group-chat.js (loaded after this file) know the socket is ready
    if (typeof onChatSocketConnected === "function") {
        onChatSocketConnected();
    }

});

// ---------------- SEND TEXT MESSAGE ----------------

sendBtn.onclick = function () {

    if (selectedFriend == null) {
        alert("Please select a friend");
        return;
    }

    const text = input.value.trim();

    if (text === "") return;

    stomp.send(
            "/app/chat",
            {},
            JSON.stringify({
                senderId: currentUser.id,
                receiverId: Number(selectedFriend),
                content: text,
                time: currentTime(),
                replyToContent: replyingTo ? replyingTo.text : null,
                replyToSender: replyingTo ? replyingTo.sender : null
            })
    );

    input.value = "";

    updatePreview(selectedFriend, text);

    cancelReply.onclick();

    document.getElementById("typing").innerHTML = "";

};

// ---------------- ENTER KEY ----------------

input.addEventListener("keypress", function (e) {
    if (e.key === "Enter") {

        // If a voice message is being recorded, Enter stops/sends it
        // instead of trying to send whatever (usually empty) text is
        // sitting in the message box - mirrors clicking the mic again.
        if (mediaRecorder && mediaRecorder.state === "recording") {
            mediaRecorder.stop();
            return;
        }

        sendBtn.click();
    }
});

// ---------------- TYPING ----------------

input.addEventListener("keyup", function () {

    if (selectedFriend == null) return;

    stomp.send(
            "/app/typing",
            {},
            JSON.stringify({
                senderId: currentUser.id,
                receiverId: Number(selectedFriend),
                senderName: currentUser.firstName,
                typing: true
            })
    );

    clearTimeout(typingTimeout);

    typingTimeout = setTimeout(function () {

        stomp.send(
                "/app/typing",
                {},
                JSON.stringify({
                    senderId: currentUser.id,
                    receiverId: Number(selectedFriend),
                    senderName: currentUser.firstName,
                    typing: false
                })
        );

    }, 1000);

});

// ---------------- ATTACH / SEND FILE ----------------

attachBtn.onclick = function () {

    if (selectedFriend == null) {
        alert("Please select a friend");
        return;
    }

    fileInput.click();

};

async function uploadAndSend(file, extraFields) {

    const formData = new FormData();
    formData.append("file", file);

    uploadToast.style.display = "block";

    try {

        const response = await fetch("/api/messages/upload", {
            method: "POST",
            body: formData
        });

        if (!response.ok) {
            const err = await response.json().catch(() => ({}));
            alert(err.error || "Upload failed");
            return;
        }

        const result = await response.json();

        updatePreview(
                selectedFriend,
                isImage(result.fileType) ? "📷 Photo" : isAudio(result.fileType) ? "🎤 Voice message" : "📎 " + result.fileName
        );

        stomp.send(
                "/app/chat",
                {},
                JSON.stringify(Object.assign({
                    senderId: currentUser.id,
                    receiverId: Number(selectedFriend),
                    content: "",
                    fileUrl: result.url,
                    fileName: result.fileName,
                    fileType: result.fileType,
                    time: currentTime()
                }, extraFields || {}))
        );

    } catch (e) {

        alert("Upload failed: " + e.message);

    } finally {

        uploadToast.style.display = "none";

    }

}

fileInput.addEventListener("change", async function () {

    const file = fileInput.files[0];

    if (!file) return;

    if (selectedFriend == null) {
        alert("Please select a friend");
        fileInput.value = "";
        return;
    }

    await uploadAndSend(file);

    fileInput.value = "";

});

// ---------------- VOICE MESSAGES ----------------

micBtn.onclick = async function () {

    if (selectedFriend == null) {
        alert("Please select a friend");
        return;
    }

    if (mediaRecorder && mediaRecorder.state === "recording") {

        mediaRecorder.stop();
        return;

    }

    try {

        const stream = await navigator.mediaDevices.getUserMedia({ audio: true });

        recordedChunks = [];

        mediaRecorder = new MediaRecorder(stream);

        mediaRecorder.ondataavailable = function (e) {
            if (e.data.size > 0) recordedChunks.push(e.data);
        };

        mediaRecorder.onstart = function () {

            micBtn.classList.add("recording");

            recordSeconds = 0;

            recordingToast.style.display = "block";

            recordTimerEl.innerText = "0:00";

            recordTimerInterval = setInterval(function () {

                recordSeconds++;

                const mins = Math.floor(recordSeconds / 60);

                const secs = recordSeconds % 60;

                recordTimerEl.innerText = mins + ":" + String(secs).padStart(2, "0");

            }, 1000);

        };

        mediaRecorder.onstop = function () {

            micBtn.classList.remove("recording");

            recordingToast.style.display = "none";

            clearInterval(recordTimerInterval);

            stream.getTracks().forEach(track => track.stop());

            const blob = new Blob(recordedChunks, { type: "audio/webm" });

            const file = new File([blob], "voice-message.webm", { type: "audio/webm" });

            uploadAndSend(file);

        };

        mediaRecorder.start();

    } catch (e) {

        alert("Microphone access denied or unavailable: " + e.message);

    }

};

// ---------------- STICKERS & GIFS ----------------

const STICKERS = [
    { name: "Thumbs up", url: "/images/stickers/thumbs-up.svg" },
    { name: "Heart", url: "/images/stickers/heart.svg" },
    { name: "Laughing", url: "/images/stickers/laughing.svg" },
    { name: "Fire", url: "/images/stickers/fire.svg" },
    { name: "Party", url: "/images/stickers/party.svg" },
    { name: "Clap", url: "/images/stickers/clap.svg" },
    { name: "Cool", url: "/images/stickers/cool.svg" },
    { name: "Wow", url: "/images/stickers/wow.svg" }
];

// Giphy's publicly documented beta test key - fine for trying the feature,
// but rate limited; if it stops working, swap in a real key from
// https://developers.giphy.com in application config / here.
const GIPHY_API_KEY = "dc6zaTOxFJmzC";

const mediaPickerEl = document.createElement("div");
mediaPickerEl.id = "mediaPicker";
mediaPickerEl.className = "media-picker";
mediaPickerEl.innerHTML = `
    <div class="media-picker-tabs">
        <button type="button" class="media-tab active" data-tab="stickers">Stickers</button>
        <button type="button" class="media-tab" data-tab="gifs">GIFs</button>
    </div>
    <div class="media-tab-pane" data-pane="stickers">
        <div class="sticker-grid"></div>
    </div>
    <div class="media-tab-pane" data-pane="gifs" style="display:none;">
        <input type="text" class="gif-search-input" placeholder="Search GIFs...">
        <div class="gif-grid"></div>
    </div>
`;
document.body.appendChild(mediaPickerEl);

const stickerGrid = mediaPickerEl.querySelector(".sticker-grid");
let mediaPickerSendFn = null;
let mediaPickerAnchor = null;

STICKERS.forEach(s => {
    const img = document.createElement("img");
    img.src = s.url;
    img.alt = s.name;
    img.title = s.name;
    img.className = "sticker-option";
    img.onclick = function () {
        if (mediaPickerSendFn) mediaPickerSendFn(s.url, s.name + ".svg", "image/svg+xml");
        closeMediaPicker();
    };
    stickerGrid.appendChild(img);
});

const gifGrid = mediaPickerEl.querySelector(".gif-grid");
const gifSearchInput = mediaPickerEl.querySelector(".gif-search-input");
let gifSearchTimeout;

async function searchGifs(query) {

    gifGrid.innerHTML = `<div class="gif-status">Loading...</div>`;

    try {

        const endpoint = query
                ? `https://api.giphy.com/v1/gifs/search?api_key=${GIPHY_API_KEY}&q=${encodeURIComponent(query)}&limit=12&rating=g`
                : `https://api.giphy.com/v1/gifs/trending?api_key=${GIPHY_API_KEY}&limit=12&rating=g`;

        const res = await fetch(endpoint);

        if (!res.ok) throw new Error("GIF search unavailable");

        const data = await res.json();

        gifGrid.innerHTML = "";

        (data.data || []).forEach(gif => {

            const img = document.createElement("img");
            img.src = gif.images.fixed_height_small.url;
            img.className = "gif-option";
            img.onclick = function () {
                if (mediaPickerSendFn) mediaPickerSendFn(gif.images.original.url, "gif.gif", "image/gif");
                closeMediaPicker();
            };
            gifGrid.appendChild(img);

        });

        if (!data.data || data.data.length === 0) {
            gifGrid.innerHTML = `<div class="gif-status">No GIFs found.</div>`;
        }

    } catch (e) {
        gifGrid.innerHTML = `<div class="gif-status">Couldn't load GIFs right now.</div>`;
    }

}

gifSearchInput.addEventListener("input", function () {
    clearTimeout(gifSearchTimeout);
    gifSearchTimeout = setTimeout(() => searchGifs(gifSearchInput.value.trim()), 400);
});

mediaPickerEl.querySelectorAll(".media-tab").forEach(tab => {
    tab.onclick = function () {

        mediaPickerEl.querySelectorAll(".media-tab").forEach(t => t.classList.remove("active"));
        tab.classList.add("active");

        mediaPickerEl.querySelectorAll(".media-tab-pane").forEach(p => {
            p.style.display = p.dataset.pane === tab.dataset.tab ? "block" : "none";
        });

        if (tab.dataset.tab === "gifs" && gifGrid.children.length === 0) {
            searchGifs("");
        }

    };
});

function openMediaPicker(anchorBtn, sendFn) {
    mediaPickerSendFn = sendFn;
    mediaPickerAnchor = anchorBtn;
    mediaPickerEl.classList.add("open");
    const rect = anchorBtn.getBoundingClientRect();
    const left = Math.min(Math.max(8, rect.left), window.innerWidth - 300);
    mediaPickerEl.style.left = left + "px";
    mediaPickerEl.style.top = Math.max(8, rect.top - 360) + "px";
}

function closeMediaPicker() {
    mediaPickerEl.classList.remove("open");
    mediaPickerSendFn = null;
}

document.addEventListener("click", function (e) {
    if (mediaPickerEl.classList.contains("open") &&
            !mediaPickerEl.contains(e.target) &&
            e.target !== mediaPickerAnchor &&
            !(mediaPickerAnchor && mediaPickerAnchor.contains(e.target))) {
        closeMediaPicker();
    }
});

window.openMediaPicker = openMediaPicker;

const stickerBtn = document.getElementById("stickerBtn");

stickerBtn.onclick = function () {

    if (selectedFriend == null) {
        alert("Please select a friend");
        return;
    }

    openMediaPicker(stickerBtn, function (url, name, type) {

        stomp.send(
                "/app/chat",
                {},
                JSON.stringify({
                    senderId: currentUser.id,
                    receiverId: Number(selectedFriend),
                    content: "",
                    fileUrl: url,
                    fileName: name,
                    fileType: type,
                    time: currentTime()
                })
        );

        updatePreview(selectedFriend, type === "image/gif" ? "GIF" : "Sticker");

    });

};

// ---------------- SNAPS (view-once photos) ----------------

const snapBtn = document.getElementById("snapBtn");
const snapFileInput = document.getElementById("snapFileInput");

snapBtn.onclick = function () {

    if (selectedFriend == null) {
        alert("Please select a friend");
        return;
    }

    snapFileInput.click();

};

snapFileInput.addEventListener("change", async function () {

    const file = snapFileInput.files[0];

    if (!file) return;

    await uploadAndSend(file, { snap: true, content: "" });

    updatePreview(selectedFriend, "📸 Snap");

    snapFileInput.value = "";

});

function openSnapViewer(fileUrl, fileType, onClose) {

    const overlay = document.createElement("div");
    overlay.className = "snap-viewer-overlay";

    const mediaHtml = isImage(fileType)
            ? `<img src="${fileUrl}" class="snap-viewer-media">`
            : `<div class="snap-viewer-media">Unsupported snap</div>`;

    overlay.innerHTML = `
        ${mediaHtml}
        <div class="snap-viewer-hint">Tap anywhere to close - this snap won't be shown again</div>
    `;

    document.body.appendChild(overlay);

    function close() {
        overlay.remove();
        if (onClose) onClose();
    }

    overlay.onclick = close;

    // auto-close after a few seconds, Snapchat-style
    setTimeout(close, 8000);

}

// ---------------- ADD MESSAGE ----------------

const QUICK_REACT_EMOJIS = ["❤️", "😂", "🔥", "👍", "😮", "😢"];

function renderReactionPills(wrapper, reactions) {

    let pillsContainer = wrapper.querySelector(".reaction-pills");

    reactions = reactions || {};

    const counts = {}; // emoji -> count
    let mineEmoji = null;

    Object.keys(reactions).forEach(userId => {
        const emoji = reactions[userId];
        counts[emoji] = (counts[emoji] || 0) + 1;
        if (Number(userId) === Number(currentUser.id)) {
            mineEmoji = emoji;
        }
    });

    const emojis = Object.keys(counts);

    if (emojis.length === 0) {
        if (pillsContainer) pillsContainer.remove();
        return;
    }

    if (!pillsContainer) {
        pillsContainer = document.createElement("div");
        pillsContainer.className = "reaction-pills";
        const body = wrapper.querySelector(".bubble-body");
        body.insertAdjacentElement("afterend", pillsContainer);
    }

    pillsContainer.innerHTML = "";

    emojis.forEach(emoji => {
        const pill = document.createElement("span");
        pill.className = "reaction-pill" + (emoji === mineEmoji ? " mine" : "");
        pill.innerHTML = `${emoji} <span>${counts[emoji]}</span>`;
        pill.onclick = function () {
            sendReaction(wrapper.dataset.messageId, emoji);
        };
        pillsContainer.appendChild(pill);
    });

}

function sendReaction(messageId, emoji) {

    if (!messageId || !selectedFriend) return;

    stomp.send(
            "/app/reaction",
            {},
            JSON.stringify({
                messageId: Number(messageId),
                senderId: currentUser.id,
                receiverId: Number(selectedFriend),
                emoji: emoji
            })
    );

}

function setPinnedUi(wrapper, pinned) {

    let tag = wrapper.querySelector(".pinned-tag");
    const body = wrapper.querySelector(".bubble-body");

    if (pinned) {
        if (!tag) {
            tag = document.createElement("div");
            tag.className = "pinned-tag";
            tag.innerHTML = `<i class="fa-solid fa-thumbtack"></i> Pinned`;
            body.prepend(tag);
        }
    } else if (tag) {
        tag.remove();
    }

    const pinIcon = wrapper.querySelector(".pin-icon");
    if (pinIcon) pinIcon.classList.toggle("active", pinned);

}

function openForwardModal(messageId) {

    const backdrop = document.getElementById("forwardModalBackdrop");
    const list = document.getElementById("forwardTargetList");

    list.innerHTML = "";

    document.querySelectorAll(".friend").forEach(friend => {

        const row = document.createElement("div");
        row.className = "forward-target";
        row.innerHTML = `<img src="${friend.dataset.image}"><span>${escapeHtml(friend.dataset.name)}</span>`;

        row.onclick = function () {

            stomp.send(
                    "/app/forward",
                    {},
                    JSON.stringify({
                        messageId: Number(messageId),
                        senderId: currentUser.id,
                        receiverId: Number(friend.dataset.id)
                    })
            );

            backdrop.classList.remove("open");

        };

        list.appendChild(row);

    });

    backdrop.classList.add("open");

}

document.getElementById("forwardModalBackdrop").addEventListener("click", function (e) {
    if (e.target === this) this.classList.remove("open");
});

function addMessage(msg, mine) {

    const wrapper = document.createElement("div");

    wrapper.className = mine ? "my-message" : "friend-message";

    if (msg.id) {
        wrapper.setAttribute("data-message-id", msg.id);
    }

    let bodyHtml = "";

    if (msg.pinned) {
        bodyHtml += `<div class="pinned-tag"><i class="fa-solid fa-thumbtack"></i> Pinned</div>`;
    }

    if (msg.forwarded) {
        bodyHtml += `<div class="forwarded-tag"><i class="fa-solid fa-share"></i> Forwarded</div>`;
    }

    if (msg.replyToContent) {
        bodyHtml += `<div class="quoted-reply"><div class="quoted-sender">${escapeHtml(msg.replyToSender || "")}</div><div class="quoted-text">${escapeHtml(msg.replyToContent)}</div></div>`;
    }

    if (msg.snap) {

        if (mine) {

            bodyHtml += `<div class="snap-bubble sent"><i class="fa-solid fa-camera-retro"></i> Snap ${msg.snapOpened ? "· Opened" : "· Sent"}</div>`;

        } else if (msg.snapOpened) {

            bodyHtml += `<div class="snap-bubble opened"><i class="fa-solid fa-camera-retro"></i> Snap opened</div>`;

        } else {

            bodyHtml += `<div class="snap-bubble unopened" data-snap-id="${msg.id}"><i class="fa-solid fa-camera-retro"></i> Tap to view snap</div>`;

        }

    } else if (msg.fileUrl) {

        if (isImage(msg.fileType)) {

            bodyHtml += `<div class="chat-image-wrap"><a href="${msg.fileUrl}" target="_blank"><img src="${msg.fileUrl}" class="chat-image" alt="image"></a><a href="${msg.fileUrl}" download="${escapeHtml(msg.fileName || 'photo.jpg')}" class="chat-image-download" title="Download"><i class="fa-solid fa-download"></i></a></div>`;

        } else if (isAudio(msg.fileType)) {

            bodyHtml += `<audio controls src="${msg.fileUrl}" class="chat-audio"></audio>`;

        } else {

            bodyHtml += `<a href="${msg.fileUrl}" target="_blank" download class="chat-file"><i class="fa-solid fa-file-arrow-down"></i><span>${escapeHtml(msg.fileName || "Download file")}</span></a>`;

        }

        if (msg.content) {
            bodyHtml += `<div class="chat-caption">${linkify(msg.content)}</div>`;
        }

    } else {

        bodyHtml += `<div class="chat-text">${linkify(msg.content || "")}</div>`;

    }

    let tickHtml = "";

    if (mine) {
        tickHtml = msg.seen
                ? ' <i class="fa-solid fa-check-double seen-tick"></i>'
                : ' <i class="fa-solid fa-check"></i>';
    }

    const editedTagHtml = msg.edited ? `<span class="edited-tag">(edited)</span>` : "";

    const timeHtml = msg.time
            ? `<div class="msg-meta">${editedTagHtml}${msg.time}${tickHtml}</div>`
            : "";

    let actionsHtml = `<div class="msg-actions">`;
    actionsHtml += `<i class="fa-solid fa-reply reply-icon" title="Reply"></i>`;

    if (msg.id) {

        actionsHtml += `<i class="fa-regular fa-face-smile react-icon" title="React"></i>`;
        actionsHtml += `<i class="fa-${msg.starred ? "solid" : "regular"} fa-star star-icon${msg.starred ? " active" : ""}" title="Star"></i>`;
        actionsHtml += `<i class="fa-solid fa-thumbtack pin-icon${msg.pinned ? " active" : ""}" title="Pin"></i>`;
        actionsHtml += `<i class="fa-solid fa-share forward-icon" title="Forward"></i>`;

        if (mine && !msg.fileUrl && !msg.deleted) {
            actionsHtml += `<i class="fa-solid fa-pen edit-icon" title="Edit"></i>`;
        }

        actionsHtml += `<i class="fa-solid fa-eye-slash delete-me-icon" title="Delete for me"></i>`;

        if (mine) {
            actionsHtml += `<i class="fa-solid fa-trash delete-icon" title="Delete for everyone"></i>`;
        }

    }

    actionsHtml += `</div>`;

    const quickReactHtml = `<div class="quick-react-popover">${QUICK_REACT_EMOJIS.map(e => `<span>${e}</span>`).join("")}</div>`;

    wrapper.innerHTML = `<div class="bubble-body">${bodyHtml}</div>${timeHtml}${actionsHtml}${quickReactHtml}`;

    const snapBubble = wrapper.querySelector(".snap-bubble.unopened");

    if (snapBubble) {
        snapBubble.onclick = async function () {

            try {

                const res = await fetch(`/api/messages/${msg.id}/view-snap?userId=${currentUser.id}`, { method: "POST" });

                if (!res.ok) {
                    alert("Couldn't open this snap.");
                    return;
                }

                const data = await res.json();

                openSnapViewer(data.fileUrl, data.fileType, function () {
                    msg.snapOpened = true;
                    snapBubble.classList.remove("unopened");
                    snapBubble.classList.add("opened");
                    snapBubble.innerHTML = `<i class="fa-solid fa-camera-retro"></i> Snap opened`;
                    snapBubble.onclick = null;
                });

            } catch (e) {
                alert("Couldn't open this snap.");
            }

        };
    }

    const replyIcon = wrapper.querySelector(".reply-icon");

    if (replyIcon) {
        replyIcon.onclick = function () {
            const senderLabel = mine ? "You" : document.getElementById("chatName").innerText;
            const quoted = msg.fileUrl ? (msg.content || (isImage(msg.fileType) ? "📷 Photo" : "📎 " + msg.fileName)) : msg.content;
            startReply(msg.id, senderLabel, quoted || "");
        };
    }

    const reactIcon = wrapper.querySelector(".react-icon");
    const quickReactPopover = wrapper.querySelector(".quick-react-popover");

    if (reactIcon) {
        reactIcon.onclick = function (e) {
            e.stopPropagation();
            document.querySelectorAll(".quick-react-popover.open").forEach(p => {
                if (p !== quickReactPopover) p.classList.remove("open");
            });
            quickReactPopover.classList.toggle("open");
        };
    }

    if (quickReactPopover) {
        quickReactPopover.querySelectorAll("span").forEach(span => {
            span.onclick = function () {
                sendReaction(msg.id, span.innerText);
                quickReactPopover.classList.remove("open");
            };
        });
    }

    const starIcon = wrapper.querySelector(".star-icon");

    if (starIcon) {
        starIcon.onclick = async function () {

            const res = await fetch(`/api/messages/${msg.id}/star?userId=${currentUser.id}`, { method: "POST" });
            const data = await res.json();

            starIcon.classList.toggle("active", data.starred);
            starIcon.classList.toggle("fa-solid", data.starred);
            starIcon.classList.toggle("fa-regular", !data.starred);

        };
    }

    const pinIcon = wrapper.querySelector(".pin-icon");

    if (pinIcon) {
        pinIcon.onclick = function () {

            stomp.send(
                    "/app/pin",
                    {},
                    JSON.stringify({
                        messageId: msg.id,
                        senderId: currentUser.id,
                        receiverId: Number(selectedFriend)
                    })
            );

        };
    }

    const forwardIcon = wrapper.querySelector(".forward-icon");

    if (forwardIcon) {
        forwardIcon.onclick = function () {
            openForwardModal(msg.id);
        };
    }

    const editIcon = wrapper.querySelector(".edit-icon");

    if (editIcon) {
        editIcon.onclick = function () {

            const textEl = wrapper.querySelector(".chat-text");
            if (!textEl) return;

            const currentText = msg.content || "";

            const input = document.createElement("input");
            input.type = "text";
            input.className = "edit-input";
            input.value = currentText;

            textEl.replaceWith(input);
            input.focus();

            function commit() {

                const newContent = input.value.trim();

                if (newContent && newContent !== currentText) {

                    stomp.send(
                            "/app/edit",
                            {},
                            JSON.stringify({
                                messageId: msg.id,
                                senderId: currentUser.id,
                                receiverId: Number(selectedFriend),
                                content: newContent
                            })
                    );

                    msg.content = newContent;

                }

                const restored = document.createElement("div");
                restored.className = "chat-text";
                restored.innerHTML = linkify(msg.content || "");
                input.replaceWith(restored);

            }

            input.addEventListener("keydown", function (e) {
                if (e.key === "Enter") { e.preventDefault(); commit(); }
                if (e.key === "Escape") {
                    const restored = document.createElement("div");
                    restored.className = "chat-text";
                    restored.innerHTML = linkify(currentText);
                    input.replaceWith(restored);
                }
            });

            input.addEventListener("blur", commit);

        };
    }

    const deleteMeIcon = wrapper.querySelector(".delete-me-icon");

    if (deleteMeIcon) {
        deleteMeIcon.onclick = async function () {

            if (!confirm("Delete this message for you only?")) return;

            await fetch(`/api/messages/${msg.id}/for-me?userId=${currentUser.id}`, { method: "DELETE" });

            wrapper.remove();

        };
    }

    const deleteIcon = wrapper.querySelector(".delete-icon");

    if (deleteIcon) {
        deleteIcon.onclick = function () {

            if (!confirm("Delete this message for everyone?")) return;

            stomp.send(
                    "/app/delete",
                    {},
                    JSON.stringify({
                        messageId: msg.id,
                        senderId: currentUser.id,
                        receiverId: Number(selectedFriend)
                    })
            );

        };
    }

    if (msg.reactions) {
        renderReactionPills(wrapper, msg.reactions);
    }

    messages.appendChild(wrapper);

    messages.scrollTop = messages.scrollHeight;

}

document.addEventListener("click", function (e) {
    if (!e.target.closest(".quick-react-popover") && !e.target.classList.contains("react-icon")) {
        document.querySelectorAll(".quick-react-popover.open").forEach(p => p.classList.remove("open"));
    }
});


function addDateSeparator(label) {

    const sep = document.createElement("div");

    sep.className = "date-separator";

    sep.innerHTML = `<span>${escapeHtml(label)}</span>`;

    messages.appendChild(sep);

}

function formatDateLabel(dateStr) {

    const today = new Date();

    const todayStr = today.toLocaleDateString("en-GB", { day: "2-digit", month: "short", year: "numeric" }).replace(/ /g, " ");

    const yesterday = new Date(today);

    yesterday.setDate(today.getDate() - 1);

    const yesterdayStr = yesterday.toLocaleDateString("en-GB", { day: "2-digit", month: "short", year: "numeric" }).replace(/ /g, " ");

    if (dateStr === todayStr) return "Today";

    if (dateStr === yesterdayStr) return "Yesterday";

    return dateStr;

}

// ---------------- LOAD CHAT HISTORY ----------------

async function loadMessages(senderId, receiverId) {

    const response = await fetch(`/api/messages/${senderId}/${receiverId}`);

    const chats = await response.json();

    messages.innerHTML = "";

    let lastDate = null;

    chats.forEach(chat => {

        if (chat.sentDate && chat.sentDate !== lastDate) {
            addDateSeparator(formatDateLabel(chat.sentDate));
            lastDate = chat.sentDate;
        }

        if (chat.deleted) {

            addMessage({
                id: chat.id,
                content: "",
                time: chat.sentAt,
                deleted: true
            }, chat.senderId == senderId);

            const el = messages.lastElementChild;

            if (el) {
                el.querySelector(".bubble-body").innerHTML =
                        '<div class="chat-text deleted-text"><i class="fa-solid fa-ban"></i> This message was deleted</div>';
            }

            return;

        }

        addMessage({
            id: chat.id,
            content: chat.content,
            fileUrl: chat.fileUrl,
            fileName: chat.fileName,
            fileType: chat.fileType,
            time: chat.sentAt,
            replyToContent: chat.replyToContent,
            replyToSender: chat.replyToSender,
            seen: chat.seen,
            edited: chat.edited,
            pinned: chat.pinned,
            forwarded: chat.forwarded,
            reactions: chat.reactions,
            starred: chat.starred,
            snap: chat.snap,
            snapOpened: chat.snapOpened
        }, chat.senderId == senderId);

    });

    sendSeenReceipt(receiverId);

}

// ---------------- FRIEND CLICK ----------------

document.querySelectorAll(".friend").forEach(friend => {

    friend.onclick = function () {

        document.querySelectorAll(".friend").forEach(f => f.classList.remove("active"));
        friend.classList.add("active");

        selectedFriend = friend.dataset.id;

        clearUnread(selectedFriend);

        cancelReply.onclick();

        document.getElementById("chatName").innerHTML = friend.dataset.name;

        document.getElementById("chatProfile").src = friend.dataset.image;

        document.getElementById("chatStatus").innerHTML =
                friend.dataset.online === "true" ? "🟢 Online" : "⚫ Offline";

        document.getElementById("typing").innerHTML = "";

        loadMessages(currentUser.id, selectedFriend);

        if (typeof refreshRightPanelIfOpen === "function") refreshRightPanelIfOpen();

    };

});

// ---------------- SEARCH ----------------

document.getElementById("search").addEventListener("keyup", function () {

    const value = this.value.toLowerCase();

    document.querySelectorAll(".friend").forEach(friend => {
        friend.style.display =
                friend.innerText.toLowerCase().includes(value) ? "flex" : "none";
    });

});

// ==========================================================================
// PHASE 1 UI ADDITIONS — mobile drawer + right info panel
// These are purely additive: they don't touch any of the WebSocket/message
// logic above, they only wire up the new layout chrome.
// ==========================================================================

(function () {

    const sidebarEl = document.getElementById("sidebar");
    const sidebarBackdrop = document.getElementById("sidebarBackdrop");
    const hamburgerBtn = document.getElementById("hamburgerBtn");
    const rightPanelEl = document.getElementById("rightPanel");
    const infoToggle = document.getElementById("infoToggle");
    const infoToggleMobile = document.getElementById("infoToggleMobile");
    const rpClose = document.getElementById("rpClose");
    const rpAvatar = document.getElementById("rpAvatar");
    const rpName = document.getElementById("rpName");
    const rpSub = document.getElementById("rpSub");

    function openSidebar() {
        sidebarEl.classList.add("open");
        sidebarBackdrop.classList.add("open");
    }

    function closeSidebar() {
        sidebarEl.classList.remove("open");
        sidebarBackdrop.classList.remove("open");
    }

    if (hamburgerBtn) {
        hamburgerBtn.onclick = openSidebar;
    }

    if (sidebarBackdrop) {
        sidebarBackdrop.onclick = closeSidebar;
    }

    function toggleRightPanel() {
        if (rightPanelEl) {
            rightPanelEl.classList.toggle("open");
        }
    }

    if (infoToggle) infoToggle.onclick = toggleRightPanel;
    if (infoToggleMobile) infoToggleMobile.onclick = toggleRightPanel;
    if (rpClose) rpClose.onclick = () => rightPanelEl.classList.remove("open");

    // WhatsApp-style: tapping the contact's photo/name in the header opens
    // contact info (Block/Report/Media/Files/Links) directly, same content
    // as the (i) button - it just always opens rather than toggling closed.
    const chatHeaderProfile = document.getElementById("chatHeaderProfile");

    if (chatHeaderProfile) {
        chatHeaderProfile.onclick = function () {
            if (rightPanelEl && !rightPanelEl.classList.contains("open")) {
                rightPanelEl.classList.add("open");
            }
        };
    }

    // Right panel tab switching + data loading is handled in group-chat.js
    // (fetchRightPanelData/loadRightPanelData/renderRightPanelTab), which
    // covers both 1-1 and group conversations against the same #rpContent.

    // Keep the right panel + mobile drawer in sync whenever a conversation
    // is opened. This listens alongside the existing friend.onclick handler
    // rather than replacing it.
    document.querySelectorAll(".friend").forEach(friend => {
        friend.addEventListener("click", function () {

            if (rpAvatar) rpAvatar.src = friend.dataset.image;
            if (rpName) rpName.innerText = friend.dataset.name;
            if (rpSub) {
                rpSub.innerText = friend.dataset.online === "true" ? "Online" : "Offline";
            }

            // On mobile, selecting a friend should show the chat, not the drawer
            if (window.innerWidth <= 860) {
                closeSidebar();
            }

        });
    });

})();

// ---------------- MESSAGE SEARCH (within an open conversation) ----------------

(function () {

    const toggleBtn = document.getElementById("msgSearchToggle");
    const searchBar = document.getElementById("msgSearchBar");
    const searchInput = document.getElementById("msgSearchInput");
    const searchCount = document.getElementById("msgSearchCount");
    const closeBtn = document.getElementById("msgSearchClose");

    if (!toggleBtn || !searchBar || !searchInput) return;

    let debounceTimer = null;

    function clearHighlights() {
        document.querySelectorAll(".msg-highlight").forEach(el => el.classList.remove("msg-highlight"));
        searchCount.innerText = "";
    }

    toggleBtn.addEventListener("click", function () {
        searchBar.classList.toggle("open");
        if (searchBar.classList.contains("open")) {
            searchInput.focus();
        } else {
            searchInput.value = "";
            clearHighlights();
        }
    });

    closeBtn.addEventListener("click", function () {
        searchBar.classList.remove("open");
        searchInput.value = "";
        clearHighlights();
    });

    searchInput.addEventListener("keyup", function () {

        clearTimeout(debounceTimer);

        const q = this.value.trim();

        if (typeof selectedFriend === "undefined" || !selectedFriend || !q) {
            clearHighlights();
            return;
        }

        debounceTimer = setTimeout(async function () {

            try {

                const res = await fetch(
                        `/api/messages/${currentUser.id}/${selectedFriend}/search?q=${encodeURIComponent(q)}`
                );

                const results = await res.json();

                clearHighlights();

                searchCount.innerText = results.length + (results.length === 1 ? " match" : " matches");

                let first = null;

                results.forEach(r => {
                    const el = document.querySelector(`[data-message-id="${r.id}"]`);
                    if (el) {
                        el.classList.add("msg-highlight");
                        if (!first) first = el;
                    }
                });

                if (first) {
                    first.scrollIntoView({ behavior: "smooth", block: "center" });
                }

            } catch (err) {
                console.error("Message search failed", err);
            }

        }, 300);

    });

})();
