package unitTests;

import dk.kea.library.exception.*;
import dk.kea.library.model.User;
import dk.kea.library.repository.UserRepository;
import dk.kea.library.service.UserService;
import jakarta.validation.constraints.AssertTrue;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    UserRepository userRepository;

    @BeforeEach
    void setUp() {
    }

    @AfterEach
    void tearDown() {
    }

    //Positive
    @ParameterizedTest
    @CsvSource({
            "val",
            "vali",
            "valid_username1",
            "validusername_12345",
            "validusername_123456"

    })
    void isValidUsernamePositiveTest(String username) {
        UserService userService = new UserService(); //Arrange

        boolean result = userService.isValidUsername(username);  //Act

        assertTrue(result); //Assert

    }

    //Negative
    @ParameterizedTest
    @CsvSource(value = {
            "''", //Empty string
            "i",
            "in",
            "invalidusername_12345",
            "invalidusername_123456",
            "invalidusernamelength12345678",
            "// -)(",
            "null"
    }, nullValues = {"null"})
    void isValidUsernameNegativeTest(String username) {
        UserService userService = new UserService(); //Arrange

        boolean result = userService.isValidUsername(username);  //Act

        assertFalse(result); //Assert

    }

    //Positive
    @ParameterizedTest
    @CsvSource({
            "validpas",
            "validpass",
            "valid-password1",
            "Valid_password_due_to_length_this_password_is_63_characters_lon",
            "Valid_password_due_to_length_this_password_is_64_characters_long"

    })
    void isValidPasswordPositiveTest(String password) {
        UserService userService = new UserService(); //Arrange

        boolean result = userService.isValidPassword(password);  //Act

        assertTrue(result); //Assert

    }

    //Negative
    @ParameterizedTest
    @CsvSource(value = {
            "''", //Empty string
            "i",
            "in",
            "inv",
            "invali",
            "invalid",
            "Invalid_password_due_to_length_this_password_is_65_characters_lon",
            "Invalid_password_due_to_length_this_password_is_66_characters_long",
            "null"
    }, nullValues = {"null"})
    void isValidPasswordNegativeTest(String password) {
        UserService userService = new UserService(); //Arrange

        boolean result = userService.isValidPassword(password);  //Act

        assertFalse(result); //Assert

    }

    // whitebox testing

    @Test
    void SignupInvalidUsernameExceptionTest() {
        UserService userService = new UserService();

        assertThrows(InvalidUsernameException.class, () -> userService.signup("ab", "password123"));
    }

    @Test
    void SignupInvalidPasswordExceptionTest() {
        UserService userService = new UserService();

        assertThrows(InvalidPasswordException.class, () -> userService.signup("validusername", "pw"));
    }

    @Test
    void SignupUsernameTakenExceptionTest() {
        UserService userService = new UserService(userRepository, null, null);

        when(userRepository.existsByUsernameIgnoreCase("validusername")).thenReturn(true);

        assertThrows(UsernameTakenException.class, () -> userService.signup("validusername", "validpassword"));
    }

    @Test
    void LoginWrongCredentialsExceptionIfNullUsernameTest() {
        UserService userService = new UserService();

        assertThrows(WrongCredentialsException.class, () -> userService.login(null, "validpassword"));
    }

    @Test
    void LoginWrongCredentialsExceptionIfNullPasswordTest() {
        UserService userService = new UserService();

        assertThrows(WrongCredentialsException.class, () -> userService.login("validusername", null));
    }

    @Test
    void getUserNotFoundExceptionTest() {
        UserService userService = new UserService(userRepository, null, null);

        when(userRepository.findById(1L)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> userService.getUser(1L));

    }

    @Test
    void getUserFoundTest() {
        UserService userService = new UserService(userRepository, null, null);
        User user = new User("validusername", "validpassword", null);

        when(userRepository.findById(1L)).thenReturn(Optional.of(user));

        assertEquals(user, userService.getUser(1L));
    }

    @Test
    void deleteUserRuntimeExceptionTest() {
        UserService userService = new UserService(userRepository, null, null);

        when(userRepository.existsById(1L)).thenReturn(false);

        assertThrows(RuntimeException.class, () -> userService.deleteUser(1L));
    }

    @Test
    void deleteUserById() {
        UserService userService = new UserService(userRepository, null, null);
        when(userRepository.existsById(1L)).thenReturn(true);

        userService.deleteUser(1L);

        verify(userRepository).deleteById(1L);

    }

}