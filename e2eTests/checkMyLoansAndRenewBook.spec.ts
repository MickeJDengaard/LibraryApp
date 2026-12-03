import { test, expect } from '@playwright/test';

test.describe.configure({ mode: 'serial' });

const books = {
    chromium: {
        title: 'Python for dummies',
        authors: 'Stef Maruch, Aahz Maruch',
        year: '2006',
        workId: 'OL8232424W',
    },
    firefox: {
        title: 'Beginning programming with Java for dummies',
        authors: 'Barry A. Burd',
        year: '2003',
        workId: 'OL3372614W',
    },
    webkit: {
        title: 'JavaScript for dummies',
        authors: 'Emily A. Vander Veer',
        year: '1996',
        workId: 'OL2765872W',
    },
    msedge: {
        title: 'C++ for dummies',
        authors: 'Stephen Randy Davis',
        year: '1994',
        workId: 'OL1931665W',
    },
};

test('SearchAndBorrowBook', async ({ page }, testInfo) => {
    const book = books[testInfo.project.name];

    await page.goto('/');
    await page.getByRole('link', { name: 'Search', exact: true }).click();
    await page.getByRole('textbox', { name: 'Title or author (3-100' }).fill(book.title);
    await page.getByRole('button', { name: 'Search' }).click();

    const row = page.locator(`#book-${book.workId}`);
    await expect(row.getByRole('cell', { name: book.title, exact: true })).toBeVisible();
    await expect(row.getByRole('cell', { name: book.authors, exact: true })).toBeVisible();
    await expect(row.getByRole('cell', { name: book.year, exact: true })).toBeVisible();
    await row.locator(`#borrow-${book.workId}`).click();
    await expect(page.getByText(`You borrowed "${book.title}"`)).toBeVisible();
    await expect(row.getByText('On loan')).toBeVisible();
});

test('CheckMyLoansAndRenewBook', async ({ page }, testInfo) => {
    const book = books[testInfo.project.name];

    await page.goto('/');
    await page.getByRole('link', { name: 'My loans' }).click();
    const row = page.locator('[id^="loan-"]').filter({ hasText: book.title });
    await expect(row.locator('[id^="title-"]')).toHaveText(book.title);
    await expect(row.locator('[id^="borrowed-"]')).toHaveText(/^\d{4}-\d{2}-\d{2}$/);
    await expect(row.locator('[id^="due-"]')).toHaveText(/^\d{4}-\d{2}-\d{2}$/);
    await expect(row.locator('[id^="renewed-"]')).toHaveText('0 / 2');
    await expect(row.locator('[id^="returned-"]')).toHaveText('-');
    await expect(row.locator('[id^="fee-"]')).toHaveText('0');
    await expect(row.locator('[id^="renew-"]')).toBeVisible();
    await expect(row.locator('[id^="return-"]')).toBeVisible();
    await row.locator('[id^="renew-"]').click();
    await expect(row.locator('[id^="renewed-"]')).toHaveText('1 / 2');
});

// Negative: the lender tries to reserve their own book and sees the error message.
test('ReserveOwnBookShowsError', async ({ page }, testInfo) => {
    const book = books[testInfo.project.name];

    await page.goto('/');
    await page.getByRole('link', { name: 'Search', exact: true }).click();
    await page.getByRole('textbox', { name: 'Title or author (3-100' }).fill(book.title);
    await page.getByRole('button', { name: 'Search' }).click();
    await page.locator(`#reserve-${book.workId}`).click();

    await expect(page.locator('#message')).toHaveText('You can only reserve a book that someone else has on loan');
    await expect(page.locator('#message')).toHaveClass(/error/);
});

// The lender has the book on loan (from the tests above). Now the reserver logs in
// and reserves it. BR-10: you can only reserve a book someone else has on loan.
test('ReserveBookOnLoanByOtherUser', async ({ browser }, testInfo) => {
    const book = books[testInfo.project.name];

    // A second, separate browser session logged in as the reserver
    const reserverContext = await browser.newContext({
        baseURL: 'http://localhost:8080',
        storageState: `playwright/.auth/${testInfo.project.name}-reserver.json`,
    });
    const page = await reserverContext.newPage();

    // Search the book: it is on loan, so there is a Reserve button instead of Borrow
    await page.goto('/');
    await page.getByRole('link', { name: 'Search', exact: true }).click();
    await page.getByRole('textbox', { name: 'Title or author (3-100' }).fill(book.title);
    await page.getByRole('button', { name: 'Search' }).click();

    const row = page.locator(`#book-${book.workId}`);
    await expect(row.getByText('On loan')).toBeVisible();
    await expect(row.locator(`#borrow-${book.workId}`)).toHaveCount(0);

    // Reserve it
    await row.locator(`#reserve-${book.workId}`).click();
    await expect(page.getByText(`You reserved "${book.title}"`)).toBeVisible();
    await expect(row.getByText('Reserved')).toBeVisible();

    // The reservation is registered correctly under "My reservations"
    await page.getByRole('link', { name: 'My loans' }).click();
    await expect(page.locator('#no-reservations')).toBeHidden();
    const reservations = page.locator('#reservations-body tr');
    await expect(reservations).toHaveCount(1);

    const reservation = reservations.filter({ hasText: book.workId });
    const cells = reservation.getByRole('cell');
    await expect(cells.nth(0)).toHaveText(book.workId);                         // Work ID
    await expect(cells.nth(1)).toHaveText(/^\d{4}-\d{2}-\d{2} \d{2}:\d{2}$/);   // Reserved at
    await expect(reservation.locator('[id^="cancel-"]')).toBeVisible();          // Cancel button

    // The reserver has no loans: the book is the lender's, not theirs
    await expect(page.locator('#no-loans')).toBeVisible();

    await reserverContext.close();
});

// Negative: BR-07 says a reserved book cannot be renewed. The lender should see the error.
test('RenewReservedBookShowsError', async ({ page }, testInfo) => {
    const book = books[testInfo.project.name];

    await page.goto('/');
    await page.getByRole('link', { name: 'My loans' }).click();
    const row = page.locator('[id^="loan-"]').filter({ hasText: book.title });
    await row.locator('[id^="renew-"]').click();

    await expect(page.locator('#message')).toHaveText('The book has an active reservation by another user');
    await expect(page.locator('#message')).toHaveClass(/error/);
});

// BR-09: the borrower returns the book and the final fee is stored.
test('ReturnBook', async ({ page }, testInfo) => {
    const book = books[testInfo.project.name];

    await page.goto('/');
    await page.getByRole('link', { name: 'My loans' }).click();
    const row = page.locator('[id^="loan-"]').filter({ hasText: book.title });
    await row.locator('[id^="return-"]').click();

    await expect(page.locator('#message')).toHaveText(`Returned "${book.title}". Fee: 0 kr.`);
    await expect(row.locator('[id^="returned-"]')).toHaveText(/^\d{4}-\d{2}-\d{2}$/);
    await expect(row.locator('[id^="fee-"]')).toHaveText('0');
    // A returned loan can no longer be renewed or returned
    await expect(row.locator('[id^="renew-"]')).toHaveCount(0);
    await expect(row.locator('[id^="return-"]')).toHaveCount(0);
});
