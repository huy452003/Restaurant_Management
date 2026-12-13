import { notifyJwtExpired } from "@/lib/auth/jwt-expired";
import { acceptLanguageHeader, getStoredAppLocale } from "@/lib/locale";
import type { ApiResponse } from "./types";

const API_BASE = "/api/proxy";

export class ApiError extends Error {
  status: number;
  body: unknown;
  constructor(message: string, status: number, body?: unknown) {
    super(message);
    this.name = "ApiError";
    this.status = status;
    this.body = body;
  }
}

function getStoredToken(): string | null {
  if (typeof window === "undefined") return null;
  return window.localStorage.getItem("accessToken");
}

function pickStr(obj: Record<string, unknown>, key: string): string {
  const v = obj[key];
  return typeof v === "string" ? v.trim() : "";
}

const ERRORS_SKIP_KEYS = new Set([
  "notFoundItems",
  "conflictItems",
  "invalidFieldRefs",
  "invalidReferences",
  "Summary",
  "summary",
]);

/** Khóa trong `errors` mà giá trị string thường là tiếng Anh từ exception, không phải bản dịch theo Accept-Language. */
const ERRORS_SUMMARY_STRING_KEYS = new Set([
  "Error",
  "error",
  "Required",
  "required",
  "detailMessage",
  "detail",
]);

/** Khóa chứa message kỹ thuật (SQL, tên cột) — không hiển thị cho người dùng. */
const ERRORS_TECHNICAL_KEYS = new Set([
  "detailMessage",
  "detail",
  "duplicateField",
  "duplicateValue",
  "Summary",
  "summary",
]);

/** Nhãn tiếng Việt cho field backend trả về trong `errors` / `conflictItems`. */
const FIELD_LABELS: Record<string, string> = {
  id: "Mã",
  username: "Tên đăng nhập",
  password: "Mật khẩu",
  oldPassword: "Mật khẩu cũ",
  newPassword: "Mật khẩu mới",
  confirmNewPassword: "Xác nhận mật khẩu mới",
  fullname: "Họ và tên",
  email: "Email",
  phone: "Số điện thoại",
  gender: "Giới tính",
  birth: "Ngày sinh",
  address: "Địa chỉ",
  role: "Vai trò",
  userStatus: "Trạng thái người dùng",
  name: "Tên",
  description: "Mô tả",
  image: "Ảnh",
  price: "Giá",
  categoryName: "Danh mục",
  categoryStatus: "Trạng thái danh mục",
  menuItemStatus: "Trạng thái món",
  tableNumber: "Mã bàn",
  tableId: "Mã bàn",
  capacity: "Sức chứa",
  tableStatus: "Trạng thái bàn",
  location: "Vị trí",
  orderNumber: "Số đơn hàng",
  orderStatus: "Trạng thái đơn hàng",
  orderType: "Loại đơn hàng",
  waiterId: "Mã nhân viên",
  menuItemId: "Mã món ăn",
  menuItemName: "Tên món ăn",
  quantity: "Số lượng",
  unitPrice: "Đơn giá",
  subTotal: "Tạm tính",
  tax: "Thuế",
  discount: "Giảm giá",
  totalAmount: "Tổng tiền",
  notes: "Ghi chú",
  specialInstructions: "Hướng dẫn đặc biệt",
  specialRequest: "Yêu cầu đặc biệt",
  paymentMethod: "Phương thức thanh toán",
  paymentStatus: "Trạng thái thanh toán",
  amount: "Số tiền",
  cashierId: "Mã thu ngân",
  orderId: "Mã đơn hàng",
  reservationDate: "Ngày đặt bàn",
  reservationTime: "Khung giờ đặt bàn",
  reservationStatus: "Trạng thái đặt bàn",
  numberOfGuests: "Số lượng khách",
  customerName: "Tên khách hàng",
  customerPhone: "Số điện thoại khách",
  customerEmail: "Email khách hàng",
  employeeId: "Mã nhân viên",
  shiftDate: "Ngày làm việc",
  startTime: "Giờ bắt đầu",
  endTime: "Giờ kết thúc",
  shiftStatus: "Trạng thái ca",
};

function fieldLabel(field: string): string {
  return FIELD_LABELS[field] ?? field;
}

/** Chuỗi lỗi kỹ thuật từ DB/JPA (SQL, constraint, stack message) — không đưa ra UI. */
function isTechnicalMessage(msg: string): boolean {
  const m = msg.toLowerCase();
  return (
    m.includes("could not execute statement") ||
    m.includes("insert into") ||
    m.includes("update ") ||
    m.includes("delete from") ||
    m.includes("constraint") ||
    m.includes("violates") ||
    m.includes("duplicate key") ||
    m.includes("sql [") ||
    m.includes("detail: key") ||
    m.includes("exception")
  );
}

function errorsHasFieldLikeStringMessages(e: Record<string, unknown>): boolean {
  for (const [k, v] of Object.entries(e)) {
    if (ERRORS_SKIP_KEYS.has(k)) continue;
    if (ERRORS_SUMMARY_STRING_KEYS.has(k)) continue;
    if (ERRORS_TECHNICAL_KEYS.has(k)) continue;
    if (typeof v === "string" && v.trim()) return true;
  }
  return false;
}

/** `conflictItems: [{ field, value, message }]` → nhãn field (ưu tiên bản dịch, bỏ message SQL). */
function formatConflictItems(value: unknown): string[] {
  if (!Array.isArray(value)) return [];
  const out: string[] = [];
  for (const item of value) {
    if (typeof item !== "object" || item === null) {
      if (String(item).trim()) out.push(String(item));
      continue;
    }
    const o = item as Record<string, unknown>;
    const field = typeof o.field === "string" ? o.field.trim() : "";
    const msg = typeof o.message === "string" ? o.message.trim() : "";
    if (field && msg && !isTechnicalMessage(msg)) out.push(`${fieldLabel(field)}: ${msg}`);
    else if (field && FIELD_LABELS[field]) out.push(FIELD_LABELS[field]);
    else if (msg && !isTechnicalMessage(msg)) out.push(msg);
  }
  return out;
}

function formatNotFoundItems(value: unknown): string[] {
  if (!Array.isArray(value)) return [];
  return value
    .filter((v) => v !== null && v !== undefined && String(v).trim())
    .map((v) => (typeof v === "object" ? JSON.stringify(v) : String(v)));
}

function formatInvalidReferences(value: unknown): string[] {
  if (!Array.isArray(value)) return [];
  const out: string[] = [];
  for (const item of value) {
    if (typeof item !== "object" || item === null) continue;
    const o = item as Record<string, unknown>;
    const field = typeof o.field === "string" ? o.field.trim() : "";
    const msg = typeof o.message === "string" ? o.message.trim() : "";
    if (field && msg) out.push(`${fieldLabel(field)}: ${msg}`);
    else if (field) out.push(fieldLabel(field));
  }
  return out;
}

/** Ghép summary backend (đã dịch theo Accept-Language) với chi tiết có cấu trúc. */
function withDetails(summary: string, details: string[]): string {
  const uniq = [...new Set(details.filter(Boolean))];
  if (uniq.length === 0) return summary;
  const list = uniq.slice(0, 8).join(", ");
  return summary ? `${summary} (${list})` : list;
}

/**
 * Lấy nội dung lỗi hiển thị cho người dùng.
 *
 * - Map validation (field → message): ghép từ `errors`.
 * - Forbidden / NotFound / …: backend đặt bản dịch ở `message` (theo Accept-Language); `errors.Error` / `detailMessage`
 *   thường là tiếng Anh từ `getMessage()` — ưu tiên `message` khi không có lỗi theo field.
 */
export function parseApiErrorMessage(json: unknown, statusText: string): string {
  if (typeof json !== "object" || json === null) return statusText;
  const o = json as Record<string, unknown>;

  // Phản hồi lỗi Spring chuẩn (không bọc Response)
  if (typeof o.status === "number" && typeof o.message === "string" && o.message.trim()) {
    const m = o.message.trim();
    if (m && !("modelName" in o)) return m;
  }

  const summary = typeof o.message === "string" ? o.message.trim() : "";

  const errs = o.errors;
  if (errs && typeof errs === "object" && errs !== null) {
    const e = errs as Record<string, unknown>;

    if (errorsHasFieldLikeStringMessages(e)) {
      const parts: string[] = [];
      for (const [k, v] of Object.entries(e)) {
        if (ERRORS_SKIP_KEYS.has(k)) continue;
        if (ERRORS_SUMMARY_STRING_KEYS.has(k)) continue;
        if (ERRORS_TECHNICAL_KEYS.has(k)) continue;
        if (typeof v === "string" && v.trim()) parts.push(`${fieldLabel(k)}: ${v.trim()}`);
      }
      if (parts.length) return withDetails(summary, parts);
    }

    const structured = [
      ...formatConflictItems(e.conflictItems),
      ...formatInvalidReferences(e.invalidReferences),
      ...formatNotFoundItems(e.notFoundItems),
    ];
    if (structured.length) return withDetails(summary, structured);

    if (summary) return summary;

    const primary =
      pickStr(e, "Error") || pickStr(e, "error") || pickStr(e, "detailMessage") || pickStr(e, "detail");

    const req = pickStr(e, "Required") || pickStr(e, "required");
    if (primary && !isTechnicalMessage(primary)) return req ? `${primary} — ${req}` : primary;
    if (summary) return summary;
  }

  if (summary) return summary;
  return statusText;
}

export async function apiFetch<T>(
  path: string,
  options: RequestInit & { auth?: boolean } = {},
): Promise<ApiResponse<T>> {
  const { auth = true, headers: initHeaders, ...rest } = options;
  const headers = new Headers(initHeaders);
  if (!headers.has("Content-Type") && rest.body && !(rest.body instanceof FormData)) {
    headers.set("Content-Type", "application/json");
  }
  if (!headers.has("Accept-Language")) {
    headers.set("Accept-Language", acceptLanguageHeader(getStoredAppLocale()));
  }
  if (auth) {
    const token = getStoredToken();
    if (token) headers.set("Authorization", `Bearer ${token}`);
  }

  const res = await fetch(`${API_BASE}${path.startsWith("/") ? path : `/${path}`}`, {
    ...rest,
    headers,
  });

  const text = await res.text();
  let json: unknown = null;
  try {
    json = text ? JSON.parse(text) : null;
  } catch {
    throw new ApiError("Phản hồi không phải JSON", res.status, text);
  }

  if (!res.ok) {
    if (res.status === 401 && auth) {
      notifyJwtExpired();
    }
    const msg = parseApiErrorMessage(json, res.statusText);
    throw new ApiError(msg || "Lỗi mạng", res.status, json);
  }

  return json as ApiResponse<T>;
}

/** Dùng khi API backend có `@PageableDefault(..., direction = DESC)` — không gắn global vào mọi request. */
export const PAGE_SORT_ID_DESC = "id,desc";

/** Thông báo thành công: ưu tiên `message` do backend trả (đã dịch theo Accept-Language). */
export function apiSuccessMessage(res: { message?: string | null } | null | undefined, fallback: string): string {
  const m = res?.message?.trim();
  return m ? m : fallback;
}

export function buildPageParams(
  page: number,
  size: number,
  extra?: Record<string, string | number | boolean | undefined | null>,
): string {
  const p = new URLSearchParams();
  p.set("page", String(page));
  p.set("size", String(size));
  if (extra) {
    for (const [k, v] of Object.entries(extra)) {
      if (v !== undefined && v !== null && v !== "") p.set(k, String(v));
    }
  }
  return p.toString();
}
