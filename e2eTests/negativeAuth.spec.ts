import { test, expect } from '@playwright/test';

// Negative tests: only check that the correct error message is shown to the user.
// The rules themselves (BR-01, BR-02 boundaries etc.) are covered by unit tests.

test.describe('not logged in', () => {
    // Start without the lender's session cookie
    test.use({ storageState: { cookies: [], origins: [] } });

    test('LoginWithWrongPasswordShowsError', async ({ page }) => {
        await page.goto('/login.html');
        await page.getByRole('textbox', { name: 'Username' }).fill('nobody_here');
        await page.getByRole('textbox', { name: 'Password' }).fill('wrongpassword');
        await page.getByRole('button', { name: 'Log in' }).click();

        await expect(page.locator('#message')).toHaveText('Wrong username or password');
        await expect(page.locator('#message')).toHaveClass(/error/);
    });

    test('SignupWithInvalidUsernameShowsError', async ({ page }) => {
        await page.goto('/signup.html');
        await page.getByRole('textbox', { name: 'Username (3-20 letters,' }).fill('ab');
        await page.getByRole('textbox', { name: 'Password (8-64 characters)' }).fill('validpassword');
        await page.getByRole('button', { name: 'Sign up' }).click();

        await expect(page.locator('#message')).toHaveText('Username must be 3-20 characters: letters, digits or _');
        await expect(page.locator('#message')).toHaveClass(/error/);
    });

    test('SignupWithTooShortPasswordShowsError', async ({ page }) => {
        await page.goto('/signup.html');
        await page.getByRole('textbox', { name: 'Username (3-20 letters,' }).fill('valid_name');
        await page.getByRole('textbox', { name: 'Password (8-64 characters)' }).fill('short');
        await page.getByRole('button', { name: 'Sign up' }).click();

        await expect(page.locator('#message')).toHaveText('Password must be 8-64 characters');
        await expect(page.locator('#message')).toHaveClass(/error/);
    });
});

test.describe('logged in as the lender', () => {
    test('SignupWithTakenUsernameShowsError', async ({ page, browser }) => {
        // Find the lender's username (created in auth.setup.ts)
        const me = await (await page.request.get('/api/auth/me')).json();

        // Try to sign up again with the same name, in a logged-out session
        const loggedOut = await browser.newContext({ baseURL: 'http://localhost:8080' });
        const signupPage = await loggedOut.newPage();
        await signupPage.goto('/signup.html');
        await signupPage.getByRole('textbox', { name: 'Username (3-20 letters,' }).fill(me.username);
        await signupPage.getByRole('textbox', { name: 'Password (8-64 characters)' }).fill('validpassword');
        await signupPage.getByRole('button', { name: 'Sign up' }).click();

        await expect(signupPage.locator('#message')).toHaveText('Username is already taken');
        await expect(signupPage.locator('#message')).toHaveClass(/error/);
        await loggedOut.close();
    });
});
