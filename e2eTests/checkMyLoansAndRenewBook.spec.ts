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

// A second book per browser, used for the cancel-reservation and max-renewals flows.
const secondBooks = {
    chromium: { title: 'Perl for dummies', workId: 'OL2040341W' },
    firefox: { title: 'PHP 5 for dummies', workId: 'OL5894499W' },
    webkit: { title: 'HTML for dummies', workId: 'OL121081W' },
    msedge: { title: 'Ruby on Rails For Dummies', workId: 'OL3372613W' },
};

async function searchFor(page, title: string) {
    await page.goto('/');
    await page.getByRole('link', { name: 'Search', exact: true }).click();
    await page.getByRole('textbox', { name: 'Title or author (3-100' }).fill(title);
    await page.getByRole('button', { name: 'Search' }).click();
}

async function openAsReserver(browser, testInfo) {
    const context = await browser.newContext({
        baseURL: 'http://localhost:8080',
        storageState: `playwright/.auth/${testInfo.project.name}-reserver.json`,
    });
    return { context, page: await context.newPage() };
}

function addDays(isoDate: string, days: number): string {
    const date = new Date(isoDate + 'T00:00:00Z');
    date.setUTCDate(date.getUTCDate() + days);
    return date.toISOString().slice(0, 10);
}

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

//  A reserved book cannot be renewed. The lender should see the error.
test('RenewReservedBookShowsError', async ({ page }, testInfo) => {
    const book = books[testInfo.project.name];

    await page.goto('/');
    await page.getByRole('link', { name: 'My loans' }).click();
    const row = page.locator('[id^="loan-"]').filter({ hasText: book.title });
    await row.locator('[id^="renew-"]').click();

    await expect(page.locator('#message')).toHaveText('The book has an active reservation by another user');
    await expect(page.locator('#message')).toHaveClass(/error/);
});

// The borrower returns the book and the final fee is stored.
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

// The book is returned but reserved. Only the reserver can borrow it now,
// and borrowing it fulfils the reservation.
test('ReserverBorrowsBookAfterReturn', async ({ page, browser }, testInfo) => {
    const book = books[testInfo.project.name];

    // The lender sees the book as available but reserved, and gets the right message when trying to borrow it
    await searchFor(page, book.title);
    const lenderRow = page.locator(`#book-${book.workId}`);
    await expect(lenderRow.getByText('Available')).toBeVisible();
    await expect(lenderRow.getByText('Reserved')).toBeVisible();
    await lenderRow.locator(`#borrow-${book.workId}`).click();
    await expect(page.locator('#message')).toHaveText('The book has an active reservation by another user');

    // The reserver borrows it
    const reserver = await openAsReserver(browser, testInfo);
    await searchFor(reserver.page, book.title);
    const row = reserver.page.locator(`#book-${book.workId}`);
    await row.locator(`#borrow-${book.workId}`).click();
    await expect(reserver.page.getByText(`You borrowed "${book.title}"`)).toBeVisible();
    await expect(row.getByText('On loan')).toBeVisible();
    await expect(row.getByText('Reserved')).toHaveCount(0);

    // The loan is under "My loans" and the reservation is gone (fulfilled)
    await reserver.page.getByRole('link', { name: 'My loans' }).click();
    const loan = reserver.page.locator('[id^="loan-"]').filter({ hasText: book.title });
    await expect(loan.locator('[id^="renewed-"]')).toHaveText('0 / 2');
    await expect(loan.locator('[id^="returned-"]')).toHaveText('-');
    await expect(reserver.page.locator('#reservations-body tr').filter({ hasText: book.workId })).toHaveCount(0);

    await reserver.context.close();
});

// The reserver reserves a book the lender has on loan, then cancels the reservation.
test('ReserveAndCancelReservation', async ({ page, browser }, testInfo) => {
    const book = secondBooks[testInfo.project.name];

    // The lender borrows the second book
    await searchFor(page, book.title);
    await page.locator(`#borrow-${book.workId}`).click();
    await expect(page.getByText(`You borrowed "${book.title}"`)).toBeVisible();

    // The reserver reserves it
    const reserver = await openAsReserver(browser, testInfo);
    await searchFor(reserver.page, book.title);
    const row = reserver.page.locator(`#book-${book.workId}`);
    await row.locator(`#reserve-${book.workId}`).click();
    await expect(reserver.page.getByText(`You reserved "${book.title}"`)).toBeVisible();
    await expect(row.getByText('Reserved')).toBeVisible();

    // and cancels it under "My loans"
    await reserver.page.getByRole('link', { name: 'My loans' }).click();
    const reservation = reserver.page.locator('#reservations-body tr').filter({ hasText: book.workId });
    await reservation.locator('[id^="cancel-"]').click();
    await expect(reserver.page.locator('#message')).toHaveText('Reservation cancelled.');
    await expect(reservation).toHaveCount(0);
    await expect(reserver.page.locator('#no-reservations')).toBeVisible();

    // The book is still on loan, but no longer reserved
    await searchFor(reserver.page, book.title);
    await expect(row.getByText('On loan')).toBeVisible();
    await expect(row.getByText('Reserved')).toHaveCount(0);

    await reserver.context.close();
});

// A loan can be renewed 2 times, 14 days each time. The reservation was cancelled above,
// so renewing is allowed again.
test('RenewBookUntilMaxRenewals', async ({ page }, testInfo) => {
    const book = secondBooks[testInfo.project.name];

    await page.goto('/');
    await page.getByRole('link', { name: 'My loans' }).click();
    const row = page.locator('[id^="loan-"]').filter({ hasText: book.title });
    const due = row.locator('[id^="due-"]');
    await expect(row.locator('[id^="renewed-"]')).toHaveText('0 / 2');
    const firstDue = await due.innerText();

    // First renewal
    await row.locator('[id^="renew-"]').click();
    await expect(page.locator('#message')).toHaveText(`Renewed "${book.title}". New due date ${addDays(firstDue, 14)}.`);
    await expect(row.locator('[id^="renewed-"]')).toHaveText('1 / 2');
    await expect(due).toHaveText(addDays(firstDue, 14));

    // Second renewal
    await row.locator('[id^="renew-"]').click();
    await expect(page.locator('#message')).toHaveText(`Renewed "${book.title}". New due date ${addDays(firstDue, 28)}.`);
    await expect(row.locator('[id^="renewed-"]')).toHaveText('2 / 2');
    await expect(due).toHaveText(addDays(firstDue, 28));

    // A third renewal shows the right message and changes nothing
    await row.locator('[id^="renew-"]').click();
    await expect(page.locator('#message')).toHaveText('The loan has already been renewed 2 times');
    await expect(row.locator('[id^="renewed-"]')).toHaveText('2 / 2');
    await expect(due).toHaveText(addDays(firstDue, 28));
});
