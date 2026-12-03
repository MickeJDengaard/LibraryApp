import { test as setup, expect } from '@playwright/test';

// Each browser gets its own users, so the browsers never touch each other's data.
const browsers = ['chromium', 'firefox', 'webkit', 'msedge'];
const roles = ['lender', 'reserver'];
const password = 'playwrighttest';

// A new number for every run, so signup never fails with "username taken".
const run = Date.now() % 10000;

for (const browser of browsers) {
    for (const role of roles) {
        setup(`create ${browser} ${role}`, async ({ page }) => {
            const username = `${browser.slice(0, 2)}_${role}_${run}`; // e.g. "ch_lender_4821", max 20 chars (BR-01)

            // Sign up
            await page.goto('/');
            await page.getByRole('link', { name: 'Sign up' }).click();
            await page.getByRole('textbox', { name: 'Username (3-20 letters,' }).fill(username);
            await page.getByRole('textbox', { name: 'Password (8-64 characters)' }).fill(password);
            await page.getByRole('button', { name: 'Sign up' }).click();
            await expect(page.getByText('Account created. You can log')).toBeVisible();

            // Log in
            await page.goto('/');
            await page.getByRole('link', { name: 'Log in' }).click();
            await page.getByRole('textbox', { name: 'Username' }).fill(username);
            await page.getByRole('textbox', { name: 'Password' }).fill(password);
            await page.getByRole('textbox', { name: 'Password' }).press('Enter');
            await expect(page.getByText(username)).toBeVisible();

            // Save the session cookie, e.g. playwright/.auth/chromium-lender.json
            await page.context().storageState({ path: `playwright/.auth/${browser}-${role}.json` });
        });
    }
}
