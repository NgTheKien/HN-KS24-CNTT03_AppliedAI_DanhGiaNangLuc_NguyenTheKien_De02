package vn.rikkei.libra.reader;

import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/readers")
public class ReaderController {

    private final ReaderService readerService;

    public ReaderController(ReaderService readerService) {
        this.readerService = readerService;
    }

    /** GET /api/readers/{email}/loans?status=  ({email:.+} để không mất phần sau dấu chấm của email). */
    @GetMapping("/{email:.+}/loans")
    public List<ReaderLoanResponse> loans(@PathVariable String email,
                                          @RequestParam(required = false) String status) {
        return readerService.loansOf(email, status);
    }
}
