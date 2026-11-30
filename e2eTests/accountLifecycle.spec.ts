import { test, expect } from '@playwright/test';

test.use({ storageState: { cookies: [], origins: [] } }); // start logged out

test('LogOutLogInAndDeleteAccount', async ({ page }, testInfo) => {
    const username = `${testInfo.project.name.slice(0, 2)}_acc_${Date.now() % 100000}`; // max 20 chars
    const password = 'playwrighttest';

    // Sign up and log in
    await page.goto('/signup.html');
    await page.getByRole('textbox', { name: 'Username (3-20 letters,' }).fill(username);
    await page.getByRole('textbox', { name: 'Password (8-64 characters)' }).fill(password);
    await page.getByRole('button', { name: 'Sign up' }).click();
    await expect(page.getByText('Account created. You can log in now.')).toBeVisible();

    await page.getByRole('textbox', { name: 'Username' }).fill(username);
    await page.getByRole('textbox', { name: 'Password' }).fill(password);
    await page.getByRole('button', { name: 'Log in' }).click();
    await expect(page.locator('#nav-user')).toContainText(username);

    // Log out
    await page.locator('#logout-button').click();
    await expect(page).toHaveURL(/login\.html/);
    await expect(page.locator('#nav-user')).toHaveCount(0);
    await expect(page.getByRole('link', { name: 'Log in' })).toBeVisible();

    // Log in again
    await page.getByRole('textbox', { name: 'Username' }).fill(username);
    await page.getByRole('textbox', { name: 'Password' }).fill(password);
    await page.getByRole('button', { name: 'Log in' }).click();
    await expect(page.locator('#nav-user')).toContainText(username);

    // Delete account. 
    page.once('dialog', dialog => dialog.accept());
    await page.locator('#delete-account-button').click();
    await expect(page).toHaveURL(/signup\.html/);
    await expect(page.locator('#nav-user')).toHaveCount(0);

    // The account is gone: logging in fails
    await page.goto('/login.html');
    await page.getByRole('textbox', { name: 'Username' }).fill(username);
    await page.getByRole('textbox', { name: 'Password' }).fill(password);
    await page.getByRole('button', { name: 'Log in' }).click();
    await expect(page.locator('#message')).toHaveText('Wrong username or password');
});
