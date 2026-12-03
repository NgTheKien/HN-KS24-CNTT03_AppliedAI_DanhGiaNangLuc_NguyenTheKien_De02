package vn.rikkei.libra.loan;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface LoanRepository extends JpaRepository<Loan, Long> {

    List<Loan> findByReaderEmailOrderByDueDateAscIdAsc(String readerEmail);

    /** Lượt mượn của một bạn đọc (email không phân biệt hoa thường), kèm sách (tránh N+1), sắp dueDate rồi id. */
    @Query("select l from Loan l join fetch l.book where lower(l.readerEmail) = lower(:email) "
            + "order by l.dueDate asc, l.id asc")
    List<Loan> findReaderLoans(@Param("email") String email);
}
