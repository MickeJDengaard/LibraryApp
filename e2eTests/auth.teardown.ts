import { test as teardown, expect, request } from '@playwright/test';
import fs from 'fs';

const authDir = 'playwright/.auth';

// Runs after all tests (also if some fail). Deletes every user that auth.setup.ts created.
// Their loans and reservations are deleted with them (ON DELETE CASCADE), so the books are free again.
teardown('delete test users', async () => {
    for (const file of fs.readdirSync(authDir)) {
        const path = `${authDir}/${file}`;

        // Use the saved session to find out who the user is
        const api = await request.newContext({ baseURL: 'http://localhost:8080', storageState: path });
        const meResponse = await api.get('/api/auth/me');

        if (meResponse.ok()) {
            const me = await meResponse.json();
            const deleteResponse = await api.delete(`/api/auth/${me.id}`);
            expect(deleteResponse.ok(), `delete ${me.username}`).toBeTruthy();
        }
        // If /me fails, the session is old or the user is already gone: just remove the file.

        await api.dispose();
        fs.unlinkSync(path);
    }
});
