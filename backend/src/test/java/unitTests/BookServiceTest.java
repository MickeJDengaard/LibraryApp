package unitTests;

import dk.kea.library.client.OpenLibraryBook;
import dk.kea.library.client.OpenLibraryClient;
import dk.kea.library.dto.BookResponse;
import dk.kea.library.exception.InvalidSearchException;
import dk.kea.library.repository.LoanRepository;
import dk.kea.library.repository.ReservationRepository;
import dk.kea.library.service.BookService;
import dk.kea.library.service.UserService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.runner.RunWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.MockitoAnnotations;
import org.mockito.junit.MockitoJUnitRunner;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.client.RestClientTest;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.client.match.MockRestRequestMatchers;
import org.springframework.web.client.RestTemplate;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.web.servlet.function.RequestPredicates.method;
@ExtendWith(MockitoExtension.class)
class BookServiceTest {


    @InjectMocks
    BookService bookService;

    @Mock
    LoanRepository loans;

    @Mock
    ReservationRepository reservations;

    @Mock
    OpenLibraryClient openLibraryClient;


    @BeforeEach
    void setUp() {

    }

    @AfterEach
    void tearDown() {
    }

    //Black Box

    //Positive
    @ParameterizedTest
    @CsvSource({
            "val",
            "vali",
            "valid-query123456",
            "Valid_query_due_to_length_this_query_is_99_characters_long_currently_which_means_it_looks_stupid123",
            "Valid_query_due_to_length_this_query_is_100_characters_long_currently_which_means_it_looks_stupid123"

    })
    void isValidQueryPositiveTest(String query) {

        boolean result = bookService.isValidQuery(query);  //Act

        assertTrue(result); //Assert

    }

    //Negative
    @ParameterizedTest
    @CsvSource(value = {
            "''", //Empty string
            "i",
            "in",
            "Invalid_query_due_to_length_this_query_is_101_characters_long_currently_which_means_it_looks_stupid12",
            "Invalid_query_due_to_length_this_query_is_102_characters_long_currently_which_means_it_looks_stupid123",
            "null"
    }, nullValues = {"null"})
    void isValidQueryNegativeTest(String query) {

        boolean result = bookService.isValidQuery(query);  //Act

        assertFalse(result); //Assert

    }

    //White box

    @ParameterizedTest
    @CsvSource(value = {
            "''", //Empty string
            "i",
    })
    void searchFailsForInvalidQueryTest(String query) {

        assertThrows(InvalidSearchException.class, ()-> bookService.search(query));

    }

    @Test
    void searchBreaksAt20BooksTest() {

        //Arrange
        ArrayList<OpenLibraryBook> bookList = new ArrayList<>();
        ArrayList<String> authors = new ArrayList<>();
        authors.add("mikkel");

        //There's 21 books
        bookList.add(new OpenLibraryBook("1", "1", authors, 2001));
        bookList.add(new OpenLibraryBook("1", "1", authors, 2001));
        bookList.add(new OpenLibraryBook("1", "1", authors, 2001));
        bookList.add(new OpenLibraryBook("1", "1", authors, 2001));
        bookList.add(new OpenLibraryBook("1", "1", authors, 2001));
        bookList.add(new OpenLibraryBook("1", "1", authors, 2001));
        bookList.add(new OpenLibraryBook("1", "1", authors, 2001));
        bookList.add(new OpenLibraryBook("1", "1", authors, 2001));
        bookList.add(new OpenLibraryBook("1", "1", authors, 2001));
        bookList.add(new OpenLibraryBook("1", "1", authors, 2001));
        bookList.add(new OpenLibraryBook("1", "1", authors, 2001));
        bookList.add(new OpenLibraryBook("1", "1", authors, 2001));
        bookList.add(new OpenLibraryBook("1", "1", authors, 2001));
        bookList.add(new OpenLibraryBook("1", "1", authors, 2001));
        bookList.add(new OpenLibraryBook("1", "1", authors, 2001));
        bookList.add(new OpenLibraryBook("1", "1", authors, 2001));
        bookList.add(new OpenLibraryBook("1", "1", authors, 2001));
        bookList.add(new OpenLibraryBook("1", "1", authors, 2001));
        bookList.add(new OpenLibraryBook("1", "1", authors, 2001));
        bookList.add(new OpenLibraryBook("1", "1", authors, 2001));
        bookList.add(new OpenLibraryBook("1", "1", authors, 2001));

        when(openLibraryClient.search("lin", 20)).thenReturn(bookList);

        //Act
        List<BookResponse> response = bookService.search("lin");

        //Assert
        assertEquals(20, response.size());

    }


}