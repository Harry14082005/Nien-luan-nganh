import { scorePoll, POLL_THRESHOLD } from "./pollDetector.js";
import { detectPollFromConversation } from "./conversation.js";
import {
  scoreReminder,
  REMINDER_THRESHOLD,
  detectReminderClustersFromConversation,
} from "./reminderDetector.js";

function isEligibleForPollButton(m, o = {}) {
  const { now = Date.now(), maxAgeMs = 36e5, usedAsPollSource } = o;
  return m.type === "TEXT" && !m.revoked && now - m.createdAt <= maxAgeMs && !usedAsPollSource?.has(m.id);
}

function isEligibleForReminderButton(m, o = {}) {
  const { now = Date.now(), maxAgeMs = 30 * 24 * 36e5, usedAsReminderSource } = o;
  const isText = (m.type || 'TEXT') === 'TEXT';
  const notRevoked = !m.revoked;
  const notUsed = !usedAsReminderSource?.has(m.id);
  const ts = typeof m.createdAt === 'number' ? m.createdAt : (m.createdAt ? new Date(m.createdAt).getTime() : now);
  const timeValid = Number.isNaN(ts) ? true : (now - ts <= maxAgeMs);
  return isText && notRevoked && notUsed && timeValid;
}

/**
 * Phân định rõ ràng giữa ý định Bình chọn (POLL) và Lịch hẹn (REMINDER),
 * xử lý triệt để xung đột intent và tránh hiển thị chồng chéo hai nút trên cùng một tin nhắn.
 */
function resolveMessageAiIntents({
  msg,
  isGroupRoom = false,
  usedAsPollSourceSet = null,
  usedAsReminderSourceSet = null,
  pollClusterAnchorIds = null,
  pollCoveredIds = null,
  reminderClusterAnchorIds = null,
  reminderCoveredIds = null,
}) {
  if (!msg || !msg.messageId || !msg.content || msg.isRevoked) {
    return { showPoll: false, showReminder: false };
  }

  const msgId = String(msg.messageId);
  const text = msg.content.trim();
  if (text.length === 0) {
    return { showPoll: false, showReminder: false };
  }

  // 1. Kiểm tra điều kiện hợp lệ chung
  const pollEligible =
    isGroupRoom &&
    isEligibleForPollButton(
      {
        type: msg.messageType,
        revoked: Boolean(msg.isRevoked),
        createdAt: msg.createdAt ? new Date(msg.createdAt).getTime() : Date.now(),
        id: msgId,
      },
      { usedAsPollSource: usedAsPollSourceSet }
    );

  const reminderEligible = isEligibleForReminderButton(
    {
      type: msg.messageType,
      revoked: Boolean(msg.isRevoked),
      createdAt: msg.createdAt ? new Date(msg.createdAt).getTime() : Date.now(),
      id: msgId,
    },
    { usedAsReminderSource: usedAsReminderSourceSet }
  );

  if (!pollEligible && !reminderEligible) {
    return { showPoll: false, showReminder: false };
  }

  // 2. Kiểm tra ý định Bình chọn (POLL)
  let candidatePoll = false;
  let pollResult = null;

  if (pollEligible) {
    if (pollClusterAnchorIds?.has(msgId)) {
      candidatePoll = true;
    } else if (pollCoveredIds?.has(msgId)) {
      // Tin nhắn phụ nằm trong cụm poll đã có anchor -> không bật lặp lại
      candidatePoll = false;
    } else {
      pollResult = scorePoll(text);
      candidatePoll = pollResult.shouldSuggest;
    }
  }

  // 3. Kiểm tra ý định Lịch hẹn (REMINDER)
  let candidateReminder = false;
  let reminderResult = null;

  if (reminderEligible) {
    if (reminderClusterAnchorIds?.has(msgId)) {
      candidateReminder = true;
    } else if (reminderCoveredIds?.has(msgId)) {
      // Tin nhắn phụ nằm trong cụm lịch hẹn đã có anchor -> không bật lặp lại
      candidateReminder = false;
    } else {
      reminderResult = scoreReminder(text);
      candidateReminder = reminderResult.shouldSuggest;
    }
  }

  // 4. Phân xử xung đột intent khi cả 2 cùng muốn hiển thị trên 1 tin nhắn
  if (candidatePoll && candidateReminder) {
    if (!pollResult) pollResult = scorePoll(text);
    if (!reminderResult) reminderResult = scoreReminder(text);

    const isAorB = pollResult.reasons.includes("A-or-B");
    const isStrongPoll = pollResult.reasons.includes("strong");

    // Nếu tin nhắn mang tính lựa chọn / thăm dò phương án đối lập (như "A hay B", "A hoặc B") hoặc từ khóa mạnh của Poll
    if (isAorB || isStrongPoll) {
      candidateReminder = false; // Ưu tiên Bình chọn
    } else if (reminderResult.score >= 3) {
      // Nếu có mốc thời gian rõ ràng kết hợp hành động cụ thể (chỉ kèm câu hỏi ý kiến nhẹ như "thế nào?", "được không?")
      candidatePoll = false; // Ưu tiên Lịch hẹn
    } else {
      candidateReminder = false; // Mặc định ưu tiên Poll cho dạng câu hỏi
    }
  }

  return {
    showPoll: candidatePoll,
    showReminder: candidateReminder,
  };
}

export {
  POLL_THRESHOLD,
  detectPollFromConversation,
  isEligibleForPollButton,
  scorePoll,
  REMINDER_THRESHOLD,
  scoreReminder,
  isEligibleForReminderButton,
  detectReminderClustersFromConversation,
  resolveMessageAiIntents
};
