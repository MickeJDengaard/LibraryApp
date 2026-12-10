import { test, expect } from '@playwright/test';

test.use({ storageState: { cookies: [], origins: [] } }); // start logged out

// "My loans" needs a logged-in user, so a logged-out visitor is sent to the login page.
test('LoggedOutUserIsRedirectedToLogin', async ({ page }) => {
    await page.goto('/loans.html');

    await expect(page).toHaveURL(/login\.html/);
    await expect(page.locator('#nav-user')).toHaveCount(0);
    await expect(page.getByRole('link', { name: 'Log in' })).toBeVisible();
    await expect(page.getByRole('link', { name: 'Sign up' })).toBeVisible();
});
