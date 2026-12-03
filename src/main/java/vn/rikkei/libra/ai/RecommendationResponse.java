package vn.rikkei.libra.ai;

import java.util.List;

/** Kết quả trả cho client. title, author lấy từ CSDL; reason lấy từ mô hình. */
public record RecommendationResponse(String query, List<Item> items, String model) {

    public record Item(Long bookId, String title, String author, String reason) {
    }
}
