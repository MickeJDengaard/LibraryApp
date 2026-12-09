package unitTests;

import dk.kea.library.client.OpenLibraryBook;
import dk.kea.library.client.OpenLibraryClient;
import dk.kea.library.dto.BookResponse;
import dk.kea.library.exception.*;
import dk.kea.library.model.Loan;
import dk.kea.library.model.Reservation;
import dk.kea.library.model.ReservationStatus;
import dk.kea.library.model.User;
import dk.kea.library.repository.LoanRepository;
import dk.kea.library.repository.ReservationRepository;
import dk.kea.library.repository.UserRepository;
import dk.kea.library.service.FeeCalculator;
import dk.kea.library.service.LoanService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.runner.RunWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.MockitoJUnitRunner;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class LoanServiceTest {

    @InjectMocks
    LoanService loanService;

    @Mock
    private LoanRepository loanRepository;

    @Mock
    ReservationRepository reservations;

    @Mock
    UserRepository userRepository;

    @Mock
    OpenLibraryClient openLibraryClient;

    @Mock
    FeeCalculator feeCalculator;

    @Mock
    Clock clock;

    private MockedStatic<LocalDate> mockedStatic;
    private Loan loan = new Loan();
    private Loan loan2 = new Loan();

    //private FeeCalculator feeCalculator;

    @BeforeEach
    void setUp() {

    }

    @AfterEach
    void tearDown() {
        if(mockedStatic != null) {
            mockedStatic.close();
        }
    }

    //Black box

    @ParameterizedTest
    @CsvSource({
            "2025-11-13, 2025-11-11, 50",
            "2025-11-13, 2025-11-13, 40",
            "2025-11-18, 2025-11-20, 30",
            "2025-11-18, 2025-11-13, 35",
            "2026-02-02, 2024-11-13, 230"

    })
    void owedKr(LocalDate dueDate1, LocalDate dueDate2, int expected) {
        //Arrange
        List<Loan> returnedLoans = new ArrayList<>();
        List<Loan> unreturnedLoans = new ArrayList<>();

        feeCalculator = new FeeCalculator();

        //Create loans
        loan.setDueOn(dueDate1);
        loan.setFeeKr(20);

        loan2.setDueOn(dueDate2);
        loan2.setFeeKr(10);

        //Add loans to lists
        returnedLoans.add(loan);
        returnedLoans.add(loan2);

        unreturnedLoans.add(loan);
        unreturnedLoans.add(loan2);

        when(loanRepository.findByUserIdAndReturnedOnIsNotNullAndFeePaidFalse(1L)).thenReturn(returnedLoans);
        when(loanRepository.findByUserIdAndReturnedOnIsNull(1L)).thenReturn(unreturnedLoans);


        //Mock LocalDate.now() to 2025-11-17
        Clock clock = Clock.fixed(Instant.parse("2025-11-17T10:15:30.00Z"), ZoneId.of("UTC"));
        LocalDate date = LocalDate.now(clock);
        mockedStatic = mockStatic(LocalDate.class, CALLS_REAL_METHODS);
        when(LocalDate.now()).thenReturn(date);

        //Create loanService
        LoanService loanService = new LoanService(loanRepository, feeCalculator, clock);

        //Act
        int result = loanService.owedKr(1L);

        //Assert
        assertEquals(expected, result);

    }

    //White box

    @Test
    void borrowThrowsLoanLimitReachedExceptionTest() {
        User user = new User("username", "password", LocalDateTime.now());

        when(userRepository.findById(1L)).thenReturn(Optional.of(user));

        when(loanRepository.countByUserIdAndReturnedOnIsNull(1L)).thenReturn(6L);

        assertThrows(LoanLimitReachedException.class, ()-> loanService.borrow(1L, "1"));

    }


    @Test
    void borrowThrowsDebtTooHighExceptionTest() {
        User user = new User("username", "password", LocalDateTime.now());
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));

        LoanService service = spy(loanService);
        doReturn(100).when(service).owedKr(1L);

        assertThrows(DebtTooHighException.class, ()-> service.borrow(1L, "1"));

    }

    @Test
    void borrowThrowsBookNotAvailableExceptionTest() {
        User user = new User("username", "password", LocalDateTime.now());
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));

        LoanService service = spy(loanService);
        doReturn(5).when(service).owedKr(1L);

        when(loanRepository.existsByWorkIdAndReturnedOnIsNull("1")).thenReturn(true);

        assertThrows(BookNotAvailableException.class, ()-> service.borrow(1L, "1"));

    }

    @Test
    void borrowThrowsBookReservedExceptionTest() {
        // Arrange: user 1 wants to borrow, user 2 has reserved the book
        User borrower = new User("borrower", "password", LocalDateTime.now());
        borrower.setId(1L);
        User otherUser = new User("other", "password", LocalDateTime.now());
        otherUser.setId(2L);
        when(userRepository.findById(1L)).thenReturn(Optional.of(borrower));

        LoanService service = spy(loanService);
        doReturn(5).when(service).owedKr(1L);

        Reservation reservation = new Reservation(otherUser, "1", LocalDateTime.now());
        when(reservations.findByWorkIdAndStatus("1", ReservationStatus.ACTIVE))
                .thenReturn(Optional.of(reservation));

        // Act + Assert
        assertThrows(BookReservedException.class, () -> service.borrow(1L, "1"));
    }

    @Test
    void borrowReservationIsFulfilledTest() {
        // Arrange: user 1 wants to borrow, user 2 has reserved the book
        User borrower = new User("borrower", "password", LocalDateTime.now());
        borrower.setId(1L);
        when(userRepository.findById(1L)).thenReturn(Optional.of(borrower));

        Reservation reservation = new Reservation(borrower, "1", LocalDateTime.now());
        when(reservations.findByWorkIdAndStatus("1", ReservationStatus.ACTIVE))
                .thenReturn(Optional.of(reservation));

        ArrayList<String> authors = new ArrayList<>();
        authors.add("mikkel");

        OpenLibraryBook book = new OpenLibraryBook("1", "title", authors, 2001);
        when(openLibraryClient.findWork("1")).thenReturn(Optional.of(book));

        Clock clock = Clock.fixed(Instant.parse("2025-11-17T10:15:30.00Z"), ZoneId.of("UTC"));
        LocalDate date = LocalDate.now(clock);
        mockedStatic = mockStatic(LocalDate.class, CALLS_REAL_METHODS);
        when(LocalDate.now()).thenReturn(date);

        LoanService loanService = new LoanService(loanRepository, reservations, userRepository, openLibraryClient, feeCalculator, clock);
        loanService.borrow(1L, "1");

        // Act + Assert
        assertEquals(ReservationStatus.FULFILLED, reservation.getStatus());
    }

    private static final LocalDate TODAY = LocalDate.of(2025, 11, 17);

    private LoanService serviceWithFixedClock() {
        Clock fixedClock = Clock.fixed(Instant.parse("2025-11-17T10:15:30.00Z"), ZoneId.of("UTC"));
        return new LoanService(loanRepository, reservations, userRepository, openLibraryClient, feeCalculator, fixedClock);
    }

    private Loan activeLoanOwnedBy(long userId, LocalDate dueOn) {
        User owner = new User("owner", "password", LocalDateTime.now());
        owner.setId(userId);
        Loan activeLoan = new Loan(owner, "OL1W", "Some title", dueOn.minusDays(14), dueOn);
        activeLoan.setId(10L);
        return activeLoan;
    }

    @Test
    void renewThrowsNotFoundWhenLoanDoesNotExistTest() {
        when(loanRepository.findById(10L)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> serviceWithFixedClock().renew(10L, 1L));
    }

    @Test
    void renewThrowsNotYourLoanTest() {
        when(loanRepository.findById(10L)).thenReturn(Optional.of(activeLoanOwnedBy(2L, TODAY)));

        assertThrows(NotYourLoanException.class, () -> serviceWithFixedClock().renew(10L, 1L));
    }

    @Test
    void renewThrowsAlreadyReturnedTest() {
        Loan returnedLoan = activeLoanOwnedBy(1L, TODAY);
        returnedLoan.setReturnedOn(TODAY);
        when(loanRepository.findById(10L)).thenReturn(Optional.of(returnedLoan));

        assertThrows(AlreadyReturnedException.class, () -> serviceWithFixedClock().renew(10L, 1L));
    }

    @Test
    void renewThrowsLoanOverdueOneDayAfterDueDateTest() {
        when(loanRepository.findById(10L)).thenReturn(Optional.of(activeLoanOwnedBy(1L, TODAY.minusDays(1))));

        assertThrows(LoanOverdueException.class, () -> serviceWithFixedClock().renew(10L, 1L));
    }

    @Test
    void renewThrowsMaxRenewalsTest() {
        Loan loanRenewedTwice = activeLoanOwnedBy(1L, TODAY);
        loanRenewedTwice.setRenewCount(2);
        when(loanRepository.findById(10L)).thenReturn(Optional.of(loanRenewedTwice));

        assertThrows(MaxRenewalsException.class, () -> serviceWithFixedClock().renew(10L, 1L));
    }

    @Test
    void renewThrowsBookReservedTest() {
        when(loanRepository.findById(10L)).thenReturn(Optional.of(activeLoanOwnedBy(1L, TODAY)));
        when(reservations.existsByWorkIdAndStatus("OL1W", ReservationStatus.ACTIVE)).thenReturn(true);

        assertThrows(BookReservedException.class, () -> serviceWithFixedClock().renew(10L, 1L));
    }

    @Test
    void renewOnDueDateExtendsDueDateBy14DaysTest() {
        when(loanRepository.findById(10L)).thenReturn(Optional.of(activeLoanOwnedBy(1L, TODAY)));
        when(reservations.existsByWorkIdAndStatus("OL1W", ReservationStatus.ACTIVE)).thenReturn(false);
        when(loanRepository.save(any(Loan.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Loan result = serviceWithFixedClock().renew(10L, 1L);

        assertEquals(TODAY.plusDays(14), result.getDueOn());
        assertEquals(1, result.getRenewCount());
    }

    @Test
    void renewSecondTimeIsAllowedTest() {
        Loan loanRenewedOnce = activeLoanOwnedBy(1L, TODAY.plusDays(5));
        loanRenewedOnce.setRenewCount(1);
        when(loanRepository.findById(10L)).thenReturn(Optional.of(loanRenewedOnce));
        when(reservations.existsByWorkIdAndStatus("OL1W", ReservationStatus.ACTIVE)).thenReturn(false);
        when(loanRepository.save(any(Loan.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Loan result = serviceWithFixedClock().renew(10L, 1L);

        assertEquals(TODAY.plusDays(5 + 14), result.getDueOn());
        assertEquals(2, result.getRenewCount());
    }

    @Test
    void returnLoanThrowsNotFoundWhenLoanDoesNotExistTest() {
        when(loanRepository.findById(10L)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> serviceWithFixedClock().returnLoan(10L, 1L));
    }

    @Test
    void returnLoanThrowsNotYourLoanTest() {
        when(loanRepository.findById(10L)).thenReturn(Optional.of(activeLoanOwnedBy(2L, TODAY)));

        assertThrows(NotYourLoanException.class, () -> serviceWithFixedClock().returnLoan(10L, 1L));
    }

    @Test
    void returnLoanThrowsAlreadyReturnedTest() {
        Loan returnedLoan = activeLoanOwnedBy(1L, TODAY);
        returnedLoan.setReturnedOn(TODAY.minusDays(2));
        when(loanRepository.findById(10L)).thenReturn(Optional.of(returnedLoan));

        assertThrows(AlreadyReturnedException.class, () -> serviceWithFixedClock().returnLoan(10L, 1L));
    }

    @Test
    void returnLoanStoresReturnDateAndFinalFeeTest() {
        LocalDate dueOn = TODAY.minusDays(10);
        when(loanRepository.findById(10L)).thenReturn(Optional.of(activeLoanOwnedBy(1L, dueOn)));
        when(feeCalculator.feeFor(dueOn, TODAY)).thenReturn(35);
        when(loanRepository.save(any(Loan.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Loan result = serviceWithFixedClock().returnLoan(10L, 1L);

        assertEquals(TODAY, result.getReturnedOn());
        assertEquals(35, result.getFeeKr());
        verify(loanRepository).save(result);
    }
}