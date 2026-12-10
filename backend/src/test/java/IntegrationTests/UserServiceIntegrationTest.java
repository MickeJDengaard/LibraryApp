package IntegrationTests;

import dk.kea.library.LibraryApplication;
import dk.kea.library.model.User;
import dk.kea.library.service.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.*;

// Every test signs up its own user. @Transactional rolls everything back
// after each test, so the tests are independent and can run in any order.
@SpringBootTest(classes = LibraryApplication.class)
@Import(Postgresconfig.class)
@Transactional
class UserServiceIntegrationTest {
    @Autowired
    private UserService userService;

    @Test
    void signup_new_user_creates_user_test() {
        User result = userService.signup("newuser", "password123");

        assertEquals("newuser", result.getUsername());
    }

    @Test
    void login_with_correct_password_returns_user_test() {
        // Arrange
        userService.signup("loginuser", "password123");

        // Act
        User result = userService.login("loginuser", "password123");

        // Assert
        assertEquals("loginuser", result.getUsername());
    }

    @Test
    void login_with_wrong_password_throws_exception_test() {
        // Arrange
        userService.signup("wrongpwuser", "password123");

        // Act + Assert
        assertThrows(Exception.class, () -> userService.login("wrongpwuser", "wrongPassword"));
    }
}
