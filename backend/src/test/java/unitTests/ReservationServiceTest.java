package unitTests;

import dk.kea.library.exception.AlreadyReservedException;
import dk.kea.library.exception.BookNotOnLoanException;
import dk.kea.library.model.Loan;
import dk.kea.library.model.ReservationStatus;
import dk.kea.library.model.User;
import dk.kea.library.repository.LoanRepository;
import dk.kea.library.repository.ReservationRepository;
import dk.kea.library.repository.UserRepository;
import dk.kea.library.service.ReservationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
public class ReservationServiceTest {

        @Mock
        ReservationRepository reservations;
        @Mock
        LoanRepository loans;
        @Mock
        UserRepository users;
        @Mock
        Clock clock;

        @InjectMocks
        ReservationService reservationService;

        User me;
        User other;

        @BeforeEach
        void setUp() {
            me = new User("me", "password", LocalDateTime.now());
            me.setId(1L);
            other = new User("other", "password", LocalDateTime.now());
            other.setId(2L);
            when(users.findById(1L)).thenReturn(Optional.of(me));
        }

        private Loan loanOwnedBy(User user) {
            return new Loan(user, "OL1W", "Some title", LocalDate.of(2025, 11, 1), LocalDate.of(2025,11,15));
        }

        @Test
        void reserveThrowsBookNotOnLoanWhenNoActiveLoanTest() {
            when(loans.findByWorkIdAndReturnedOnIsNull("OL1W")).thenReturn(Optional.empty());

            assertThrows(BookNotOnLoanException.class, () -> reservationService.reserve(1L, "OL1W"));
        }

        @Test
    void reserveThrowsBookNotOnLoanWhenUserHasTheLoanTest() {
            when(loans.findByWorkIdAndReturnedOnIsNull("OL1W")).thenReturn(Optional.of(loanOwnedBy(me)));

            assertThrows(BookNotOnLoanException.class, () -> reservationService.reserve(1L, "OL1W"));
        }

    @Test
    void reserveThrowsAlreadyReservedTest() {
            when(loans.findByWorkIdAndReturnedOnIsNull("OL1W")).thenReturn(Optional.of(loanOwnedBy(other)));
            when(reservations.existsByWorkIdAndStatus("OL1W", ReservationStatus.ACTIVE)).thenReturn(true);

            assertThrows(AlreadyReservedException.class, () -> reservationService.reserve(1L, "OL1W"));
        }
    }

