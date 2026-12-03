package vn.rikkei.libra;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import vn.rikkei.libra.loan.Loan;
import vn.rikkei.libra.loan.LoanRepository;

/** Mục 4.2: gia hạn và lượt mượn của bạn đọc. Mỗi test tự tạo lượt mượn, rollback sau khi chạy. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class LoanFeatureTest {

    @Autowired MockMvc mvc;
    @Autowired LoanRepository loanRepository;

    private long borrow(long bookId, String email) throws Exception {
        String body = mvc.perform(post("/api/loans").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"bookId\":" + bookId + ",\"readerEmail\":\"" + email + "\"}"))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    /** Đặt ngày cho lượt mượn để tạo tình huống quá hạn / trả muộn / hạn hôm nay. */
    private void setDates(long loanId, LocalDate due, LocalDate returned) {
        Loan l = loanRepository.findById(loanId).orElseThrow();
        l.setDueDate(due);
        l.setReturnedAt(returned);
        loanRepository.flush();
    }

    @Test
    void giaHan_cong7Ngay_tangRenewCount_lanThu3BiChan() throws Exception {
        long id = borrow(3, "renew@example.com");
        LocalDate due = LocalDate.now().plusDays(14);

        mvc.perform(post("/api/loans/" + id + "/renew"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id))
                .andExpect(jsonPath("$.dueDate").value(due.plusDays(7).toString()))
                .andExpect(jsonPath("$.renewCount").value(1));
        mvc.perform(post("/api/loans/" + id + "/renew"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dueDate").value(due.plusDays(14).toString()))
                .andExpect(jsonPath("$.renewCount").value(2));
        mvc.perform(post("/api/loans/" + id + "/renew"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("RENEW_LIMIT"));
    }

    @Test
    void giaHan_hanTraDungHomNay_vanDuoc() throws Exception {
        long id = borrow(3, "today@example.com");
        setDates(id, LocalDate.now(), null);
        mvc.perform(post("/api/loans/" + id + "/renew"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.dueDate").value(LocalDate.now().plusDays(7).toString()));
    }

    @Test
    void giaHan_cacLoi_404_daTra_quaHan() throws Exception {
        mvc.perform(post("/api/loans/999999/renew"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("NOT_FOUND"));

        long returned = borrow(3, "ret@example.com");
        mvc.perform(post("/api/loans/" + returned + "/return")).andExpect(status().isOk());
        mvc.perform(post("/api/loans/" + returned + "/renew"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("ALREADY_RETURNED"));

        long overdue = borrow(3, "late@example.com");
        setDates(overdue, LocalDate.now().minusDays(1), null);
        mvc.perform(post("/api/loans/" + overdue + "/renew"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("OVERDUE"));
    }

    @Test
    void luotMuon_dungStatus_overdueDays_lateFee_vaThuTu() throws Exception {
        String email = "reader.x@example.com";
        LocalDate today = LocalDate.now();
        long overdue = borrow(3, email);      // quá hạn 6 ngày
        setDates(overdue, today.minusDays(6), null);
        long lateReturn = borrow(5, email);   // trả muộn 4 ngày
        setDates(lateReturn, today.minusDays(10), today.minusDays(6));
        long early = borrow(7, email);        // trả sớm
        setDates(early, today.minusDays(1), today.minusDays(3));
        long active = borrow(8, email);       // hạn hôm nay: ACTIVE

        setDates(active, today, null);

        mvc.perform(get("/api/readers/" + email + "/loans"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(4)))
                // thứ tự dueDate tăng dần: lateReturn(-10), overdue(-6), early(-1), active(0)
                .andExpect(jsonPath("$[0].id").value(lateReturn))
                .andExpect(jsonPath("$[0].status").value("RETURNED"))
                .andExpect(jsonPath("$[0].overdueDays").value(4))
                .andExpect(jsonPath("$[0].lateFee").value(20000))
                .andExpect(jsonPath("$[1].id").value(overdue))
                .andExpect(jsonPath("$[1].status").value("OVERDUE"))
                .andExpect(jsonPath("$[1].overdueDays").value(6))
                .andExpect(jsonPath("$[1].lateFee").value(30000))
                .andExpect(jsonPath("$[2].status").value("RETURNED"))
                .andExpect(jsonPath("$[2].overdueDays").value(0))
                .andExpect(jsonPath("$[2].lateFee").value(0))
                .andExpect(jsonPath("$[3].status").value("ACTIVE"))
                .andExpect(jsonPath("$[3].overdueDays").value(0))
                .andExpect(jsonPath("$[3].bookTitle").isNotEmpty());

        mvc.perform(get("/api/readers/" + email + "/loans").param("status", "OVERDUE"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(overdue));
    }

    @Test
    void luotMuon_statusLa400_banDocChuaMuonTraMangRong() throws Exception {
        mvc.perform(get("/api/readers/an.nguyen@example.com/loans").param("status", "LOST"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("BAD_REQUEST"));

        mvc.perform(get("/api/readers/khong.co.ai@example.com/loans"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));
    }
}
