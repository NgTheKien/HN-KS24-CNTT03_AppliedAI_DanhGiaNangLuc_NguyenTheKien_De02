package vn.rikkei.libra;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDate;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import vn.rikkei.libra.book.BookRepository;

/** Mục 4.1: chứng minh B1, B2, B3 đã sửa. @Transactional: mỗi test rollback, không ảnh hưởng nhau. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class BugFixTest {

    @Autowired MockMvc mvc;
    @Autowired BookRepository bookRepository;

    @Test
    void b1_timTheoTenSachVaTacGia_khongPhanBietHoaThuong() throws Exception {
        mvc.perform(get("/api/books").param("keyword", "holmes"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].title", Matchers.hasItem("Sherlock Holmes Toàn Tập")));

        mvc.perform(get("/api/books").param("keyword", "HAWKING"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content.length()").value(Matchers.greaterThan(0)))
                .andExpect(jsonPath("$.content[*].author", Matchers.everyItem(Matchers.containsStringIgnoringCase("hawking"))));
    }

    @Test
    void b2_hanTraBangNgayMuonCong14Ngay() throws Exception {
        LocalDate today = LocalDate.now();
        mvc.perform(post("/api/loans").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"bookId\":3,\"readerEmail\":\"test.b2@example.com\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.borrowedAt").value(today.toString()))
                .andExpect(jsonPath("$.dueDate").value(today.plusDays(14).toString()));
    }

    @Test
    void b3_traSachLamSoBanConTang1() throws Exception {
        String body = mvc.perform(post("/api/loans").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"bookId\":3,\"readerEmail\":\"test.b3@example.com\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long loanId = ((Number) com.jayway.jsonpath.JsonPath.read(body, "$.id")).longValue();

        int before = bookRepository.findById(3L).orElseThrow().getAvailableCopies();
        mvc.perform(post("/api/loans/" + loanId + "/return"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.returnedAt").value(LocalDate.now().toString()));
        int after = bookRepository.findById(3L).orElseThrow().getAvailableCopies();

        org.junit.jupiter.api.Assertions.assertEquals(before + 1, after);

        mvc.perform(post("/api/loans/" + loanId + "/return"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("ALREADY_RETURNED"));
    }
}
