package IntegrationTests;

import dk.kea.library.LibraryApplication;
import dk.kea.library.model.Loan;
import dk.kea.library.model.User;
import dk.kea.library.repository.LoanRepository;
import dk.kea.library.repository.UserRepository;
import dk.kea.library.service.LoanService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

// Every test creates its own users and loans. @Transactional rolls everything back
// after each test, so the tests are independent and can run in any order.
@SpringBootTest(classes = LibraryApplication.class)
@Import(Postgresconfig.class)
@Transactional
class LoanServiceIntegrationTests {
    @Autowired
    private LoanService loanService;
    @Autowired
    private LoanRepository loans;
    @Autowired
    private UserRepository users;

    private User user;

    @BeforeEach
    void setUp() {
        user = createUser("loan_it_user");
    }

    @Test
    void borrow_one_book_creates_active_loan_test() {
        // Act
        Loan result = loanService.borrow(user.getId(), "OL3372608W");
        Loan active = loans.findByWorkIdAndReturnedOnIsNull("OL3372608W").orElseThrow();

        // Assert
        assertEquals("OL3372608W", result.getWorkId());
        assertTrue(loans.findById(result.getId()).isPresent());
        assertTrue(loans.existsByWorkIdAndReturnedOnIsNull("OL3372608W"));
        assertEquals(user.getId(), active.getUser().getId());
        assertNull(active.getReturnedOn());
    }

    @Test
    void renew_loan_extends_due_date_by_14_days_test() {
        // Arrange
        Loan loan = createActiveLoan(user, "OL1000001W");
        LocalDate oldDue = loan.getDueOn();
        int oldCount = loan.getRenewCount();

        // Act
        Loan result = loanService.renew(loan.getId(), user.getId());

        // Assert
        assertEquals(oldDue.plusDays(14), result.getDueOn());
        assertEquals(oldCount + 1, result.getRenewCount());
    }

    @Test
    void return_loan_sets_returned_date_with_no_fee_test() {
        // Arrange
        Loan loan = createActiveLoan(user, "OL1000002W");

        // Act
        Loan result = loanService.returnLoan(loan.getId(), user.getId());

        // Assert
        assertEquals(LocalDate.now(), result.getReturnedOn());
        assertEquals(0, result.getFeeKr());
        assertFalse(result.isActive());
    }

    @Test
    void my_loans_returns_all_loans_for_user_test() {
        // Arrange: 3 loans for the user (2 active, 1 returned), 1 for someone else
        createActiveLoan(user, "OL1000003W");
        createActiveLoan(user, "OL1000004W");
        Loan returned = createActiveLoan(user, "OL1000005W");
        returned.setReturnedOn(LocalDate.now());
        loans.save(returned);
        createActiveLoan(createUser("loan_it_other"), "OL1000006W");

        // Act
        List<Loan> result = loanService.myLoans(user.getId());

        // Assert: returned loans are included too
        assertEquals(3, result.size());
        assertTrue(result.stream().anyMatch(loan -> !loan.isActive()));
    }

    private User createUser(String username) {
        return users.save(new User(username, "not-a-real-hash", LocalDateTime.now()));
    }

    private Loan createActiveLoan(User owner, String workId) {
        LocalDate today = LocalDate.now();
        return loans.save(new Loan(owner, workId, "Test book " + workId, today, today.plusDays(14)));
    }
}
