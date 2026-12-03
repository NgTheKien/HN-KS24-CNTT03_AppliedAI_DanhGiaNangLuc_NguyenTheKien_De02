package vn.rikkei.libra.reader;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import vn.rikkei.libra.common.BadRequestException;
import vn.rikkei.libra.loan.Loan;
import vn.rikkei.libra.loan.LoanRepository;

@Service
@Transactional(readOnly = true)
public class ReaderService {

    public static final long FEE_PER_DAY = 5_000L;
    private static final Set<String> STATUSES = Set.of("ACTIVE", "OVERDUE", "RETURNED");

    private final LoanRepository loanRepository;

    public ReaderService(LoanRepository loanRepository) {
        this.loanRepository = loanRepository;
    }

    /** status null/rỗng: không lọc; giá trị khác ACTIVE/OVERDUE/RETURNED: 400 BAD_REQUEST. */
    public List<ReaderLoanResponse> loansOf(String email, String status) {
        String filter = null;
        if (status != null && !status.isBlank()) {
            filter = status.trim().toUpperCase();
            if (!STATUSES.contains(filter)) {
                throw new BadRequestException("status chỉ nhận ACTIVE, OVERDUE hoặc RETURNED");
            }
        }
        LocalDate today = LocalDate.now();
        String f = filter;
        return loanRepository.findReaderLoans(email.trim()).stream()
                .map(l -> toResponse(l, today))
                .filter(r -> f == null || f.equals(r.status()))
                .toList();
    }

    static ReaderLoanResponse toResponse(Loan l, LocalDate today) {
        String status;
        long overdueDays;
        if (l.getReturnedAt() != null) {
            status = "RETURNED";
            overdueDays = Math.max(0, ChronoUnit.DAYS.between(l.getDueDate(), l.getReturnedAt()));
        } else if (l.getDueDate().isBefore(today)) {
            status = "OVERDUE";
            overdueDays = ChronoUnit.DAYS.between(l.getDueDate(), today);
        } else {
            status = "ACTIVE";
            overdueDays = 0;
        }
        return new ReaderLoanResponse(l.getId(), l.getBook().getId(), l.getBook().getTitle(),
                l.getBorrowedAt(), l.getDueDate(), l.getReturnedAt(), l.getRenewCount(),
                status, overdueDays, overdueDays * FEE_PER_DAY);
    }
}
