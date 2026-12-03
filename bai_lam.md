# Bài làm Applied AI

Họ tên: Nguyễn Thế Kiên
Mã sinh viên:
Lớp: HN-KS24-CNTT03
Repository: https://github.com/NgTheKien/HN-KS24-CNTT03_AppliedAI_DanhGiaNangLuc_NguyenTheKien_De02
Công cụ AI đã dùng (ví dụ ChatGPT, Gemini, Claude, Copilot): Claude (trợ lý trong trình duyệt Dia)

## 1.  Nhật ký dùng AI (Mục 4.4 – tối thiểu 5 dòng, mỗi dòng đủ 4 cột)

| # | Bạn hỏi / giao việc gì cho AI | AI trả lời / sinh ra gì (tóm tắt) | Bạn giữ, sửa hay bỏ – vì sao | Bạn kiểm chứng bằng cách nào (lệnh, test, kết quả) |
|---|---|---|---|---|
| 1 | Đưa đề và mã nguồn, nhờ đọc luồng 3 API lỗi B1, B2, B3 và chỉ ra nguyên nhân | B1: query chỉ so `title`, phân biệt hoa thường; B2: `plusWeeks(14)` thay vì `plusDays(14)`; B3: `returnBook` trừ 1 thay vì cộng 1 | Giữ, sửa tối thiểu đúng 3 chỗ, không đổi chữ ký hàm | Đọc lại từng dòng trong LoanService, BookRepository; chạy `./gradlew test` |
| 2 | Nhờ viết test chứng minh B1–B3 đã hết lỗi | `BugFixTest` 3 test MockMvc, `@Transactional` để rollback | Giữ. AI ban đầu lấy id lượt mượn bằng regex trên chuỗi JSON, em đổi sang `JsonPath.read` cho chắc | `./gradlew test`: BugFixTest xanh; curl `?keyword=holmes`, `?keyword=hawking` ra sách |
| 3 | Giao Mục 4.2: API gia hạn `POST /api/loans/{id}/renew` và `GET /api/readers/{email}/loans?status=` theo đặc tả | `LoanService.renew` (kiểm tra lần lượt 404 → ALREADY_RETURNED → OVERDUE → RENEW_LIMIT), gói `reader/` tính status, overdueDays, lateFee; query `join fetch` lấy sách | Giữ. Em kiểm lại thứ tự kiểm tra theo đề và điều kiện `isBefore(today)` để hạn đúng hôm nay vẫn gia hạn được; trả sớm thì `Math.max(0, ...)` | `LoanFeatureTest` 5 test; dữ liệu mẫu: an.nguyen `?status=OVERDUE` ra lượt id 2, overdueDays 6, lateFee 30000 như đề |
| 4 |  |  |  |  |
| 5 |  |  |  |  |

## 2. Lỗi đã sửa (Mục 4.1)

| Lỗi | Nguyên nhân (tệp, dòng) | Cách sửa | Test chứng minh |
|---|---|---|---|
| B1 | `book/BookRepository.java`, `@Query search`: chỉ `b.title like ...`, không có `author`, so khớp phân biệt hoa thường | `lower(b.title) like lower(...) or lower(b.author) like lower(...)` | `BugFixTest.b1_...`; `curl "localhost:8080/api/books?keyword=hawking"` ra 2 sách |
| B2 | `loan/LoanService.java`, `borrow()`: `today.plusWeeks(LOAN_DAYS)` = 14 tuần | `today.plusDays(LOAN_DAYS)` | `BugFixTest.b2_...`: dueDate = hôm nay + 14 |
| B3 | `loan/LoanService.java`, `returnBook()`: `getAvailableCopies() - 1` | Đổi thành `+ 1` | `BugFixTest.b3_...`: số bản sau trả = trước + 1; trả lần 2 ra 409 ALREADY_RETURNED |

## 3. Tính năng AI POST /api/ai/recommendations (Mục 4.3)

### Prompt hệ thống bạn dùng (dán nguyên văn)

### Bạn xử lý thế nào khi mô hình trả sai định dạng, bịa dữ liệu, hoặc dịch vụ lỗi

### Một lần AI (trợ lý lập trình) gợi ý sai và bạn phát hiện ra
