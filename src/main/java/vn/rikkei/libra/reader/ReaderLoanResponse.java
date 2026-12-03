package vn.rikkei.libra.reader;

import java.time.LocalDate;

/** Một lượt mượn trong danh sách của bạn đọc (Mục 4.2.2). */
public record ReaderLoanResponse(Long id, Long bookId, String bookTitle,
                                 LocalDate borrowedAt, LocalDate dueDate, LocalDate returnedAt,
                                 Integer renewCount, String status, long overdueDays, long lateFee) {
}
