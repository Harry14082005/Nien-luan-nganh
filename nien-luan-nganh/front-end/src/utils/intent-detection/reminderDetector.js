// =============================================================================
// Bộ nhận diện ý định Lịch hẹn / Nhắc nhở (Reminder Intent Detection)
// Phát hiện các tin nhắn có nhắc đến mốc thời gian, ngày hẹn, sự kiện hoặc deadline
// Hỗ trợ tiếng Việt Unicode không bị lỗi ranh giới từ ASCII \b
// =============================================================================

export const REMINDER_THRESHOLD = 2;

// Ranh giới từ hỗ trợ tiếng Việt Unicode, dấu câu và dấu ngoặc
const BOUNDARY_START = String.raw`(?:^|[\s.,!?;:()\[\]"'])`;
const BOUNDARY_END = String.raw`(?:$|[\s.,!?;:()\[\]"'])`;

// 1. Biểu thức ngày / mốc thời gian tương đối (hỗ trợ có dấu, không dấu, viết tắt t2-t7/cn và thứ bằng chữ)
const DATE_REGEX = new RegExp(
  `${BOUNDARY_START}(` +
  `hôm nay|hom nay|tối nay|toi nay|chiều nay|chieu nay|sáng nay|sang nay|trưa nay|trua nay|` +
  `ngày mai|ngay mai|tối mai|toi mai|sáng mai|sang mai|chiều mai|chieu mai|mai|` +
  `ngày mốt|ngay mot|mốt|mot|` +
  `(?:sáng|sang|trưa|trua|chiều|chieu|tối|toi)?\\s*(?:thứ|thu|t)\\s*[2-7]|` +
  `(?:thứ|thu)\\s*(?:hai|ba|tư|tu|năm|nam|sáu|sau|bảy|bay)|` +
  `(?:sáng|sang|trưa|trua|chiều|chieu|tối|toi)?\\s*(?:chủ nhật|chu nhat|chủ nhựt|chu nhut|cn)|` +
  `tuần sau|tuan sau|tuần tới|tuan toi|cuối tuần|cuoi tuan|` +
  `\\d{1,2}[/-]\\d{1,2}(?:[/-]\\d{2,4})?` +
  `)${BOUNDARY_END}`,
  "i"
);

// 2. Biểu thức giờ cụ thể (giới hạn giờ 0-23h hợp lệ, phút/rưỡi và buổi trong ngày)
const TIME_REGEX = new RegExp(
  `${BOUNDARY_START}(` +
  `(?:[01]?\\d|2[0-3])\\s*(?:h|giờ|gio|am|pm)(?:\\s*[0-5]?\\d|\\s*rưỡi|\\s*ruoi)?|` +
  `(?:[01]?\\d|2[0-3]):[0-5]\\d(?::[0-5]\\d)?|` +
  `buổi sáng|buoi sang|buổi chiều|buoi chieu|buổi tối|buoi toi|buổi trưa|buoi trua` +
  `)${BOUNDARY_END}`,
  "i"
);

// Biểu thức khoảng thời gian bắt đầu - kết thúc (ví dụ: "10h tới 12h", "từ 7h sáng đến 10h tối")
const TIME_RANGE_REGEX = new RegExp(
  `${BOUNDARY_START}(?:từ|tu)?\\s*` +
  `(?:[01]?\\d|2[0-3])\\s*(?:h|giờ|gio|am|pm)?(?:\\s*[0-5]?\\d)?(?:\\s*(?:sáng|sang|chiều|chieu|tối|toi|trưa|trua))?\\s*` +
  `(?:tới|toi|đến|den|-|->)\\s*` +
  `(?:[01]?\\d|2[0-3])\\s*(?:h|giờ|gio|am|pm)(?:\\s*[0-5]?\\d)?(?:\\s*(?:sáng|sang|chiều|chieu|tối|toi|trưa|trua))?` +
  `${BOUNDARY_END}`,
  "i"
);

// 3. Từ khóa hành động / sự kiện / lịch hẹn
const ACTION_REGEX = new RegExp(
  `${BOUNDARY_START}(` +
  `họp|hop|meeting|meet|hẹn|hen|gặp|gap|tụ tập|tu tap|` +
  `deadline|hạn chót|han chot|nộp bài|nop bai|nộp báo cáo|nop bao cao|` +
  `cà phê|ca phe|cafe|coffee|trà sữa|tra sua|đi ăn|di an|ăn trưa|an trua|ăn tối|an toi|liên hoan|lien hoan|sinh nhật|sinh nhat|` +
  `phỏng vấn|phong van|thuyết trình|thuyet trinh|báo cáo|bao cao|` +
  `nhắc nhở|nhac nho|lịch hẹn|lich hen|nhớ nhắc|nho nhac|lên lịch|len lich|đặt lịch|dat lich|` +
  `call|zoom|teams|google meet|gg meet|` +
  `học bài|hoc bai|học nhóm|hoc nhom|đi học|di hoc|ôn thi|on thi|làm đồ án|lam do an|làm bài tập|lam bai tap|workshop|seminar` +
  `)${BOUNDARY_END}`,
  "i"
);

// Biểu thức nhận diện mốc thời gian quá khứ / việc đã xong để giảm báo nhầm
const PAST_PENALTY_REGEX = new RegExp(
  `${BOUNDARY_START}(hôm qua|hom qua|hôm kia|hom kia|tuần trước|tuan truoc|tháng trước|thang truoc|đã xong|da xong|xong rồi|xong roi)${BOUNDARY_END}`,
  "i"
);

// 4. Biểu thức các từ đệm / phản hồi ngắn không mang nội dung lịch hẹn
const FILLER_REGEX =
  /^(ok+|oke+|okie+|uh+|ừ+|ừm+|haha+|hihi+|hehe+|kkk+|lol|:\)+|=\)+|\+1|dạ|da|vâng|vang|dc|đc|được|duoc|chờ tí|doi ti|tí|ti|nha|nhé|nhe|á|à|ờ)(\s+(nha|nhé|bạn|ban|ơi|oi|ạ|a))?$/i;

// 5. Biểu thức phát hiện ranh giới chuyển chủ đề / mở sự kiện mới
const TOPIC_SHIFT_REGEX = new RegExp(
  `${BOUNDARY_START}(` +
  `(?:ê|e|à|a)?\\s*(?:thêm nữa|them nua|ngoài ra|ngoai ra|còn nữa|con nua|với lại|voi lai|` +
  `tiện thể|tien the|sẵn tiện|san tien|nhân tiện|nhan tien|mà nè|ma ne|à mà|a ma|` +
  `chuyện khác|chuyen khac|vụ khác|vu khac|việc khác|viec khac|chủ đề khác|chu de khac|` +
  `sang chuyện|qua chuyện|nói nghe nè|nghe nè|nói vụ này)` +
  `)${BOUNDARY_END}`,
  "i"
);

// 6. Biểu thức phát hiện tin nhắn chốt / xác nhận / kết thúc sự kiện
const CLOSING_CONFIRM_REGEX = new RegExp(
  `${BOUNDARY_START}(` +
  `(?:ok+|oke+|okay|okie|uh|ừ|da|dạ|vâng)?\\s*` +
  `(?:chốt|chot|chốt luôn|chốt đi|chốt nha|chốt nhé|chốt đơn|chốt kèo|chot keo|` +
  `thống nhất|thong nhat|thế nhé|the nhe|thế nha|the nha|vậy nha|vay nha|vậy nhé|vay nhe|` +
  `được rồi|duoc roi|xong nha|xong nhe|hẹn lúc đó|hen luc do|gặp lúc đó|gap luc do|nhất trí)` +
  `)${BOUNDARY_END}`,
  "i"
);

// 7. Biểu thức phát hiện câu hỏi lửng / thắc mắc ngược không thích hợp làm anchor
const INQUIRY_QUESTION_REGEX = new RegExp(
  `${BOUNDARY_START}(` +
  `ở đâu|o dau|quên rồi|quen roi|quên mất|quen mat|mấy giờ|may gio|khi nào|khi nao|` +
  `ai đi|ai tham gia|ủa|ua|hả|ha|thật hả|that ha|thật không|có hả|co ha|` +
  `sao dạ|sao da|sao vậy|sao vay|sao thế|sao the|chưa biết|chua biet|chưa rõ|chua ro|` +
  `trùng lịch|trung lich|bận không|ban khong|rảnh không|ranh khong|được không|duoc khong` +
  `)${BOUNDARY_END}|\\?$`,
  "i"
);

// 8. Biểu thức phát hiện địa điểm / nơi chốn bổ sung
const LOCATION_REGEX = new RegExp(
  `${BOUNDARY_START}(` +
  `(?:ở|o|tại|tai|đến|den|qua|ghé|ghe)\\s+` +
  `(?:thư viện|thu vien|phòng|phong|quán|quan|cafe|cà phê|tiệm|tiem|nhà|nha|trường|truong|` +
  `vịnh|vinh|công viên|cong vien|sân|san|khu|hạ long|ha long|hồ|ho|đà lạt|da lat|vũng tàu|vung tau)|` +
  `thư viện|thu vien|quán cà phê|quan ca phe|google meet|gg meet|zoom|teams` +
  `)${BOUNDARY_END}`,
  "i"
);

// Kiểm tra nhanh một tin nhắn đơn lẻ có chứa tín hiệu ngày, giờ hoặc hành động hay không
function hasAnyReminderSignal(text) {
  if (!text) return false;
  const padded = ` ${text.toLowerCase()} `;
  return (
    DATE_REGEX.test(padded) ||
    TIME_REGEX.test(padded) ||
    TIME_RANGE_REGEX.test(padded) ||
    ACTION_REGEX.test(padded) ||
    LOCATION_REGEX.test(padded)
  );
}

/**
 * Chấm điểm ý định nhắc nhở / lịch hẹn từ văn bản tin nhắn
 * @param {string} text Nội dung tin nhắn
 * @returns {{ type: string, shouldSuggest: boolean, score: number, reasons: string[] }}
 */
export function scoreReminder(text) {
  if (!text || typeof text !== "string") {
    return { type: "REMINDER", shouldSuggest: false, score: 0, reasons: [] };
  }

  const raw = text.trim();
  if (raw.length < 3 || raw.length > 500) {
    return { type: "REMINDER", shouldSuggest: false, score: 0, reasons: [] };
  }

  const padded = ` ${raw.toLowerCase()} `;
  let score = 0;
  const reasons = [];

  const hasDate = DATE_REGEX.test(padded);
  const hasTime = TIME_REGEX.test(padded);
  const hasTimeRange = TIME_RANGE_REGEX.test(padded);
  const hasAction = ACTION_REGEX.test(padded);
  const hasPast = PAST_PENALTY_REGEX.test(padded);

  if (hasDate) {
    score += 1;
    reasons.push("date-matched");
  }

  if (hasTime || hasTimeRange) {
    score += 1;
    reasons.push("time-matched");
  }

  // Khoảng thời gian cụ thể (ví dụ: "10h tới 12h", "từ 7h đến 10h") là tín hiệu mạnh của lịch trình
  if (hasTimeRange) {
    score += 1;
    reasons.push("time-range");
  }

  if (hasAction) {
    score += 1;
    reasons.push("action-matched");
  }

  // Kết hợp ngày + giờ hoặc ngày + hành động hoặc giờ + hành động
  if (hasDate && hasTime) {
    score += 1;
    reasons.push("datetime-combo");
  }

  if (hasAction && (hasDate || hasTime)) {
    score += 1;
    reasons.push("action-with-time");
  }

  // Trừ điểm khi câu nói mang ngữ cảnh quá khứ / đã hoàn tất
  if (hasPast) {
    score -= 2;
    reasons.push("past-tense-penalty");
  }

  return {
    type: "REMINDER",
    shouldSuggest: score >= REMINDER_THRESHOLD,
    score,
    reasons,
  };
}

/**
 * Chọn tin nhắn neo (anchor) tối ưu nhất cho cụm sự kiện:
 * 1. Ưu tiên tin nhắn chốt / xác nhận ở cuối cụm ("okay chốt đi", "chốt nha", "thống nhất vậy nha")
 * 2. Ưu tiên tin nhắn bổ sung thông tin cuối cùng trong cụm (giờ/ngày/địa điểm như "chắc tầm 7h sáng", "học tới 10h", "ở thư viện")
 *    thay vì giữ cố định ở tin mở đầu ("mai đi học bài nha")
 * 3. Ưu tiên tin nhắn mang thông tin cốt lõi nhất (hành động/sự kiện + ngày/giờ)
 * 4. Loại trừ hoàn toàn câu hỏi lửng / hỏi ngược ("okay mà ở đâu mình quên rồi", "ủa có hả")
 *
 * @param {Array<{ id: string, text: string }>} slice Danh sách tin nhắn trong cụm
 * @returns {object|null} Tin nhắn neo được chọn
 */
function selectBestReminderAnchor(slice) {
  if (!Array.isArray(slice) || slice.length === 0) return null;

  // Ưu tiên 1: Kiểm tra xem cuối cụm có tin nhắn chốt / xác nhận lịch hẹn không
  for (let k = slice.length - 1; k >= 0; k--) {
    const msg = slice[k];
    const text = msg.text.trim();
    if (FILLER_REGEX.test(text)) continue;
    // Nếu là tin chốt rõ ràng và không phải câu hỏi thăm dò/lửng
    if (CLOSING_CONFIRM_REGEX.test(text) && !INQUIRY_QUESTION_REGEX.test(text)) {
      return msg;
    }
  }

  // Ưu tiên 2: Tìm tin nhắn bổ sung mốc thời gian / địa điểm / giờ hẹn cuối cùng trong cụm
  // (ví dụ: "chắc tầm 7h sáng", "học tới 10h", "ở thư viện") thay vì giữ cố định ở tin mở đầu
  for (let k = slice.length - 1; k >= 0; k--) {
    const msg = slice[k];
    const text = msg.text.trim();
    if (FILLER_REGEX.test(text)) continue;
    // Bỏ qua câu hỏi lửng, hỏi ngược ("mấy giờ, mà ở đâu á", "ở đâu mình quên rồi", "ủa có hả") nếu không có mốc giờ cụ thể
    const padded = ` ${text.toLowerCase()} `;
    const hasTimeOrRange = TIME_REGEX.test(padded) || TIME_RANGE_REGEX.test(padded);
    const hasDateOrLocation = DATE_REGEX.test(padded) || LOCATION_REGEX.test(padded);

    if (INQUIRY_QUESTION_REGEX.test(text) && !hasTimeOrRange) {
      continue;
    }

    // Nếu tin nhắn có mốc giờ cụ thể hoặc khoảng giờ bổ sung hoặc địa điểm/ngày
    if (hasTimeOrRange || (hasDateOrLocation && !INQUIRY_QUESTION_REGEX.test(text))) {
      return msg;
    }
  }

  // Ưu tiên 3: Tìm tin nhắn mang thông tin cốt lõi nhất của sự kiện (hành động/sự kiện + ngày/giờ)
  let bestCoreMsg = null;
  let highestScore = -1;

  for (let k = slice.length - 1; k >= 0; k--) {
    const msg = slice[k];
    const text = msg.text.trim();
    if (FILLER_REGEX.test(text)) continue;
    if (INQUIRY_QUESTION_REGEX.test(text) && !hasAnyReminderSignal(text)) {
      continue;
    }

    const res = scoreReminder(text);
    if (res.score > highestScore && res.score >= 2) {
      highestScore = res.score;
      bestCoreMsg = msg;
    }
  }

  if (bestCoreMsg) {
    return bestCoreMsg;
  }

  // Ưu tiên 4: Fallback chọn tin nhắn cuối cùng có chứa tín hiệu thời gian/hành động, không phải câu hỏi lửng
  for (let k = slice.length - 1; k >= 0; k--) {
    const msg = slice[k];
    const text = msg.text.trim();
    if (FILLER_REGEX.test(text)) continue;
    if (INQUIRY_QUESTION_REGEX.test(text) && !hasAnyReminderSignal(text)) continue;
    if (hasAnyReminderSignal(text)) {
      return msg;
    }
  }

  // Ưu tiên 5: Tin nhắn không phải filler và không phải câu hỏi lửng
  for (let k = slice.length - 1; k >= 0; k--) {
    const msg = slice[k];
    const text = msg.text.trim();
    if (!FILLER_REGEX.test(text) && !INQUIRY_QUESTION_REGEX.test(text)) {
      return msg;
    }
  }

  return slice[slice.length - 1];
}

/**
 * Phát hiện cụm hội thoại nhiều tin nhắn rời rạc bàn về một lịch hẹn/sự kiện
 * Tự động gộp nội dung các tin nhắn gửi gần nhau (trong khoảng thời gian ngắn 2-3 phút) thành 1 cụm mạch lạc,
 * chọn đúng 1 tin nhắn neo (anchor) phù hợp nhất ở cuối cụm để gắn nút đề xuất,
 * và trả về danh sách coveredIds để tránh bật lặp lại nút trên các tin nhắn phụ trong cùng cụm.
 *
 * @param {Array<{ id: string, text: string, createdAt: number, type?: string, revoked?: boolean }>} msgs Danh sách tin nhắn đã chuẩn hóa
 * @returns {{ anchorIds: Set<string>, coveredIds: Set<string> }} Tập hợp các ID tin nhắn đóng vai trò neo (anchor) và các tin nhắn thuộc cụm
 */
export function detectReminderClustersFromConversation(msgs) {
  const GAP_MS = 2.5 * 60 * 1000; // Khoảng cách tối đa 2.5 phút giữa các tin nhắn liên tiếp trong cùng một mạch hội thoại
  const anchorIds = new Set();
  const coveredIds = new Set();
  if (!Array.isArray(msgs) || msgs.length < 2) return { anchorIds, coveredIds };

  const list = msgs.filter(
    (m) => (m.type || "TEXT") === "TEXT" && !m.revoked && m.text && m.text.trim().length > 0
  );
  if (list.length < 2) return { anchorIds, coveredIds };

  // 1. Phân chia danh sách tin nhắn thành các khối hội thoại tự nhiên theo thời gian và chủ đề
  const blocks = [];
  let currentBlock = [list[0]];

  for (let i = 1; i < list.length; i++) {
    const prev = list[i - 1];
    const curr = list[i];
    const diff = curr.createdAt - prev.createdAt;

    const isTopicShift = TOPIC_SHIFT_REGEX.test(curr.text);
    // Kiểm tra xem tin nhắn trước có chốt sự kiện hoặc xác nhận kết thúc không
    const isPrevClosed =
      CLOSING_CONFIRM_REGEX.test(prev.text.trim()) ||
      (FILLER_REGEX.test(prev.text.trim()) && currentBlock.some((m) => hasAnyReminderSignal(m.text)));

    // Tách khối nếu khoảng cách thời gian vượt ngưỡng, hoặc tin nhắn hiện tại có tín hiệu mở chủ đề mới rõ ràng,
    // hoặc sự kiện trước đó đã chốt/xác nhận và tin nhắn mới bắt đầu một mốc/hành động mới
    if (diff >= 0 && diff <= GAP_MS && !isTopicShift && !(isPrevClosed && hasAnyReminderSignal(curr.text))) {
      currentBlock.push(curr);
    } else {
      blocks.push(currentBlock);
      currentBlock = [curr];
    }
  }
  if (currentBlock.length > 0) {
    blocks.push(currentBlock);
  }

  // 2. Với mỗi khối, quét cửa sổ để tìm cụm mạch lạc dài nhất thỏa mãn ý định lịch hẹn
  for (const block of blocks) {
    if (block.length < 2) continue;

    let i = 0;
    while (i < block.length) {
      let bestSlice = null;
      // Cửa sổ tối đa 10 tin nhắn để bao quát đầy đủ một sự kiện bàn luận nhiều tin nhắn
      const maxLen = Math.min(block.length - i, 10);

      // Quét từ độ dài lớn nhất về độ dài nhỏ nhất (2) để ưu tiên gom cụm đầy đủ nhất
      for (let len = maxLen; len >= 2; len--) {
        const slice = block.slice(i, i + len);
        // Không kết thúc cụm tại tin nhắn đệm / phản hồi ngắn
        const lastMsg = slice[slice.length - 1];
        if (FILLER_REGEX.test(lastMsg.text.trim())) continue;

        const combinedText = slice.map((m) => m.text).join(" ");
        const res = scoreReminder(combinedText);
        if (res.shouldSuggest) {
          bestSlice = slice;
          break; // Tìm thấy cụm dài nhất hợp lệ trong khối
        }
      }

      if (bestSlice) {
        // Tinh lọc cụm: Bỏ các tin nhắn đầu thừa không mang tín hiệu lịch hẹn
        while (bestSlice.length > 2 && !hasAnyReminderSignal(bestSlice[0].text)) {
          bestSlice = bestSlice.slice(1);
        }

        // Chọn tin nhắn neo (anchor) chuẩn xác nhất cho cụm:
        // Ưu tiên tin nhắn chốt cuối cụm ("okay chốt đi", "chốt nha")
        // hoặc tin nhắn mang thông tin cốt lõi (hành động/sự kiện + ngày/giờ)
        // Loại trừ hoàn toàn câu hỏi lửng/hỏi ngược ("okay mà ở đâu mình quên rồi", "ủa có hả")
        let anchor = selectBestReminderAnchor(bestSlice);

        if (anchor && anchor.id) {
          anchorIds.add(String(anchor.id));
          bestSlice.forEach((m) => coveredIds.add(String(m.id)));
        }

        i += bestSlice.length;
      } else {
        i += 1;
      }
    }
  }

  return { anchorIds, coveredIds };
}