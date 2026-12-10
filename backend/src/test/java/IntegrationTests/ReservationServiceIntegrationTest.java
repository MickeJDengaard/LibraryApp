package IntegrationTests;

import dk.kea.library.LibraryApplication;
import dk.kea.library.model.Loan;
import dk.kea.library.model.Reservation;
import dk.kea.library.model.User;
import dk.kea.library.repository.LoanRepository;
import dk.kea.library.repository.ReservationRepository;
import dk.kea.library.repository.UserRepository;
import dk.kea.library.service.ReservationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static dk.kea.library.model.ReservationStatus.CANCELLED;
import static org.junit.jupiter.api.Assertions.*;

// Every test creates its own users, loans and reservations. @Transactional rolls everything
// back after each test, so the tests are independent and can run in any order.
@SpringBootTest(classes = LibraryApplication.class)
@Import(Postgresconfig.class)
@Transactional
class ReservationServiceIntegrationTest {

    @Autowired
    private ReservationService reservationService;
    @Autowired
    private ReservationRepository reservationRepository;
    @Autowired
    private LoanRepository loans;
    @Autowired
    private UserRepository users;

    private User lender;
    private User reserver;

    @BeforeEach
    void setUp() {
        lender = createUser("res_it_lender");
        reserver = createUser("res_it_reserver");
    }

    @Test
    void reserve_book_creates_reservation_for_today_test() {
        // Arrange: someone else must have the book on loan
        createActiveLoan(lender, "OL82563W");

        // Act
        Reservation result = reservationService.reserve(reserver.getId(), "OL82563W");

        // Assert
        assertEquals("OL82563W", result.getWorkId());
        assertEquals(LocalDate.now(), result.getCreatedAt().toLocalDate());
    }

    @Test
    void cancel_reservation_sets_status_to_cancelled_test() {
        // Arrange
        Reservation reservation = createReservation(reserver, "OL2000001W");

        // Act
        reservationService.cancel(reservation.getId(), reserver.getId());

        // Assert
        Reservation cancelled = reservationRepository.findById(reservation.getId()).orElseThrow();
        assertEquals(CANCELLED, cancelled.getStatus());
    }

    @Test
    void my_reservations_returns_all_reservations_for_user_test() {
        // Arrange: 2 active and 1 cancelled reservation for the reserver, 1 for someone else
        createReservation(reserver, "OL2000002W");
        createReservation(reserver, "OL2000003W");
        Reservation cancelled = createReservation(reserver, "OL2000005W");
        cancelled.setStatus(CANCELLED);
        reservationRepository.save(cancelled);
        createReservation(lender, "OL2000004W");

        // Act
        List<Reservation> result = reservationService.myReservations(reserver.getId());

        // Assert: the cancelled reservation is not included
        assertEquals(2, result.size());
        assertTrue(result.stream().noneMatch(reservation -> reservation.getStatus() == CANCELLED));
    }

    private User createUser(String username) {
        return users.save(new User(username, "not-a-real-hash", LocalDateTime.now()));
    }

    private Loan createActiveLoan(User owner, String workId) {
        LocalDate today = LocalDate.now();
        return loans.save(new Loan(owner, workId, "Test book " + workId, today, today.plusDays(14)));
    }

    private Reservation createReservation(User owner, String workId) {
        return reservationRepository.save(new Reservation(owner, workId, LocalDateTime.now()));
    }
}
