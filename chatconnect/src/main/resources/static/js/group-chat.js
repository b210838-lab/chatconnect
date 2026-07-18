// ============================================================================
// GROUP CHAT MODULE
// Loaded after dashboard.js. Reuses its globals (stomp, currentUser, EMOJIS,
// QUICK_REACT_EMOJIS, escapeHtml, linkify, isImage, isAudio, currentTime) but
// keeps its OWN dom ids/classes and its OWN data-gmessage-id attribute so
// nothing here can ever be matched by the 1-to-1 chat's global selectors
// (e.g. ".my-message", "[data-message-id]"), and vice versa.
// ============================================================================

let selectedGroup = null;
let currentGroupDetail = null;
let groupSubscription = null;
let groupReplyingTo = null;
let groupTypingTimeout = null;
let iAmTypingInGroup = false;
const GROUP_QUICK_REACT_EMOJIS = (typeof QUICK_REACT_EMOJIS !== "undefined")
        ? QUICK_REACT_EMOJIS
        : ["❤️", "😂", "🔥", "👍", "😮", "😢"];

// ---------------- DOM REFS ----------------

const tabChatsBtn = document.getElementById("tabChatsBtn");
const tabGroupsBtn = document.getElementById("tabGroupsBtn");
const chatsTabPane = document.getElementById("chatsTabPane");
const groupsTabPane = document.getElementById("groupsTabPane");
const groupListEl = document.getElementById("groupList");
const newGroupBtn = document.getElementById("newGroupBtn");
const groupSearchInput = document.getElementById("groupSearch");

const mainPanelEl = document.querySelector(".main");
const groupMainPanel = document.getElementById("groupMain");

const groupChatAvatar = document.getElementById("groupChatAvatar");
const groupChatName = document.getElementById("groupChatName");
const groupChatSub = document.getElementById("groupChatSub");
const groupTypingEl = document.getElementById("groupTyping");
const groupInfoToggle = document.getElementById("groupInfoToggle");

const groupMessagesEl = document.getElementById("groupMessages");
const groupReplyBar = document.getElementById("groupReplyBar");
const groupReplyBarSender = document.getElementById("groupReplyBarSender");
const groupReplyBarText = document.getElementById("groupReplyBarText");
const groupCancelReply = document.getElementById("groupCancelReply");

const groupEmojiBtn = document.getElementById("groupEmojiBtn");
const groupEmojiPicker = document.getElementById("groupEmojiPicker");
const groupAttachBtn = document.getElementById("groupAttachBtn");
const groupFileInput = document.getElementById("groupFileInput");
const groupMessageInput = document.getElementById("groupMessageInput");
const groupSendBtn = document.getElementById("groupSendBtn");

const createGroupModalBackdrop = document.getElementById("createGroupModalBackdrop");
const newGroupNameInput = document.getElementById("newGroupName");
const newGroupDescInput = document.getElementById("newGroupDesc");
const newGroupMemberPicker = document.getElementById("newGroupMemberPicker");
const cancelCreateGroupBtn = document.getElementById("cancelCreateGroup");
const confirmCreateGroupBtn = document.getElementById("confirmCreateGroup");

const groupInfoModalBackdrop = document.getElementById("groupInfoModalBackdrop");
const groupInfoMainView = document.getElementById("groupInfoMainView");
const groupInfoAddMembersView = document.getElementById("groupInfoAddMembersView");
const groupInfoAvatar = document.getElementById("groupInfoAvatar");
const groupInfoImageInput = document.getElementById("groupInfoImageInput");
const groupInfoNameInput = document.getElementById("groupInfoNameInput");
const groupInfoDescInput = document.getElementById("groupInfoDescInput");
const saveGroupInfoBtn = document.getElementById("saveGroupInfoBtn");
const groupInfoMembersList = document.getElementById("groupInfoMembersList");
const openAddMembersBtn = document.getElementById("openAddMembersBtn");
const addMembersPicker = document.getElementById("addMembersPicker");
const cancelAddMembersBtn = document.getElementById("cancelAddMembers");
const confirmAddMembersBtn = document.getElementById("confirmAddMembers");
const leaveGroupBtn = document.getElementById("leaveGroupBtn");
const deleteGroupBtn = document.getElementById("deleteGroupBtn");

const createGroupSelection = new Set();
const addMembersSelection = new Set();

// ---------------- SMALL HELPERS ----------------

function allContacts() {
    return Array.from(document.querySelectorAll("#chatList .friend")).map(el => ({
        id: Number(el.dataset.id),
        name: el.dataset.name,
        image: el.dataset.image
    }));
}

async function groupApi(url, options) {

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

    if (res.status === 204 || res.status === 200 && res.headers.get("content-length") === "0") {
        return null;
    }

    const text = await res.text();
    return text ? JSON.parse(text) : null;

}

function openModal(backdrop) { backdrop.classList.add("open"); }
function closeModal(backdrop) { backdrop.classList.remove("open"); }

// ---------------- TAB SWITCHING ----------------

tabChatsBtn.onclick = function () {
    tabChatsBtn.classList.add("active");
    tabGroupsBtn.classList.remove("active");
    chatsTabPane.style.display = "";
    groupsTabPane.style.display = "none";
};

tabGroupsBtn.onclick = function () {
    tabGroupsBtn.classList.add("active");
    tabChatsBtn.classList.remove("active");
    groupsTabPane.style.display = "";
    chatsTabPane.style.display = "none";
    loadGroups();
};

// Selecting a 1-to-1 friend should close the group panel. dashboard.js binds
// its own onclick directly on each ".friend" element; this capture-phase
// delegated listener simply runs first and switches the view back.
document.getElementById("chatList").addEventListener("click", function (e) {
    if (e.target.closest(".friend")) {
        showOneToOnePanel();
        // deferred: let dashboard.js's own click handler (target phase, runs
        // after this capture-phase listener) update selectedFriend first
        setTimeout(function () {
            if (document.getElementById("rightPanel").classList.contains("open")) {
                loadRightPanelData();
                refreshBlockButtonState();
            }
        }, 0);
    }
}, true);

function showOneToOnePanel() {

    if (groupMainPanel.style.display === "none") return;

    groupMainPanel.style.display = "none";
    mainPanelEl.style.display = "flex";
    selectedGroup = null;

    if (groupSubscription) {
        groupSubscription.unsubscribe();
        groupSubscription = null;
    }

}

function showGroupPanel() {
    mainPanelEl.style.display = "none";
    groupMainPanel.style.display = "flex";
}

// ---------------- SOCKET WIRING ----------------

function onChatSocketConnected() {

    stomp.subscribe("/user/queue/groups", function (frame) {

        const event = JSON.parse(frame.body);
        handleGroupEvent(event);

    });

    if (groupsTabPane.style.display !== "none") {
        loadGroups();
    }

}

function handleGroupEvent(event) {

    // refresh the sidebar list either way so previews/membership stay current
    if (groupsTabPane.style.display !== "none") {
        loadGroups();
    }

    if (event.type === "DELETED" || (event.type === "MEMBER_REMOVED" && event.targetUserId === currentUser.id) ||
            (event.type === "LEFT" && event.actorId === currentUser.id)) {

        if (selectedGroup && Number(selectedGroup) === Number(event.groupId)) {

            showOneToOnePanel();

            if (event.type === "DELETED") {
                alert(`The group "${event.groupName}" was deleted.`);
            } else if (event.type === "MEMBER_REMOVED") {
                alert(`You were removed from "${event.groupName}".`);
            }

        }

        return;

    }

    if (selectedGroup && Number(selectedGroup) === Number(event.groupId)) {
        // metadata about the group currently open changed -> refresh header + member list
        refreshOpenGroupDetail();
    }

}

function subscribeToGroupTopic(groupId) {

    if (groupSubscription) {
        groupSubscription.unsubscribe();
    }

    groupSubscription = stomp.subscribe("/topic/group." + groupId, function (frame) {
        handleGroupSocketMessage(JSON.parse(frame.body));
    });

}

function handleGroupSocketMessage(chat) {

    if (!selectedGroup || Number(chat.groupId) !== Number(selectedGroup)) return;

    const mine = Number(chat.senderId) === Number(currentUser.id);

    switch (chat.type) {

        case "MESSAGE": {

            addGroupMessage({
                id: chat.messageId,
                groupId: chat.groupId,
                senderId: chat.senderId,
                senderName: chat.senderName,
                content: chat.content,
                time: chat.time,
                fileUrl: chat.fileUrl,
                fileName: chat.fileName,
                fileType: chat.fileType,
                replyToContent: chat.replyToContent,
                replyToSender: chat.replyToSender,
                seenCount: 0
            }, mine);

            if (!mine) {
                sendGroupSeen(chat.messageId);
            }

            break;

        }

        case "SEEN": {

            const wrapper = groupMessagesEl.querySelector(`[data-gmessage-id="${chat.messageId}"]`);
            if (wrapper) updateGroupSeenTick(wrapper, chat.seenCount);
            break;

        }

        case "DELETE": {

            const wrapper = groupMessagesEl.querySelector(`[data-gmessage-id="${chat.messageId}"]`);

            if (wrapper) {
                const textEl = wrapper.querySelector(".chat-text");
                if (textEl) textEl.innerHTML = `<span class="deleted-text"><i class="fa-solid fa-ban"></i> This message was deleted</span>`;
                wrapper.querySelectorAll(".chat-image,.chat-image-wrap,.chat-audio,.chat-file,.chat-caption").forEach(el => el.remove());
                const actions = wrapper.querySelector(".msg-actions");
                if (actions) actions.remove();
            }

            break;

        }

        case "EDIT": {

            const wrapper = groupMessagesEl.querySelector(`[data-gmessage-id="${chat.messageId}"]`);

            if (wrapper) {
                const textEl = wrapper.querySelector(".chat-text");
                if (textEl) textEl.innerHTML = linkify(chat.content || "");
                const meta = wrapper.querySelector(".msg-meta");
                if (meta && !meta.querySelector(".edited-tag")) {
                    meta.insertAdjacentHTML("afterbegin", `<span class="edited-tag">(edited)</span>`);
                }
            }

            break;

        }

        case "REACTION": {

            const wrapper = groupMessagesEl.querySelector(`[data-gmessage-id="${chat.messageId}"]`);
            if (wrapper) renderGroupReactionPills(wrapper, chat.reactions);
            break;

        }

        case "PIN":
        case "UNPIN": {

            const wrapper = groupMessagesEl.querySelector(`[data-gmessage-id="${chat.messageId}"]`);
            if (wrapper) setGroupPinnedUi(wrapper, chat.type === "PIN");
            break;

        }

        case "TYPING": {

            if (mine) return;

            if (chat.typing) {
                groupTypingEl.innerText = (chat.senderName || "Someone") + " is typing...";
            } else {
                groupTypingEl.innerText = "";
            }

            break;

        }

        default:
            break;

    }

}

function sendGroupSeen(messageId) {

    stomp.send("/app/group.seen", {}, JSON.stringify({
        groupId: selectedGroup,
        messageId: Number(messageId),
        senderId: currentUser.id
    }));

}

// ---------------- GROUP LIST ----------------

async function loadGroups() {

    let groups;

    try {
        groups = await groupApi("/api/groups");
    } catch (e) {
        groupListEl.innerHTML = `<div class="group-empty-hint">Couldn't load groups.</div>`;
        return;
    }

    if (!groups.length) {
        groupListEl.innerHTML = `<div class="group-empty-hint">No groups yet. Tap "New Group" to start one.</div>`;
        return;
    }

    groupListEl.innerHTML = "";

    groups.forEach(group => {

        const row = document.createElement("div");
        row.className = "group-row" + (selectedGroup && Number(selectedGroup) === group.id ? " active" : "");
        row.dataset.groupId = group.id;

        row.innerHTML = `
            <img src="${group.groupImage}" class="group-row-img">
            <div class="group-row-info">
                <div class="group-row-top">
                    <h6>${escapeHtml(group.name)}</h6>
                    <span class="group-row-meta">${group.memberCount} members</span>
                </div>
                <p class="group-row-preview">${escapeHtml(group.lastMessagePreview || "No messages yet")}</p>
            </div>
            ${group.unreadCount > 0 ? `<span class="unread-badge">${group.unreadCount}</span>` : ""}
        `;

        row.onclick = function () {
            document.querySelectorAll(".group-row").forEach(r => r.classList.remove("active"));
            row.classList.add("active");
            openGroup(group.id);
        };

        groupListEl.appendChild(row);

    });

}

groupSearchInput.addEventListener("input", function () {

    const q = groupSearchInput.value.trim().toLowerCase();

    document.querySelectorAll(".group-row").forEach(row => {
        const name = row.querySelector("h6").innerText.toLowerCase();
        row.style.display = name.includes(q) ? "" : "none";
    });

});

// ---------------- OPEN A GROUP ----------------

async function openGroup(groupId) {

    selectedGroup = groupId;

    showGroupPanel();
    subscribeToGroupTopic(groupId);

    groupMessagesEl.innerHTML = `<div class="group-empty-hint">Loading conversation...</div>`;
    groupTypingEl.innerText = "";

    await refreshOpenGroupDetail();

    let msgs;

    try {
        msgs = await groupApi(`/api/groups/${groupId}/messages`);
    } catch (e) {
        groupMessagesEl.innerHTML = `<div class="group-empty-hint">Couldn't load messages.</div>`;
        return;
    }

    groupMessagesEl.innerHTML = "";

    msgs.forEach(m => {

        const mine = Number(m.senderId) === Number(currentUser.id);

        m.time = m.sentAt; // REST DTO calls it sentAt, websocket payloads call it time - normalize here

        addGroupMessage(m, mine);

        if (!mine) {
            sendGroupSeen(m.id);
        }

    });

    groupMessagesEl.scrollTop = groupMessagesEl.scrollHeight;

    if (typeof refreshRightPanelIfOpen === "function") refreshRightPanelIfOpen();

}

async function refreshOpenGroupDetail() {

    if (!selectedGroup) return;

    try {
        currentGroupDetail = await groupApi(`/api/groups/${selectedGroup}`);
    } catch (e) {
        return;
    }

    groupChatAvatar.src = currentGroupDetail.groupImage;
    groupChatName.innerText = currentGroupDetail.name;
    groupChatSub.innerText = currentGroupDetail.members.length + " members - tap for group info";

}

// ---------------- RENDER A GROUP MESSAGE ----------------

function addGroupMessage(msg, mine) {

    const wrapper = document.createElement("div");
    wrapper.className = mine ? "my-gmsg" : "friend-gmsg";

    if (msg.id) {
        wrapper.setAttribute("data-gmessage-id", msg.id);
    }

    let bodyHtml = "";

    if (!mine && msg.senderName) {
        bodyHtml += `<div class="gmsg-sender">${escapeHtml(msg.senderName)}</div>`;
    }

    if (msg.pinned) {
        bodyHtml += `<div class="pinned-tag"><i class="fa-solid fa-thumbtack"></i> Pinned</div>`;
    }

    if (msg.replyToContent) {
        bodyHtml += `<div class="quoted-reply"><div class="quoted-sender">${escapeHtml(msg.replyToSender || "")}</div><div class="quoted-text">${escapeHtml(msg.replyToContent)}</div></div>`;
    }

    if (msg.deleted) {

        bodyHtml += `<div class="chat-text"><span class="deleted-text"><i class="fa-solid fa-ban"></i> This message was deleted</span></div>`;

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

    const memberCount = currentGroupDetail && currentGroupDetail.members ? currentGroupDetail.members.length : 2;

    let tickHtml = "";
    if (mine && !msg.deleted) {
        const seenByEveryone = (msg.seenCount || 0) >= (memberCount - 1) && memberCount > 1;
        tickHtml = seenByEveryone
                ? ' <i class="fa-solid fa-check-double seen-tick"></i>'
                : ' <i class="fa-solid fa-check"></i>';
    }

    const editedTagHtml = msg.edited ? `<span class="edited-tag">(edited)</span>` : "";

    const timeHtml = msg.time
            ? `<div class="msg-meta">${editedTagHtml}${msg.time}${tickHtml}</div>`
            : "";

    let actionsHtml = "";

    if (msg.id && !msg.deleted) {

        actionsHtml += `<div class="msg-actions">`;
        actionsHtml += `<i class="fa-solid fa-reply reply-icon" title="Reply"></i>`;
        actionsHtml += `<i class="fa-regular fa-face-smile react-icon" title="React"></i>`;
        actionsHtml += `<i class="fa-solid fa-thumbtack pin-icon${msg.pinned ? " active" : ""}" title="Pin"></i>`;

        if (mine && !msg.fileUrl) {
            actionsHtml += `<i class="fa-solid fa-pen edit-icon" title="Edit"></i>`;
        }

        actionsHtml += `<i class="fa-solid fa-eye-slash delete-me-icon" title="Delete for me"></i>`;

        if (mine) {
            actionsHtml += `<i class="fa-solid fa-trash delete-icon" title="Delete for everyone"></i>`;
        }

        actionsHtml += `</div>`;

    }

    const quickReactHtml = msg.id && !msg.deleted
            ? `<div class="quick-react-popover">${GROUP_QUICK_REACT_EMOJIS.map(e => `<span>${e}</span>`).join("")}</div>`
            : "";

    wrapper.innerHTML = `<div class="bubble-body">${bodyHtml}</div>${timeHtml}${actionsHtml}${quickReactHtml}`;

    wireGroupMessageActions(wrapper, msg, mine);

    if (msg.reactions) {
        renderGroupReactionPills(wrapper, msg.reactions);
    }

    groupMessagesEl.appendChild(wrapper);
    groupMessagesEl.scrollTop = groupMessagesEl.scrollHeight;

}

function wireGroupMessageActions(wrapper, msg, mine) {

    const replyIcon = wrapper.querySelector(".reply-icon");

    if (replyIcon) {
        replyIcon.onclick = function () {
            const senderLabel = mine ? "You" : (msg.senderName || "Member");
            const quoted = msg.fileUrl ? (msg.content || (isImage(msg.fileType) ? "📷 Photo" : "📎 " + msg.fileName)) : msg.content;
            startGroupReply(msg.id, senderLabel, quoted || "");
        };
    }

    const reactIcon = wrapper.querySelector(".react-icon");
    const quickReactPopover = wrapper.querySelector(".quick-react-popover");

    if (reactIcon && quickReactPopover) {
        reactIcon.onclick = function (e) {
            e.stopPropagation();
            document.querySelectorAll(".quick-react-popover.open").forEach(p => {
                if (p !== quickReactPopover) p.classList.remove("open");
            });
            quickReactPopover.classList.toggle("open");
        };

        quickReactPopover.querySelectorAll("span").forEach(span => {
            span.onclick = function () {
                sendGroupReaction(msg.id, span.innerText);
                quickReactPopover.classList.remove("open");
            };
        });
    }

    const pinIcon = wrapper.querySelector(".pin-icon");

    if (pinIcon) {
        pinIcon.onclick = function () {
            stomp.send("/app/group.pin", {}, JSON.stringify({
                groupId: selectedGroup,
                messageId: msg.id,
                senderId: currentUser.id
            }));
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

                    stomp.send("/app/group.edit", {}, JSON.stringify({
                        groupId: selectedGroup,
                        messageId: msg.id,
                        senderId: currentUser.id,
                        content: newContent
                    }));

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

            await groupApi(`/api/groups/messages/${msg.id}/for-me`, { method: "DELETE" }).catch(() => {});
            wrapper.remove();

        };
    }

    const deleteIcon = wrapper.querySelector(".delete-icon");

    if (deleteIcon) {
        deleteIcon.onclick = function () {

            if (!confirm("Delete this message for everyone?")) return;

            stomp.send("/app/group.delete", {}, JSON.stringify({
                groupId: selectedGroup,
                messageId: msg.id,
                senderId: currentUser.id
            }));

        };
    }

}

function sendGroupReaction(messageId, emoji) {

    if (!messageId || !selectedGroup) return;

    stomp.send("/app/group.reaction", {}, JSON.stringify({
        groupId: selectedGroup,
        messageId: Number(messageId),
        senderId: currentUser.id,
        emoji: emoji
    }));

}

function renderGroupReactionPills(wrapper, reactions) {

    let pillsContainer = wrapper.querySelector(".reaction-pills");

    reactions = reactions || {};

    const counts = {};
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
            sendGroupReaction(wrapper.dataset.gmessageId, emoji);
        };
        pillsContainer.appendChild(pill);
    });

}

function setGroupPinnedUi(wrapper, pinned) {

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

function updateGroupSeenTick(wrapper, seenCount) {

    const memberCount = currentGroupDetail && currentGroupDetail.members ? currentGroupDetail.members.length : 2;
    const meta = wrapper.querySelector(".msg-meta");
    if (!meta) return;

    const tick = meta.querySelector("i");
    if (!tick) return;

    const seenByEveryone = seenCount >= (memberCount - 1) && memberCount > 1;

    tick.className = seenByEveryone
            ? "fa-solid fa-check-double seen-tick"
            : "fa-solid fa-check";

}

// ---------------- REPLY BAR ----------------

function startGroupReply(messageId, senderLabel, quotedText) {

    groupReplyingTo = { messageId: messageId, sender: senderLabel, text: quotedText };

    groupReplyBarSender.innerText = senderLabel;
    groupReplyBarText.innerText = quotedText;
    groupReplyBar.style.display = "flex";

    groupMessageInput.focus();

}

groupCancelReply.onclick = function () {
    groupReplyingTo = null;
    groupReplyBar.style.display = "none";
};

// ---------------- EMOJI PICKER ----------------

EMOJIS.forEach(emoji => {
    const span = document.createElement("span");
    span.className = "emoji-option";
    span.innerText = emoji;
    span.onclick = function () {
        groupMessageInput.value += emoji;
        groupMessageInput.focus();
    };
    groupEmojiPicker.appendChild(span);
});

groupEmojiBtn.onclick = function () {
    groupEmojiPicker.style.display = groupEmojiPicker.style.display === "none" ? "grid" : "none";
};

document.addEventListener("click", function (e) {
    if (!groupEmojiPicker.contains(e.target) && e.target !== groupEmojiBtn) {
        groupEmojiPicker.style.display = "none";
    }
});

// ---------------- STICKERS & GIFS (shared picker defined in dashboard.js) ----------------

const groupStickerBtn = document.getElementById("groupStickerBtn");

if (groupStickerBtn && typeof window.openMediaPicker === "function") {

    groupStickerBtn.onclick = function () {

        if (!selectedGroup) {
            alert("Please select a group");
            return;
        }

        window.openMediaPicker(groupStickerBtn, function (url, name, type) {

            stomp.send("/app/group.send", {}, JSON.stringify({
                groupId: selectedGroup,
                senderId: currentUser.id,
                content: "",
                fileUrl: url,
                fileName: name,
                fileType: type
            }));

        });

    };

}

// ---------------- SEND MESSAGE / FILE ----------------

function sendGroupTextMessage() {

    const text = groupMessageInput.value.trim();

    if (!text || !selectedGroup) return;

    stomp.send("/app/group.send", {}, JSON.stringify({
        groupId: selectedGroup,
        senderId: currentUser.id,
        content: text,
        replyToContent: groupReplyingTo ? groupReplyingTo.text : null,
        replyToSender: groupReplyingTo ? groupReplyingTo.sender : null
    }));

    groupMessageInput.value = "";
    groupReplyingTo = null;
    groupReplyBar.style.display = "none";

    notifyGroupTyping(false);

}

groupSendBtn.onclick = sendGroupTextMessage;

groupMessageInput.addEventListener("keypress", function (e) {
    if (e.key === "Enter") {
        e.preventDefault();
        sendGroupTextMessage();
    }
});

function notifyGroupTyping(isTyping) {

    if (!selectedGroup || isTyping === iAmTypingInGroup) return;

    iAmTypingInGroup = isTyping;

    stomp.send("/app/group.typing", {}, JSON.stringify({
        groupId: selectedGroup,
        senderId: currentUser.id,
        senderName: currentUser.firstName,
        typing: isTyping
    }));

}

groupMessageInput.addEventListener("input", function () {

    notifyGroupTyping(true);

    clearTimeout(groupTypingTimeout);
    groupTypingTimeout = setTimeout(function () {
        notifyGroupTyping(false);
    }, 1500);

});

groupAttachBtn.onclick = function () {
    groupFileInput.click();
};

groupFileInput.onchange = async function () {

    const file = groupFileInput.files[0];
    if (!file || !selectedGroup) return;

    const formData = new FormData();
    formData.append("file", file);

    try {

        const uploadRes = await fetch("/api/messages/upload", { method: "POST", body: formData });
        const uploaded = await uploadRes.json();

        stomp.send("/app/group.send", {}, JSON.stringify({
            groupId: selectedGroup,
            senderId: currentUser.id,
            content: "",
            fileUrl: uploaded.url,
            fileName: uploaded.fileName,
            fileType: uploaded.fileType,
            replyToContent: groupReplyingTo ? groupReplyingTo.text : null,
            replyToSender: groupReplyingTo ? groupReplyingTo.sender : null
        }));

        groupReplyingTo = null;
        groupReplyBar.style.display = "none";

    } catch (e) {
        alert("File upload failed.");
    }

    groupFileInput.value = "";

};

// ---------------- CREATE GROUP ----------------

newGroupBtn.onclick = function () {

    createGroupSelection.clear();
    newGroupNameInput.value = "";
    newGroupDescInput.value = "";

    newGroupMemberPicker.innerHTML = "";

    allContacts().forEach(contact => {

        const row = document.createElement("div");
        row.className = "member-picker-row";
        row.innerHTML = `<input type="checkbox"><img src="${contact.image}"><span>${escapeHtml(contact.name)}</span>`;

        const checkbox = row.querySelector("input");

        row.onclick = function (e) {
            if (e.target !== checkbox) checkbox.checked = !checkbox.checked;
            if (checkbox.checked) createGroupSelection.add(contact.id);
            else createGroupSelection.delete(contact.id);
        };

        newGroupMemberPicker.appendChild(row);

    });

    openModal(createGroupModalBackdrop);

};

cancelCreateGroupBtn.onclick = function () {
    closeModal(createGroupModalBackdrop);
};

createGroupModalBackdrop.addEventListener("click", function (e) {
    if (e.target === this) closeModal(this);
});

confirmCreateGroupBtn.onclick = async function () {

    const name = newGroupNameInput.value.trim();

    if (!name) { alert("Please enter a group name."); return; }
    if (createGroupSelection.size === 0) { alert("Select at least one member."); return; }

    try {

        await groupApi("/api/groups", {
            method: "POST",
            body: JSON.stringify({
                name: name,
                description: newGroupDescInput.value.trim(),
                memberIds: Array.from(createGroupSelection)
            })
        });

        closeModal(createGroupModalBackdrop);
        tabGroupsBtn.click();

    } catch (e) {
        alert(e.message || "Could not create the group.");
    }

};

// ---------------- GROUP INFO / MEMBERS ----------------

groupInfoToggle.onclick = groupChatSub.onclick = async function () {

    if (!selectedGroup) return;

    await refreshOpenGroupDetail();
    renderGroupInfoModal();
    groupInfoMainView.style.display = "";
    groupInfoAddMembersView.style.display = "none";
    openModal(groupInfoModalBackdrop);

};

groupInfoModalBackdrop.addEventListener("click", function (e) {
    if (e.target === this) closeModal(this);
});

function renderGroupInfoModal() {

    if (!currentGroupDetail) return;

    groupInfoAvatar.src = currentGroupDetail.groupImage;
    groupInfoNameInput.value = currentGroupDetail.name;
    groupInfoDescInput.value = currentGroupDetail.description || "";

    const iAmAdmin = currentGroupDetail.youAreAdmin;

    groupInfoNameInput.disabled = !iAmAdmin;
    groupInfoDescInput.disabled = !iAmAdmin;
    saveGroupInfoBtn.style.display = iAmAdmin ? "" : "none";
    openAddMembersBtn.style.display = iAmAdmin ? "" : "none";
    deleteGroupBtn.style.display = "";
    groupInfoAvatar.style.cursor = iAmAdmin ? "pointer" : "default";

    groupInfoMembersList.innerHTML = "";

    currentGroupDetail.members.forEach(member => {

        const row = document.createElement("div");
        row.className = "group-member-row";

        const isMe = member.userId === currentUser.id;

        row.innerHTML = `
            <img src="${member.profileImage}">
            <span class="gm-name">${escapeHtml(member.firstName + " " + member.lastName)}${isMe ? " (you)" : ""}</span>
            ${member.admin ? `<span class="gm-admin-tag">Admin</span>` : ""}
        `;

        if (iAmAdmin && !isMe) {

            const promoteBtn = document.createElement("button");
            promoteBtn.className = "gm-action promote";
            promoteBtn.innerText = member.admin ? "Demote" : "Promote";
            promoteBtn.onclick = () => toggleMemberAdmin(member.userId, member.admin);
            row.appendChild(promoteBtn);

            const removeBtn = document.createElement("button");
            removeBtn.className = "gm-action";
            removeBtn.innerText = "Remove";
            removeBtn.onclick = () => removeMember(member.userId);
            row.appendChild(removeBtn);

        }

        groupInfoMembersList.appendChild(row);

    });

}

async function toggleMemberAdmin(memberId, isCurrentlyAdmin) {

    try {

        const endpoint = isCurrentlyAdmin ? "demote" : "promote";
        currentGroupDetail = await groupApi(`/api/groups/${selectedGroup}/members/${memberId}/${endpoint}`, { method: "PUT" });
        renderGroupInfoModal();

    } catch (e) {
        alert(e.message || "Action failed.");
    }

}

async function removeMember(memberId) {

    if (!confirm("Remove this member from the group?")) return;

    try {

        currentGroupDetail = await groupApi(`/api/groups/${selectedGroup}/members/${memberId}`, { method: "DELETE" });
        renderGroupInfoModal();

    } catch (e) {
        alert(e.message || "Action failed.");
    }

}

saveGroupInfoBtn.onclick = async function () {

    try {

        const newName = groupInfoNameInput.value.trim();
        const newDesc = groupInfoDescInput.value.trim();

        if (newName && newName !== currentGroupDetail.name) {
            currentGroupDetail = await groupApi(`/api/groups/${selectedGroup}/rename`, {
                method: "PUT",
                body: JSON.stringify({ name: newName })
            });
        }

        if (newDesc !== (currentGroupDetail.description || "")) {
            currentGroupDetail = await groupApi(`/api/groups/${selectedGroup}/description`, {
                method: "PUT",
                body: JSON.stringify({ description: newDesc })
            });
        }

        groupChatName.innerText = currentGroupDetail.name;
        loadGroups();
        alert("Group updated.");

    } catch (e) {
        alert(e.message || "Could not update the group.");
    }

};

groupInfoAvatar.onclick = function () {
    if (currentGroupDetail && currentGroupDetail.youAreAdmin) {
        groupInfoImageInput.click();
    }
};

groupInfoImageInput.onchange = async function () {

    const file = groupInfoImageInput.files[0];
    if (!file) return;

    const formData = new FormData();
    formData.append("file", file);

    try {

        const res = await fetch(`/api/groups/${selectedGroup}/image`, { method: "POST", body: formData });
        currentGroupDetail = await res.json();
        groupInfoAvatar.src = currentGroupDetail.groupImage;
        groupChatAvatar.src = currentGroupDetail.groupImage;
        loadGroups();

    } catch (e) {
        alert("Could not update group photo.");
    }

    groupInfoImageInput.value = "";

};

openAddMembersBtn.onclick = function () {

    addMembersSelection.clear();
    addMembersPicker.innerHTML = "";

    const existingIds = new Set(currentGroupDetail.members.map(m => m.userId));

    allContacts().filter(c => !existingIds.has(c.id)).forEach(contact => {

        const row = document.createElement("div");
        row.className = "member-picker-row";
        row.innerHTML = `<input type="checkbox"><img src="${contact.image}"><span>${escapeHtml(contact.name)}</span>`;

        const checkbox = row.querySelector("input");

        row.onclick = function (e) {
            if (e.target !== checkbox) checkbox.checked = !checkbox.checked;
            if (checkbox.checked) addMembersSelection.add(contact.id);
            else addMembersSelection.delete(contact.id);
        };

        addMembersPicker.appendChild(row);

    });

    if (!addMembersPicker.children.length) {
        addMembersPicker.innerHTML = `<div class="group-empty-hint">Everyone is already in this group.</div>`;
    }

    groupInfoMainView.style.display = "none";
    groupInfoAddMembersView.style.display = "";

};

cancelAddMembersBtn.onclick = function () {
    groupInfoMainView.style.display = "";
    groupInfoAddMembersView.style.display = "none";
};

confirmAddMembersBtn.onclick = async function () {

    if (addMembersSelection.size === 0) { alert("Select at least one person."); return; }

    try {

        currentGroupDetail = await groupApi(`/api/groups/${selectedGroup}/members`, {
            method: "POST",
            body: JSON.stringify({ memberIds: Array.from(addMembersSelection) })
        });

        renderGroupInfoModal();
        loadGroups();
        groupInfoMainView.style.display = "";
        groupInfoAddMembersView.style.display = "none";

    } catch (e) {
        alert(e.message || "Could not add members.");
    }

};

leaveGroupBtn.onclick = async function () {

    if (!confirm("Leave this group?")) return;

    try {

        await groupApi(`/api/groups/${selectedGroup}/leave`, { method: "POST" });
        closeModal(groupInfoModalBackdrop);
        showOneToOnePanel();
        loadGroups();

    } catch (e) {
        alert(e.message || "Could not leave the group.");
    }

};

deleteGroupBtn.onclick = async function () {

    if (!confirm("Delete this group for everyone? This cannot be undone.")) return;

    try {

        await groupApi(`/api/groups/${selectedGroup}`, { method: "DELETE" });
        closeModal(groupInfoModalBackdrop);
        showOneToOnePanel();
        loadGroups();

    } catch (e) {
        alert(e.message || "Could not delete the group.");
    }

};

// ============================================================================
// SETTINGS SYNC (theme / wallpaper / font size)
// dashboard.js's darkToggle keeps working exactly as before via localStorage;
// this only adds a second, non-replacing listener that also persists the
// choice server-side so it follows the user to another device/browser.
// ============================================================================

const WALLPAPER_CLASS_PREFIX = "wallpaper-";

function applyWallpaperClass(wallpaperKey) {

    document.body.classList.forEach(cls => {
        if (cls.startsWith(WALLPAPER_CLASS_PREFIX)) document.body.classList.remove(cls);
    });

    if (wallpaperKey && wallpaperKey !== "default") {
        document.body.classList.add(WALLPAPER_CLASS_PREFIX + wallpaperKey);
    }

}

function applyFontSizeClass(fontSize) {

    document.body.classList.remove("font-small", "font-medium", "font-large");
    document.body.classList.add("font-" + (fontSize || "medium"));

}

async function applySavedSettings() {

    try {

        const settings = await groupApi("/api/settings");

        // Only force dark mode ON if the server says dark and localStorage
        // hasn't already been set this session (avoids fighting the user's
        // last-second toggle on this device).
        if (localStorage.getItem("chatconnect-dark") === null) {

            if (settings.theme === "dark") {
                document.body.classList.add("dark");
                localStorage.setItem("chatconnect-dark", "true");
            } else if (settings.theme === "light") {
                document.body.classList.remove("dark");
                localStorage.setItem("chatconnect-dark", "false");
            }

        }

        applyWallpaperClass(settings.wallpaper);
        applyFontSizeClass(settings.fontSize);

    } catch (e) {
        // settings endpoint not reachable - keep whatever localStorage already set
    }

}

applySavedSettings();

darkToggle.addEventListener("click", function () {

    const theme = document.body.classList.contains("dark") ? "dark" : "light";

    groupApi("/api/settings", {
        method: "PUT",
        body: JSON.stringify({ theme: theme })
    }).catch(() => {});

});

// ============================================================================
// RIGHT PANEL: MEDIA / FILES / LINKS
// dashboard.js already toggles which .rp-tabs button has the "active" class
// and fills rpAvatar/rpName/rpSub for 1-1 friends; this section adds the
// actual data-fetching + rendering (for both 1-1 and group conversations)
// without touching any of that existing wiring.
// ============================================================================

const rpContentEl = document.getElementById("rpContent");
const rpAvatarEl = document.getElementById("rpAvatar");
const rpNameEl = document.getElementById("rpName");
const rpSubEl = document.getElementById("rpSub");

let activeRightPanelTab = "media";
let rightPanelCache = null; // { media, files, links } for whichever conversation is open

function currentConversationKind() {

    if (selectedGroup) return "group";
    if (typeof selectedFriend !== "undefined" && selectedFriend) return "direct";
    return null;

}

async function fetchRightPanelData() {

    const kind = currentConversationKind();

    if (kind === "group") {
        return groupApi(`/api/media/group/${selectedGroup}`);
    }

    if (kind === "direct") {
        return groupApi(`/api/media/direct/${selectedFriend}`);
    }

    return null;

}

function rpEmptyState(message) {
    return `<div class="rp-empty"><i class="fa-regular fa-images"></i><span>${message}</span></div>`;
}

function refreshRightPanelIfOpen() {
    const panel = document.getElementById("rightPanel");
    if (panel && panel.classList.contains("open")) {
        loadRightPanelData();
    }
}

function fileIconFor(fileType) {

    if (!fileType) return "fa-file";
    if (fileType.startsWith("audio/")) return "fa-file-audio";
    if (fileType.includes("pdf")) return "fa-file-pdf";
    if (fileType.includes("word") || fileType.includes("document")) return "fa-file-word";
    if (fileType.includes("sheet") || fileType.includes("excel")) return "fa-file-excel";
    if (fileType.includes("zip") || fileType.includes("compressed")) return "fa-file-zipper";
    return "fa-file";

}

function renderRightPanelTab() {

    if (!rightPanelCache) {
        rpContentEl.innerHTML = rpEmptyState("Shared photos, files and links from this conversation will show up here.");
        return;
    }

    if (activeRightPanelTab === "media") {

        const media = rightPanelCache.media || [];

        if (!media.length) {
            rpContentEl.innerHTML = rpEmptyState("No shared photos or videos yet.");
            return;
        }

        rpContentEl.innerHTML = `<div class="rp-media-grid">${media.map(item => {
            const isVideo = item.fileType && item.fileType.startsWith("video/");
            const inner = isVideo
                    ? `<video src="${item.url}" muted></video>`
                    : `<img src="${item.url}" alt="shared media">`;
            return `<div class="rp-media-thumb"><a href="${item.url}" target="_blank">${inner}</a><a href="${item.url}" download="${escapeHtml(item.fileName || 'file')}" class="rp-media-download" title="Download"><i class="fa-solid fa-download"></i></a></div>`;
        }).join("")}</div>`;

    } else if (activeRightPanelTab === "files") {

        const files = rightPanelCache.files || [];

        if (!files.length) {
            rpContentEl.innerHTML = rpEmptyState("No shared documents yet.");
            return;
        }

        rpContentEl.innerHTML = files.map(item => `
            <a href="${item.url}" target="_blank" download class="rp-file-row">
                <div class="rp-file-icon"><i class="fa-solid ${fileIconFor(item.fileType)}"></i></div>
                <div class="rp-file-meta">
                    <div class="rp-file-name">${escapeHtml(item.fileName || "File")}</div>
                    <div class="rp-file-sub">${escapeHtml(item.senderName)} - ${item.sentAt}</div>
                </div>
            </a>
        `).join("");

    } else if (activeRightPanelTab === "links") {

        const links = rightPanelCache.links || [];

        if (!links.length) {
            rpContentEl.innerHTML = rpEmptyState("No shared links yet.");
            return;
        }

        rpContentEl.innerHTML = links.map(item => `
            <a href="${item.url}" target="_blank" class="rp-link-row">
                <div class="rp-file-icon"><i class="fa-solid fa-link"></i></div>
                <div class="rp-file-meta">
                    <div class="rp-file-name">${escapeHtml(item.url)}</div>
                    <div class="rp-link-text">${escapeHtml(item.senderName)} - ${item.sentAt}</div>
                </div>
            </a>
        `).join("");

    }

}

async function loadRightPanelData() {

    rpContentEl.innerHTML = `<div class="rp-empty"><i class="fa-solid fa-spinner fa-spin"></i><span>Loading...</span></div>`;

    try {
        rightPanelCache = await fetchRightPanelData();
    } catch (e) {
        rightPanelCache = null;
    }

    renderRightPanelTab();

}

document.querySelectorAll(".rp-tabs button").forEach(tabBtn => {
    tabBtn.addEventListener("click", function () {
        activeRightPanelTab = tabBtn.dataset.tab;

        document.querySelectorAll(".rp-tabs button").forEach(b => b.classList.remove("active"));
        tabBtn.classList.add("active");

        renderRightPanelTab();
    });
});

// Whenever the right panel is opened (info button, either chat type), make
// sure it has fresh data for whichever conversation is currently open.
const rpTriggerButtons = [
    document.getElementById("infoToggle"),
    document.getElementById("infoToggleMobile"),
    document.getElementById("chatHeaderProfile")
].filter(Boolean);

rpTriggerButtons.forEach(btn => {
    btn.addEventListener("click", function () {
        if (document.getElementById("rightPanel").classList.contains("open")) {
            loadRightPanelData();
            refreshBlockButtonState();
        }
    });
});

// group open -> keep the right panel's header + data in sync, mirroring
// what dashboard.js already does for 1-1 friends
const originalOpenGroup = openGroup;

openGroup = async function (groupId) {

    await originalOpenGroup(groupId);

    if (currentGroupDetail) {
        rpAvatarEl.src = currentGroupDetail.groupImage;
        rpNameEl.innerText = currentGroupDetail.name;
        rpSubEl.innerText = currentGroupDetail.members.length + " members";
    }

    rpActionsEl.style.display = "none"; // block/report is 1-1 only in this phase

    if (document.getElementById("rightPanel").classList.contains("open")) {
        loadRightPanelData();
    }

};

// ============================================================================
// RIGHT PANEL: BLOCK / REPORT (1-1 conversations only)
// ============================================================================

const rpActionsEl = document.getElementById("rpActions");
const rpBlockBtn = document.getElementById("rpBlockBtn");
const rpReportBtn = document.getElementById("rpReportBtn");

async function refreshBlockButtonState() {

    if (currentConversationKind() !== "direct") {
        rpActionsEl.style.display = "none";
        return;
    }

    rpActionsEl.style.display = "flex";

    try {

        const blocked = await settingsApiForGroupChat(`/api/users/${selectedFriend}/blocked-status`);

        rpBlockBtn.classList.toggle("blocked", blocked);
        rpBlockBtn.innerHTML = blocked
                ? `<i class="fa-solid fa-circle-check"></i> Unblock`
                : `<i class="fa-solid fa-ban"></i> Block`;

    } catch (e) {
        // leave button in its default state if the check fails
    }

}

function settingsApiForGroupChat(url, options) {
    return groupApi(url, options); // same fetch helper, reused for clarity at call sites
}

rpBlockBtn.onclick = async function () {

    if (currentConversationKind() !== "direct") return;

    const isCurrentlyBlocked = rpBlockBtn.classList.contains("blocked");

    if (!isCurrentlyBlocked && !confirm("Block this contact? They won't be able to message you anymore.")) {
        return;
    }

    try {

        await groupApi(`/api/users/${selectedFriend}/block`, { method: isCurrentlyBlocked ? "DELETE" : "POST" });
        refreshBlockButtonState();

    } catch (e) {
        alert(e.message || "Could not update block status.");
    }

};

rpReportBtn.onclick = async function () {

    if (currentConversationKind() !== "direct") return;

    const reason = prompt("What's happening? (optional)");

    if (reason === null) return; // cancelled

    try {

        await groupApi(`/api/users/${selectedFriend}/report?reason=${encodeURIComponent(reason)}`, { method: "POST" });
        alert("Thanks - we've received your report.");

    } catch (e) {
        alert(e.message || "Could not submit the report.");
    }

};
